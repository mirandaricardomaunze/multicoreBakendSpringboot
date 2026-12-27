/** Progresso em Tempo Real, Ranking da Equipa e Prémios & Bónus — performance/ProgressTab, RankingTab, BonusTab. */
import { useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineAdjustmentsHorizontal, HiOutlineArrowPath, HiOutlineCheck, HiOutlinePrinter, HiOutlineDocumentCurrencyDollar } from 'react-icons/hi2';
import { Badge, Button, Card, ConfirmDialog, DataTable, EmptyState, ErrorState, Input, Loading, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { openBlob } from '@/api/http';
import { useSession } from '@/auth/session';
import { performanceApi } from '@/api/modules/performance';
import type { BonusStatus, EmployeeRankingDTO, SalesGoalBonusDTO, SalesGoalProgressDTO } from '@/contracts/generated';
import { daysAgo, firstDayOfMonth, fmtInt, fmtMoney, today } from '@/lib/format';
import { ALERTS, BONUS_STATUS } from './labels';

/* ───────────── Progresso ───────────── */

export function ProgressTab() {
  const companyId = useSession((s) => s.activeCompanyId);
  const q = useApi(['performance', 'progress'], () => performanceApi.getActiveGoalsSummary(companyId), { enabled: companyId != null });
  return (
    <div className="space-y-3">
      <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => q.refetch()}>Actualizar Progresso</Button>
      {q.isLoading ? <Loading label="A carregar progresso das metas…" /> : q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} />
        : !q.data?.length ? <EmptyState title="Nenhuma meta comercial activa no momento." />
        : q.data.map((p) => <GoalProgressCard key={p.goalId ?? p.goalName} p={p} />)}
    </div>
  );
}

function GoalProgressCard({ p }: { p: SalesGoalProgressDTO }) {
  const pct = p.progressPct ?? 0;
  const alert = p.alertLevel ? ALERTS[p.alertLevel] : ALERTS.NONE;
  const bar = ({ green: 'bg-emerald-500', amber: 'bg-amber-500', red: 'bg-red-500', blue: 'bg-blue-500', slate: 'bg-slate-400' } as Record<string, string>)[alert.tone] ?? 'bg-slate-400';
  const stat = (label: string, value: string) => (
    <div><div className="text-xs text-muted">{label}</div><div className="text-sm font-semibold">{value}</div></div>
  );
  return (
    <Card>
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div className="font-semibold">{p.goalName} ({p.scopeLabel ?? p.scope})</div>
        <div className="flex gap-2">
          <Badge tone={p.isOnTrack ? 'green' : 'red'}>{p.isOnTrack ? 'No Ritmo' : 'Atrasado'}</Badge>
          <Badge tone={alert.tone}>{alert.label}</Badge>
        </div>
      </div>
      <div className="relative mb-3 h-6 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
        <div className={`h-full ${bar}`} style={{ width: `${Math.max(0, Math.min(100, pct))}%` }} />
        <span className="absolute inset-0 flex items-center justify-center text-xs font-semibold">{pct}% Concluído</span>
      </div>
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        {stat('Receita Actual', `${fmtMoney(p.currentRevenue ?? 0)} / ${fmtMoney(p.targetRevenue ?? 0)}`)}
        {stat('Margem Bruta', `${fmtMoney(p.currentMargin ?? 0)} / ${fmtMoney(p.targetMargin ?? 0)}`)}
        {stat('Projecção Fim do Período', fmtMoney(p.projectedRevenue ?? 0))}
        {stat('Prémio Estimado', fmtMoney(p.bonusEstimate ?? 0))}
      </div>
      <div className="mt-2 text-xs text-muted">{p.daysElapsed} de {p.daysTotal} dias decorridos</div>
    </Card>
  );
}

/* ───────────── Ranking ───────────── */

const RANK_PERIODS = [
  { value: 'MONTH', label: 'Este Mês' }, { value: 'LAST7', label: 'Últimos 7 Dias' },
  { value: 'LAST30', label: 'Últimos 30 Dias' }, { value: 'YEAR', label: 'Este Ano' },
];
function resolveDates(p: string): [string, string] {
  const t = today();
  switch (p) {
    case 'LAST7': return [daysAgo(7), t];
    case 'LAST30': return [daysAgo(30), t];
    case 'YEAR': return [`${t.slice(0, 4)}-01-01`, t];
    default: return [firstDayOfMonth(), t];
  }
}

export function RankingTab() {
  const companyId = useSession((s) => s.activeCompanyId);
  const [period, setPeriod] = useState('MONTH');
  const [from, to] = resolveDates(period);
  const q = useApi(['performance', 'ranking', from, to], () => performanceApi.getRanking(companyId, from, to), { enabled: companyId != null });
  const print = useAction(() => openBlob(performanceApi.printReport(companyId, from, to)));

  const columns: Column<EmployeeRankingDTO>[] = [
    { key: 'rank', header: 'Posição', render: (r) => <span className="font-bold">{r.rank}º</span> },
    { key: 'employeeName', header: 'Colaborador', render: (r) => <span className="font-medium">{r.employeeName}</span> },
    { key: 'revenue', header: 'Receita Gerada (MT)', align: 'right', render: (r) => fmtMoney(r.revenue ?? 0) },
    { key: 'grossMargin', header: 'Margem Bruta (MT)', align: 'right', render: (r) => fmtMoney(r.grossMargin ?? 0) },
    { key: 'avgTicket', header: 'Valor Médio (MT)', align: 'right', render: (r) => fmtMoney(r.avgTicket ?? 0) },
    { key: 'invoiceCount', header: 'Nº Faturas', align: 'right', render: (r) => fmtInt(r.invoiceCount) },
    { key: 'goalProgressPct', header: '% Meta', align: 'right', render: (r) => `${r.goalProgressPct ?? 0}%` },
  ];

  if (q.error) return <ErrorState error={q.error} onRetry={() => q.refetch()} />;
  return (
    <DataTable columns={columns} rows={q.data} loading={q.isLoading} rowKey={(r, i) => `${r.employeeId ?? "sem-colaborador"}-${i}`} searchPlaceholder="Pesquisar colaborador…"
      toolbar={
        <>
          <Select value={period} onChange={(e) => setPeriod(e.target.value)} options={RANK_PERIODS} className="w-44" />
          <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button variant="secondary" size="sm" icon={<HiOutlinePrinter />} loading={print.isPending} onClick={() => print.mutate()}>Imprimir Relatório PDF</Button>
        </>
      } />
  );
}

/* ───────────── Prémios ───────────── */

export function BonusTab() {
  const companyId = useSession((s) => s.activeCompanyId);
  const selfApproval = useSelfApproval();
  const [status, setStatus] = useState<BonusStatus | ''>('');
  const [approving, setApproving] = useState<SalesGoalBonusDTO | null>(null);
  const [adjusting, setAdjusting] = useState<SalesGoalBonusDTO | null>(null);
  const [integrating, setIntegrating] = useState<SalesGoalBonusDTO | null>(null);
  const q = useApi(['performance', 'bonuses', status], () => performanceApi.getBonuses(companyId, status || null), { enabled: companyId != null });

  const approve = useAction((b: SalesGoalBonusDTO) => performanceApi.approveBonus(b.id!, { approvedAmount: b.calculatedAmount, justification: 'Aprovado via web' }), {
    success: () => `Prémio de ${fmtMoney(approving?.calculatedAmount)} de ${approving?.employeeName} aprovado.`,
    invalidate: [['performance']], onSuccess: () => setApproving(null),
  });

  const guardPaid = (b: SalesGoalBonusDTO, action: string, then: () => void) => {
    if (b.status === 'PAID') toast.error(`Este prémio já se encontra pago e não pode ser ${action}.`);
    else then();
  };

  const columns: Column<SalesGoalBonusDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'goalName', header: 'Meta Comercial' },
    { key: 'employeeName', header: 'Colaborador', render: (b) => b.employeeName ?? 'Equipa' },
    { key: 'calculatedAmount', header: 'Calculado (MT)', align: 'right', render: (b) => fmtMoney(b.calculatedAmount ?? 0) },
    { key: 'approvedAmount', header: 'Aprovado (MT)', align: 'right', render: (b) => fmtMoney(b.approvedAmount ?? 0) },
    { key: 'justification', header: 'Justificação', className: 'max-w-full sm:w-[220px] truncate', render: (b) => b.justification ?? '-' },
    { key: 'status', header: 'Estado', render: (b) => (b.status ? <Badge tone={BONUS_STATUS[b.status].tone}>{BONUS_STATUS[b.status].label}</Badge> : '-') },
    { key: 'approvedBy', header: 'Aprovador', render: (b) => b.approvedBy ?? '-' },
    { key: 'payslipId', header: 'Recibo ID', render: (b) => (b.payslipId != null ? `#${b.payslipId}` : '-') },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (b) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="success" icon={<HiOutlineCheck />} disabledReason={selfApproval(b.createdBy)} onClick={() => guardPaid(b, 're-aprovado', () => setApproving(b))}>Aprovar</Button>
          <Button size="xs" variant="outline" icon={<HiOutlineAdjustmentsHorizontal />} onClick={() => guardPaid(b, 'ajustado', () => setAdjusting(b))}>Ajustar</Button>
          <Button size="xs" variant="outline" icon={<HiOutlineDocumentCurrencyDollar />}
            onClick={() => (b.status !== 'APPROVED' ? toast.error('Apenas prémios no estado APROVADO podem ser integrados na folha salarial.') : setIntegrating(b))}>
            Integrar na Folha
          </Button>
        </div>
      ),
    },
  ];

  if (q.error) return <ErrorState error={q.error} onRetry={() => q.refetch()} />;
  return (
    <>
      <DataTable columns={columns} rows={q.data} loading={q.isLoading} searchPlaceholder="Pesquisar prémios…"
        toolbar={
          <>
            <Select value={status} onChange={(e) => setStatus(e.target.value as BonusStatus | '')} className="w-40"
              options={[{ value: '', label: 'Todos' }, { value: 'PENDING', label: 'Pendentes' }, { value: 'APPROVED', label: 'Aprovados' }, { value: 'PAID', label: 'Pagos' }, { value: 'CANCELLED', label: 'Cancelados' }]} />
            <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          </>
        } />
      <ConfirmDialog open={!!approving} onClose={() => setApproving(null)} loading={approve.isPending} tone="success"
        title="Aprovar Prémio Comercial" confirmLabel="Aprovar"
        message={`Confirmar aprovação do prémio de ${fmtMoney(approving?.calculatedAmount)} para ${approving?.employeeName ?? 'Equipa'}?`}
        onConfirm={() => approving && approve.mutate(approving)} />
      {adjusting && <AdjustDialog bonus={adjusting} onClose={() => setAdjusting(null)} />}
      {integrating && <IntegrateDialog bonus={integrating} onClose={() => setIntegrating(null)} />}
    </>
  );
}

function AdjustDialog({ bonus, onClose }: { bonus: SalesGoalBonusDTO; onClose: () => void }) {
  const [amount, setAmount] = useState(bonus.approvedAmount != null ? String(bonus.approvedAmount) : '');
  const [justification, setJustification] = useState('');
  const adjust = useAction((v: { adjustedAmount: number; justification: string }) => performanceApi.adjustBonus(bonus.id!, v), {
    success: (r) => `Prémio de ${bonus.employeeName ?? 'Equipa'} ajustado para ${fmtMoney(r?.approvedAmount ?? Number(amount))}.`,
    invalidate: [['performance']], onSuccess: onClose,
  });
  const submit = () => {
    const n = Number(amount.trim().replace(',', '.'));
    if (!amount.trim() || !Number.isFinite(n) || !justification.trim()) { toast.error('Indique um valor numérico válido e uma justificação.'); return; }
    adjust.mutate({ adjustedAmount: n, justification: justification.trim() });
  };
  return (
    <Modal open onClose={onClose} title="Ajustar Prémio Comercial" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={adjust.isPending} onClick={submit}>Guardar Ajuste</Button></>}>
      <div className="form-flow">
        <p className="text-sm text-muted">O novo valor substitui o aprovado, com justificação.</p>
        <Input label="Novo Valor Aprovado (MT)" required inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
        <Input label="Justificação do Ajuste" required value={justification} onChange={(e) => setJustification(e.target.value)} />
      </div>
    </Modal>
  );
}

function IntegrateDialog({ bonus, onClose }: { bonus: SalesGoalBonusDTO; onClose: () => void }) {
  const [month, setMonth] = useState(today().slice(0, 7));
  const integrate = useAction((v: { year: number; month: number }) => performanceApi.integrateBonusWithPayroll(bonus.id!, v.year, v.month), {
    success: () => `Prémio de ${bonus.employeeName ?? 'Equipa'} integrado no recibo de vencimento de ${month.slice(5)}/${month.slice(0, 4)}.`,
    invalidate: [['performance']], onSuccess: onClose,
  });
  const submit = () => {
    if (!/^\d{4}-\d{2}$/.test(month)) { toast.error('Indique o ano e mês da folha.'); return; }
    integrate.mutate({ year: Number(month.slice(0, 4)), month: Number(month.slice(5, 7)) });
  };
  return (
    <Modal open onClose={onClose} title="Integrar na Folha Salarial" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button icon={<HiOutlineCheck />} loading={integrate.isPending} onClick={submit}>Integrar</Button></>}>
      <div className="space-y-3">
        <p className="text-sm text-muted">Prémio de {bonus.employeeName ?? 'Equipa'} no recibo de vencimento do mês indicado.</p>
        <Input label="Ano e mês da folha salarial" type="month" required value={month} onChange={(e) => setMonth(e.target.value)} />
      </div>
    </Modal>
  );
}
