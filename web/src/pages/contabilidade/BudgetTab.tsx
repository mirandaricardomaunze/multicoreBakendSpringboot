/** Orçamento anual — AccountingBudgetTab + BudgetGridModel + BudgetLineDialog do desktop. */
import { useEffect, useMemo, useState } from 'react';
import { HiArrowPath, HiOutlineCheck, HiOutlineDocumentDuplicate, HiOutlinePlus, HiOutlineTrash } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, Card, ConfirmDialog, EmptyState, Input, Modal, Select, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { accountingApi } from '@/api/modules/accounting';
import type { BudgetDTO, SaveBudgetRequest } from '@/contracts/generated';
import { fmtMoney, fmtNumber } from '@/lib/format';
import { cn } from '@/lib/cn';
import { Summary, parseNumber, useIsManager } from './shared';

const MONTH_ABBR = ['Jan', 'Fev', 'Mar', 'Abr', 'Mai', 'Jun', 'Jul', 'Ago', 'Set', 'Out', 'Nov', 'Dez'];

interface Row { key: string; accountCode: string; accountLabel: string; costCenterId: number | null; costCenterLabel: string; months: string[] }

function toRows(budget?: BudgetDTO): Row[] {
  const map = new Map<string, Row>();
  for (const l of budget?.lines ?? []) {
    const key = `${l.accountCode}#${l.costCenterId}`;
    let row = map.get(key);
    if (!row) {
      row = {
        key, accountCode: l.accountCode ?? '', accountLabel: l.accountName ? `${l.accountCode} — ${l.accountName}` : l.accountCode ?? '',
        costCenterId: l.costCenterId ?? null, costCenterLabel: `${l.costCenterCode} — ${l.costCenterName}`, months: Array<string>(12).fill(''),
      };
      map.set(key, row);
    }
    if (l.month >= 1 && l.month <= 12 && l.amount != null) row.months[l.month - 1] = String(l.amount);
  }
  return [...map.values()].sort((a, b) => a.accountCode.localeCompare(b.accountCode));
}

export function BudgetTab() {
  const manager = useIsManager();
  const [year, setYear] = useState(new Date().getFullYear());
  const q = useApi(['accounting', 'budget', year], () => accountingApi.getBudget(year), { enabled: manager });
  const [rows, setRows] = useState<Row[]>([]);
  const [selected, setSelected] = useState<string | null>(null);
  const [adding, setAdding] = useState(false);
  const [copyOpen, setCopyOpen] = useState(false);
  const [adjust, setAdjust] = useState('0');
  useEffect(() => { setRows(toRows(q.data)); setSelected(null); }, [q.data]);

  const toRequest = (): SaveBudgetRequest | null => {
    const lines: NonNullable<SaveBudgetRequest['lines']> = [];
    for (const r of rows) {
      for (let i = 0; i < 12; i++) {
        const text = r.months[i].trim();
        if (!text) continue;
        const amount = parseNumber(text);
        if (amount == null) { toast.error(`Valor inválido: "${text}". Use apenas números (ex.: 1500,00).`); return null; }
        if (amount < 0) { toast.error('O valor orçado não pode ser negativo.'); return null; }
        lines.push({ accountCode: r.accountCode, costCenterId: r.costCenterId, month: i + 1, amount });
      }
    }
    return { year, lines };
  };
  const save = useAction((req: SaveBudgetRequest) => accountingApi.saveBudget(req), {
    success: (b) => `Orçamento ${b.year} gravado.`, invalidate: [['accounting', 'budget']],
  });
  const copy = useAction(() => accountingApi.copyBudgetFromPreviousYear({ year, adjustmentPercent: parseNumber(adjust) ?? 0 }), {
    success: `Células vazias de ${year} preenchidas com o real de ${year - 1}.`, invalidate: [['accounting', 'budget']], onSuccess: () => setCopyOpen(false),
  });

  const setCell = (key: string, i: number, v: string) =>
    setRows((rs) => rs.map((r) => (r.key === key ? { ...r, months: r.months.map((m, j) => (j === i ? v : m)) } : r)));
  const total = (r: Row) => r.months.reduce((s, m) => s + (parseNumber(m) ?? 0), 0);
  const colTotals = useMemo(() => MONTH_ABBR.map((_, i) => rows.reduce((s, r) => s + (parseNumber(r.months[i]) ?? 0), 0)), [rows]);

  if (!manager) return <EmptyState title="Sem acesso" description="Só gestores e administradores consultam o orçamento." />;

  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <Input label="Ano" type="number" min={2000} max={2100} value={year} onChange={(e) => setYear(Number(e.target.value))} containerClassName="w-28" />
        <Button variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Carregar</Button>
        <div className="ml-auto flex flex-wrap gap-2">
          <Button variant="outline" icon={<HiOutlinePlus />} onClick={() => setAdding(true)}>Adicionar linha</Button>
          <ActionMenu label="Mais">
            <Button variant="outline" icon={<HiOutlineTrash />} disabled={!selected}
              onClick={() => { setRows((rs) => rs.filter((r) => r.key !== selected)); setSelected(null); }}>Remover linha</Button>
            <Button variant="outline" icon={<HiOutlineDocumentDuplicate />} onClick={() => setCopyOpen(true)}>Copiar do ano anterior</Button>
          </ActionMenu>
          <Button icon={<HiOutlineCheck />} loading={save.isPending} onClick={() => { const r = toRequest(); if (r) save.mutate(r); }}>Gravar</Button>
        </div>
      </Card>
      <Card title="Orçamento anual (MT)" bodyClassName="p-0">
        <div className="overflow-x-auto">
          {/* Twelve months do not fit a phone: the grid scrolls sideways with the account column fixed (spec §5). */}
          <table data-wide-grid className="min-w-full text-xs">
            <thead className="bg-thead uppercase tracking-wide text-muted">
              <tr>
                <th className="sticky left-0 z-[1] bg-thead px-2 py-2 text-left">Conta</th><th className="px-2 py-2 text-left">Centro</th>
                {MONTH_ABBR.map((mn) => <th key={mn} className="px-1 py-2 text-right">{mn}</th>)}
                <th className="px-2 py-2 text-right">Total</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-hairline">
              {rows.length === 0 && <tr><td colSpan={15}><EmptyState title={q.isLoading ? 'A carregar…' : 'Sem orçamento para este ano'} /></td></tr>}
              {rows.map((r) => (
                <tr key={r.key} onClick={() => setSelected(r.key)} className={cn('cursor-pointer', selected === r.key && 'bg-brand-50 dark:bg-brand-900/20')}>
                  <td className={cn('sticky left-0 z-[1] whitespace-nowrap bg-surface px-2 py-1', selected === r.key && 'bg-brand-50 dark:bg-brand-900')}>{r.accountLabel}</td>
                  <td className="whitespace-nowrap px-2 py-1">{r.costCenterLabel}</td>
                  {r.months.map((m, i) => (
                    <td key={i} className="px-0.5 py-1">
                      <input value={m} inputMode="decimal" onChange={(e) => setCell(r.key, i, e.target.value)}
                        className="w-20 rounded border border-hairline bg-surface px-1 py-0.5 text-right" />
                    </td>
                  ))}
                  <td className="whitespace-nowrap px-2 py-1 text-right font-semibold">{fmtNumber(total(r))}</td>
                </tr>
              ))}
            </tbody>
            {rows.length > 0 && (
              <tfoot className="bg-thead font-semibold">
                <tr>
                  <td className="sticky left-0 z-[1] bg-thead px-2 py-2" colSpan={2}>Total</td>
                  {colTotals.map((t, i) => <td key={i} className="px-1 py-2 text-right">{fmtNumber(t)}</td>)}
                  <td className="px-2 py-2 text-right">{fmtNumber(colTotals.reduce((a, b) => a + b, 0))}</td>
                </tr>
              </tfoot>
            )}
          </table>
        </div>
      </Card>
      {q.data && (
        <Summary>
          <b>Orçamento {q.data.year} gravado</b> · Custos: {fmtMoney(q.data.totalExpenses ?? 0)} · Proveitos: {fmtMoney(q.data.totalRevenues ?? 0)}
        </Summary>
      )}
      {adding && (
        <BudgetLineDialog onClose={() => setAdding(false)} onAdd={(row) => {
          if (rows.some((r) => r.accountCode === row.accountCode && r.costCenterId === row.costCenterId)) {
            toast.error(`A conta ${row.accountCode} com o centro ${row.costCenterLabel} já está no orçamento.`);
            return false;
          }
          setRows((rs) => [...rs, row]);
          return true;
        }} />
      )}
      <ConfirmDialog open={copyOpen} onClose={() => setCopyOpen(false)} loading={copy.isPending} tone="primary" title="Copiar do ano anterior" confirmLabel="Copiar"
        message={`Real de ${year - 1} nas células vazias de ${year}. O orçamento de ${year} é gravado já com as células copiadas e as alterações por gravar perdem-se.`}
        onConfirm={() => copy.mutate()}>
        <div className="mt-3">
          <Input label="Ajuste (%)" hint="0 copia o real tal como está" inputMode="decimal" value={adjust} onChange={(e) => setAdjust(e.target.value)} />
        </div>
      </ConfirmDialog>
    </>
  );
}

function BudgetLineDialog({ onClose, onAdd }: { onClose: () => void; onAdd: (r: Row) => boolean }) {
  const accounts = useApi(['accounting', 'accounts'], accountingApi.getAccounts);
  const centers = useApi(['accounting', 'cost-centers'], accountingApi.listCostCenters);
  const budgetable = (accounts.data ?? []).filter((a) => a.postable && a.active
    && (a.accountClass === 'CUSTOS_E_PERDAS' || a.accountClass === 'PROVEITOS_E_GANHOS'));
  const activeCenters = (centers.data ?? []).filter((c) => c.active);
  const [accountCode, setAccountCode] = useState('');
  const [centerId, setCenterId] = useState('');
  const defCenter = activeCenters.find((c) => c.defaultCenter) ?? activeCenters[0];
  const cid = centerId || String(defCenter?.id ?? '');
  const code = accountCode || budgetable[0]?.code || '';
  const submit = () => {
    const acc = budgetable.find((a) => a.code === code);
    if (!acc) { toast.error('Escolha a conta a orçamentar.'); return; }
    const center = activeCenters.find((c) => String(c.id) === cid);
    if (!center) { toast.error('Escolha um centro de custo activo.'); return; }
    const ok = onAdd({
      key: `${acc.code}#${center.id}`, accountCode: acc.code ?? '', accountLabel: `${acc.code} — ${acc.name}`,
      costCenterId: center.id ?? null, costCenterLabel: `${center.code} — ${center.name}`, months: Array<string>(12).fill(''),
    });
    if (ok) onClose();
  };
  return (
    <Modal open onClose={onClose} title="Adicionar linha" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button onClick={submit}>Adicionar</Button></>}>
      <p className="mb-3 text-sm text-muted">Conta e centro de custo a orçamentar</p>
      <div className="form-flow">
        <Select label="Conta (classe 6 ou 7)" value={code} onChange={(e) => setAccountCode(e.target.value)}
          options={budgetable.map((a) => ({ value: a.code ?? '', label: `${a.code} — ${a.name}` }))} />
        <Select label="Centro de custo" value={cid} onChange={(e) => setCenterId(e.target.value)}
          options={activeCenters.map((c) => ({ value: String(c.id), label: `${c.code} — ${c.name}` }))} />
      </div>
    </Modal>
  );
}
