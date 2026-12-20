/**
 * Os meus recibos e férias — equivalente web do MySelfServiceDialog do desktop (auto-serviço do colaborador).
 * O servidor limita cada lista ao colaborador ligado à conta; o pedido de férias vai sem employeeId.
 */
import { useEffect, useState } from 'react';
import { HiOutlineIdentification, HiOutlinePlus, HiOutlineArrowPath } from 'react-icons/hi2';
import { Button, DataTable, Input, Modal, PageHeader, StatusBadge, Tabs, useTab } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { hrPayrollApi } from '@/api/modules/hrPayroll';
import { hrTimeSheetApi } from '@/api/modules/hrTimeSheet';
import { fmtDate, fmtMoney } from '@/lib/format';
import type { CreateVacationRequest } from '@/contracts/generated';

const KEY = ['meu-perfil'];
const inDays = (n: number) => {
  const d = new Date(); d.setDate(d.getDate() + n);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
};

export default function MeuPerfilPage() {
  const [tab, setTab] = useTab('payslips');
  const payslips = useApi([...KEY, 'payslips'], hrPayrollApi.getAllPayslips);
  const vacations = useApi([...KEY, 'vacations'], hrTimeSheetApi.getAllVacations);
  const [open, setOpen] = useState(false);
  return (
    <>
      <PageHeader title="Os meus recibos e férias" subtitle="Os seus recibos de salário e os seus pedidos de férias." icon={<HiOutlineIdentification />}
        actions={<>
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => { payslips.refetch(); vacations.refetch(); }}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setOpen(true)}>Pedir férias</Button>
        </>} />
      <Tabs active={tab} onChange={setTab} tabs={[{ id: 'payslips', label: 'Recibos de salário' }, { id: 'vacations', label: 'Férias' }]} />
      {tab === 'payslips' ? (
        <DataTable rows={payslips.data} loading={payslips.isLoading} searchPlaceholder="Pesquisar recibos…" columns={[
          { key: 'payslipNumber', header: 'Recibo' },
          { key: 'period', header: 'Período', value: (p) => `${p.year}-${String(p.month).padStart(2, '0')}`, render: (p) => `${String(p.month).padStart(2, '0')}/${p.year}` },
          { key: 'grossPay', header: 'Bruto', align: 'right', render: (p) => fmtMoney(p.grossPay) },
          { key: 'totalDeductions', header: 'Descontos', align: 'right', render: (p) => fmtMoney(p.totalDeductions) },
          { key: 'netPay', header: 'Líquido', align: 'right', render: (p) => fmtMoney(p.netPay) },
          { key: 'status', header: 'Estado', render: (p) => <StatusBadge status={p.status} /> },
        ]} />
      ) : (
        <DataTable rows={vacations.data} loading={vacations.isLoading} searchPlaceholder="Pesquisar pedidos…" columns={[
          { key: 'startDate', header: 'Início', render: (v) => fmtDate(v.startDate) },
          { key: 'endDate', header: 'Fim', render: (v) => fmtDate(v.endDate) },
          { key: 'totalDays', header: 'Dias úteis', align: 'right' },
          { key: 'status', header: 'Estado', render: (v) => <StatusBadge status={v.status} /> },
          { key: 'decisionBy', header: 'Decidido por' },
          { key: 'rejectionReason', header: 'Motivo da rejeição' },
        ]} />
      )}
      <RequestVacationModal open={open} onClose={() => setOpen(false)} />
    </>
  );
}

function RequestVacationModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const [start, setStart] = useState(inDays(7));
  const [end, setEnd] = useState(inDays(21));
  const [notes, setNotes] = useState('');
  useEffect(() => { if (open) { setStart(inDays(7)); setEnd(inDays(21)); setNotes(''); } }, [open]);
  const send = useAction((req: CreateVacationRequest) => hrTimeSheetApi.submitVacation(req), {
    success: 'Pedido de férias enviado para aprovação.', invalidate: [KEY, ['hr']], onSuccess: onClose,
  });
  return (
    <Modal open={open} onClose={onClose} title="Pedir férias" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={send.isPending} disabled={!start || !end}
          onClick={() => send.mutate({ employeeId: null, startDate: start, endDate: end, yearReference: Number(start.slice(0, 4)), notes: notes.trim() || null })}>
          Enviar pedido</Button></>}>
      <p className="mb-3 text-sm text-muted">O pedido segue para aprovação do gestor.</p>
      <div className="form-flow">
        <Input label="Data de início" type="date" value={start} onChange={(e) => setStart(e.target.value)} />
        <Input label="Data de fim" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
        <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}
