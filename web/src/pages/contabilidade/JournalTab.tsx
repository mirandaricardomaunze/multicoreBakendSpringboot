/** Diário Contabilístico — AccountingJournalTab do desktop (paginado + lançamento manual). */
import { useState } from 'react';
import { HiArrowPath, HiOutlinePlus } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, DataTable, Input, Modal, Pager, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { accountingApi } from '@/api/modules/accounting';
import type { CreateJournalEntryRequest, JournalEntryDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney, today } from '@/lib/format';
import { Summary, centerForAccount, parseNumber } from './shared';

const PAGE_SIZE = 50;

export function JournalTab() {
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const q = useApi(['accounting', 'journal', page], () => accountingApi.getJournal(page, PAGE_SIZE));
  const items = q.data?.items ?? [];
  const debit = items.reduce((s, e) => s + (e.totalDebit ?? 0), 0);
  const credit = items.reduce((s, e) => s + (e.totalCredit ?? 0), 0);
  const columns: Column<JournalEntryDTO>[] = [
    { key: 'entryNumber', header: 'Nº' },
    { key: 'entryDate', header: 'Data', render: (e) => fmtDate(e.entryDate) },
    { key: 'description', header: 'Descrição' },
    { key: 'sourceLabel', header: 'Origem', wideOnly: true },
    { key: 'sourceDocumentNumber', header: 'Documento', wideOnly: true },
    { key: 'totalDebit', header: 'Débito', align: 'right', render: (e) => fmtMoney(e.totalDebit) },
    { key: 'totalCredit', header: 'Crédito', align: 'right', render: (e) => fmtMoney(e.totalCredit) },
  ];
  return (
    <>
      <DataTable columns={columns} rows={items} loading={q.isLoading} pageSize={PAGE_SIZE}
        toolbar={<>
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button size="sm" variant="success" icon={<HiOutlinePlus />} onClick={() => setCreating(true)}>Novo Lançamento</Button>
        </>} />
      {q.data && <Pager page={q.data.page} totalPages={q.data.totalPages} totalElements={q.data.totalElements} onChange={setPage} />}
      {q.data && (
        <Summary>
          {items.length === 0
            ? "Nenhum lançamento no período. Certifique-se de semear o PGC-NIRF na aba 'Plano de Contas'."
            : <><b>Total Débito:</b> {fmtMoney(debit)} · <b>Total Crédito:</b> {fmtMoney(credit)} ·{' '}
              {Math.abs(debit - credit) < 0.005 ? <b className="text-emerald-600">Equilibrado</b> : <b className="text-red-600">Desbalanceado</b>}</>}
        </Summary>
      )}
      {creating && <EntryDialog onClose={() => setCreating(false)} />}
    </>
  );
}

function EntryDialog({ onClose }: { onClose: () => void }) {
  const centers = useApi(['accounting', 'cost-centers'], accountingApi.listCostCenters);
  const active = (centers.data ?? []).filter((c) => c.active);
  const def = active.find((c) => c.defaultCenter) ?? active[0];
  const [f, setF] = useState({ date: today(), description: '', debit: '', credit: '', amount: '', center: '' });
  const centerId = f.center ? Number(f.center) : def?.id ?? null;
  const save = useAction((req: CreateJournalEntryRequest) => accountingApi.createEntry(req), {
    success: 'Lançamento registado.', invalidate: [['accounting']], onSuccess: onClose,
  });
  const submit = () => {
    if (!f.description.trim() || !f.debit.trim() || !f.credit.trim()) return toast.error('Corrija os campos assinalados.');
    const value = parseNumber(f.amount);
    if (value == null || value <= 0) return toast.error('O valor deve ser maior que zero.');
    const d = f.debit.trim(), c = f.credit.trim();
    save.mutate({
      entryDate: f.date, description: f.description.trim(),
      lines: [
        { accountCode: d, debit: value, credit: null, description: null, costCenterId: centerForAccount(d, centerId) },
        { accountCode: c, debit: null, credit: value, description: null, costCenterId: centerForAccount(c, centerId) },
      ],
    });
  };
  return (
    <Modal open onClose={onClose} title="Novo Lançamento" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Lançamento manual — débito e crédito pelo mesmo valor</p>
      <div className="form-flow">
        <Input label="Data" type="date" value={f.date} onChange={(e) => setF({ ...f, date: e.target.value })} />
        <Input label="Descrição" required value={f.description} onChange={(e) => setF({ ...f, description: e.target.value })} />
        <Input label="Conta a debitar" required hint="Código da conta (ex.: 1101)" value={f.debit} onChange={(e) => setF({ ...f, debit: e.target.value })} />
        <Input label="Conta a creditar" required hint="Código da conta (ex.: 7101)" value={f.credit} onChange={(e) => setF({ ...f, credit: e.target.value })} />
        <Input label="Valor (MT)" required inputMode="decimal" value={f.amount} onChange={(e) => setF({ ...f, amount: e.target.value })} />
        <Select label="Centro de custo" hint="Só segue nas contas das classes 6 e 7" value={f.center || String(def?.id ?? '')}
          onChange={(e) => setF({ ...f, center: e.target.value })}
          options={active.length ? active.map((c) => ({ value: String(c.id), label: `${c.code} — ${c.name}` })) : [{ value: '', label: 'Centro por omissão da empresa' }]} />
      </div>
    </Modal>
  );
}
