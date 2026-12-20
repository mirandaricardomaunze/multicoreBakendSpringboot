/** Plano de Contas (PGC-NIRF) — AccountingChartTab do desktop. */
import { useState } from 'react';
import { HiArrowPath, HiOutlinePlus, HiOutlineSparkles, HiOutlineExclamationTriangle } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Badge, Button, Checkbox, DataTable, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { accountingApi } from '@/api/modules/accounting';
import type { AccountDTO, AccountNature, SaveAccountRequest } from '@/contracts/generated';
import { natureLabel } from './shared';

export function ChartTab() {
  const q = useApi(['accounting', 'accounts'], accountingApi.getAccounts);
  const [creating, setCreating] = useState(false);
  const seed = useAction(accountingApi.seedChart, {
    success: (n) => (n === 0 ? 'Esta empresa já tem plano de contas; nada foi alterado.' : `${n} contas criadas no plano PGC-NIRF.`),
    invalidate: [['accounting']],
  });
  const columns: Column<AccountDTO>[] = [
    { key: 'code', header: 'Código' },
    { key: 'name', header: 'Nome' },
    { key: 'classLabel', header: 'Classe' },
    { key: 'nature', header: 'Natureza', value: (a) => natureLabel(a.nature) },
    { key: 'postable', header: 'Movimentável', value: (a) => (a.postable ? 'Sim' : 'Não (conta-mãe)'),
      render: (a) => <Badge tone={a.postable ? 'green' : 'slate'}>{a.postable ? 'Sim' : 'Não (conta-mãe)'}</Badge> },
  ];
  return (
    <>
      {q.data && q.data.length === 0 && (
        <div className="mb-3 flex gap-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-300">
          <HiOutlineExclamationTriangle className="mt-0.5 h-5 w-5 shrink-0" />
          Esta empresa não tem plano de contas. Enquanto assim for, as faturas, os recibos e os salários pagos NÃO são escriturados — e não fica
          registo de que foram saltados. Use «Repor Contas em Falta» para criar o plano.
        </div>
      )}
      <DataTable columns={columns} rows={q.data} loading={q.isLoading} pageSize={50} rowKey={(a) => a.code ?? a.id ?? ''}
        toolbar={<>
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button size="sm" variant="outline" icon={<HiOutlineSparkles />} loading={seed.isPending} onClick={() => seed.mutate()}>Repor Contas em Falta</Button>
          <Button size="sm" variant="success" icon={<HiOutlinePlus />} onClick={() => setCreating(true)}>Nova Conta</Button>
        </>} />
      {creating && <AccountDialog onClose={() => setCreating(false)} />}
    </>
  );
}

function AccountDialog({ onClose }: { onClose: () => void }) {
  const [f, setF] = useState<SaveAccountRequest>({ code: '', name: '', nature: 'DEVEDORA', postable: true });
  const save = useAction((req: SaveAccountRequest) => accountingApi.createAccount(req), {
    success: 'Conta criada.', invalidate: [['accounting', 'accounts']], onSuccess: onClose,
  });
  const submit = () => {
    if (!f.code?.trim() || !f.name?.trim()) return toast.error('Corrija os campos assinalados.');
    save.mutate({ ...f, code: f.code.trim(), name: f.name.trim() });
  };
  return (
    <Modal open onClose={onClose} title="Nova Conta" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Conta do plano da empresa activa</p>
      <div className="form-flow">
        <Input label="Código" required hint="A classe vem do 1.º dígito (PGC-NIRF)." value={f.code ?? ''} onChange={(e) => setF({ ...f, code: e.target.value })} />
        <Input label="Nome" required value={f.name ?? ''} onChange={(e) => setF({ ...f, name: e.target.value })} />
        <Select label="Natureza" value={f.nature ?? 'DEVEDORA'} onChange={(e) => setF({ ...f, nature: e.target.value as AccountNature })}
          options={[{ value: 'DEVEDORA', label: 'Devedora' }, { value: 'CREDORA', label: 'Credora' }]} />
        <Checkbox label="Aceita lançamentos (conta folha)" checked={f.postable} onChange={(v) => setF({ ...f, postable: v })} />
      </div>
    </Modal>
  );
}
