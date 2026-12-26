/**
 * Risco de Crédito & Cobrança (Antiguidade) — CreditRiskPanel + CreditRiskViewCoordinator +
 * CreditRiskOperationsCoordinator (carta de cobrança PDF) + CreditExceptionDialog.
 */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiOutlineArrowPath, HiOutlineBanknotes, HiOutlineDocumentText, HiOutlineExclamationTriangle, HiOutlineLockOpen,
  HiOutlineNoSymbol, HiOutlineUserMinus, HiOutlineWallet,
} from 'react-icons/hi2';
import {
  Badge, Button, DataTable, ErrorState, Input, KpiCard, KpiGrid, Modal, SearchInput, Select, Textarea, type Column, type Tone,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { openBlob } from '@/api/http';
import { useSession } from '@/auth/session';
import { creditRiskApi } from '@/api/modules/customers';
import type { ClientCreditRiskDTO, CreditRiskLevel } from '@/contracts/generated';
import { fmtMoney, today } from '@/lib/format';
import { ROLE_LABELS } from '@/lib/labels';
import { parseAmount } from './validation';

/** CreditRiskLevel.label() */
export const RISK_LABELS: Record<CreditRiskLevel, string> = { LOW: 'Baixo', MEDIUM: 'Médio', HIGH: 'Alto', CRITICAL: 'Crítico' };
const RISK_TONES: Record<CreditRiskLevel, Tone> = { LOW: 'green', MEDIUM: 'amber', HIGH: 'red', CRITICAL: 'red' };

const FILTERS = [
  { value: 'ALL', label: 'Todos os Riscos' },
  { value: 'CRIT_HIGH', label: 'Apenas Crítico / Alto' },
  { value: 'BLOCKED', label: 'Apenas Bloqueados' },
  { value: 'CRITICAL', label: 'Crítico' },
  { value: 'HIGH', label: 'Alto' },
  { value: 'MEDIUM', label: 'Médio' },
  { value: 'LOW', label: 'Baixo' },
];

function matchesRisk(c: ClientCreditRiskDTO, f: string): boolean {
  switch (f) {
    case 'BLOCKED': return c.isBlocked;
    case 'CRIT_HIGH': return c.riskLevel === 'CRITICAL' || c.riskLevel === 'HIGH';
    case 'CRITICAL': case 'HIGH': case 'MEDIUM': case 'LOW': return c.riskLevel === f;
    default: return true;
  }
}

function situation(c: ClientCreditRiskDTO): { label: string; tone: Tone } {
  if (c.isBlocked) return { label: 'BLOQUEADO', tone: 'red' };
  if (c.blockReason != null) return { label: 'EXCEPÇÃO', tone: 'amber' };
  return { label: 'NORMAL', tone: 'green' };
}

export function CreditRiskTab() {
  const canChange = useCanChangeRecords();
  const [reference, setReference] = useState(today());
  const [riskFilter, setRiskFilter] = useState('ALL');
  const [q, setQ] = useState('');
  const [exceptionFor, setExceptionFor] = useState<ClientCreditRiskDTO | null>(null);

  const summary = useApi(['customers', 'credit-risk', 'summary', reference], () => creditRiskApi.getSummary(reference || undefined));
  const clients = useApi(['customers', 'credit-risk', 'clients', reference], () => creditRiskApi.getClientsRisk(reference || undefined));

  const rows = useMemo(() => {
    const term = q.trim().toLowerCase();
    return (clients.data ?? []).filter((c) => matchesRisk(c, riskFilter)
      && (!term || [c.clientName, c.clientTaxId, c.email].some((v) => v?.toLowerCase().includes(term))));
  }, [clients.data, riskFilter, q]);

  const notice = useAction(async (c: ClientCreditRiskDTO) => {
    if (!c.totalOverdue || c.totalOverdue <= 0) {
      toast(`O cliente ${c.clientName} não possui faturas vencidas em mora.`);
      return;
    }
    await openBlob(creditRiskApi.getNoticePdf(c.clientId!, reference || undefined));
  });

  const refresh = () => { summary.refetch(); clients.refetch(); };
  const s = summary.data;

  const columns: Column<ClientCreditRiskDTO>[] = [
    { key: 'clientId', header: 'ID', wideOnly: true },
    { key: 'clientName', header: 'Cliente', render: (c) => <span className="font-medium">{c.clientName}</span> },
    { key: 'clientTaxId', header: 'NUIT', wideOnly: true, render: (c) => c.clientTaxId ?? '-' },
    { key: 'creditLimit', header: 'Limite (MT)', wideOnly: true, align: 'right', render: (c) => (c.creditLimit != null ? fmtMoney(c.creditLimit) : 'Livre') },
    { key: 'totalDebt', header: 'Dívida Total', align: 'right', render: (c) => fmtMoney(c.totalDebt ?? 0) },
    { key: 'availableCredit', header: 'Disponível', wideOnly: true, align: 'right', render: (c) => (c.availableCredit != null ? fmtMoney(c.availableCredit) : 'Livre') },
    { key: 'corrente', header: 'Corrente', wideOnly: true, align: 'right', render: (c) => fmtMoney(c.corrente ?? 0) },
    { key: 'ate30', header: '1-30d', wideOnly: true, align: 'right', render: (c) => fmtMoney(c.ate30 ?? 0) },
    { key: 'de31a60', header: '31-60d', wideOnly: true, align: 'right', render: (c) => fmtMoney(c.de31a60 ?? 0) },
    { key: 'de61a90', header: '61-90d', wideOnly: true, align: 'right', render: (c) => fmtMoney(c.de61a90 ?? 0) },
    { key: 'maisDe90', header: '>90d', align: 'right', render: (c) => fmtMoney(c.maisDe90 ?? 0) },
    { key: 'totalOverdue', header: 'Total em Mora', align: 'right', render: (c) => <span className={(c.totalOverdue ?? 0) > 0 ? 'font-semibold text-red-600' : ''}>{fmtMoney(c.totalOverdue ?? 0)}</span> },
    { key: 'maxDaysOverdue', header: 'Atraso', align: 'right', render: (c) => (c.maxDaysOverdue > 0 ? `${c.maxDaysOverdue} d` : '-') },
    { key: 'riskLevel', header: 'Nível Risco', render: (c) => (c.riskLevel ? <Badge tone={RISK_TONES[c.riskLevel]}>{RISK_LABELS[c.riskLevel]}</Badge> : '—') },
    { key: 'situation', header: 'Situação', value: (c) => situation(c).label, render: (c) => { const st = situation(c); return <Badge tone={st.tone}>{st.label}</Badge>; } },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (c) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlineDocumentText />} loading={notice.isPending && notice.variables?.clientId === c.clientId}
            onClick={() => notice.mutate(c)}>Carta Cobrança</Button>
          {canChange && <Button size="xs" variant="success" icon={<HiOutlineLockOpen />} onClick={() => setExceptionFor(c)}>Pedir Excepção</Button>}
        </div>
      ),
    },
  ];

  return (
    <>
      <KpiGrid>
        <KpiCard label="Total a receber" value={fmtMoney(s?.totalReceivable ?? 0)} hint="Carteira global em aberto" icon={<HiOutlineWallet />} tone="blue" />
        <KpiCard label="Saldo em mora" value={fmtMoney(s?.totalOverdue ?? 0)} hint="Valores vencidos em atraso" icon={<HiOutlineExclamationTriangle />} tone="amber" />
        <KpiCard label="Clientes bloqueados" value={s?.blockedClientsCount ?? 0} hint="Vendas a crédito suspensas" icon={<HiOutlineNoSymbol />} tone="red" />
        <KpiCard label="Risco elevado / crítico" value={(s?.criticalRiskCount ?? 0) + (s?.highRiskCount ?? 0)} hint="Atrasos > 30d ou limite excedido" icon={<HiOutlineUserMinus />} tone="red" />
      </KpiGrid>
      {clients.error ? <ErrorState error={clients.error} onRetry={refresh} /> : (
        <DataTable columns={columns} rows={rows} loading={clients.isLoading} search={false} rowKey={(c) => c.clientId ?? 0}
          toolbar={
            <>
              <Input type="date" value={reference} onChange={(e) => setReference(e.target.value)} className="w-40" title="Data de referência" />
              <Select value={riskFilter} onChange={(e) => setRiskFilter(e.target.value)} options={FILTERS} className="w-52" />
              <SearchInput value={q} onChange={setQ} placeholder="Pesquisar cliente, NUIT, email..." className="w-64" />
              <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={refresh}>Actualizar</Button>
            </>
          } />
      )}
      {exceptionFor && <CreditExceptionDialog key={exceptionFor.clientId ?? 0} client={exceptionFor} onClose={() => setExceptionFor(null)} />}
    </>
  );
}

/** CreditExceptionDialog — pedido de excepção de crédito para aprovação da gerência. */
function CreditExceptionDialog({ client, onClose }: { client: ClientCreditRiskDTO | null; onClose: () => void }) {
  const username = useSession((s) => s.username);
  const [amount, setAmount] = useState('');
  const [reason, setReason] = useState('');

  const submit = useAction(
    () => creditRiskApi.requestCreditException({
      clientId: client!.clientId, requestedAmount: parseAmount(amount), reason: reason.trim(), salesperson: username,
    }),
    {
      success: (a) => `Pedido de excepção de crédito de ${fmtMoney(a?.amount)} para ${client?.clientName} submetido ao perfil ${ROLE_LABELS[a?.requiredRole ?? ''] ?? a?.requiredRole ?? '—'}.`,
      invalidate: [['customers', 'credit-risk']],
      onSuccess: onClose,
    },
  );

  const send = () => {
    const v = parseAmount(amount);
    if (v === null || Number.isNaN(v) || v <= 0) { toast.error('Introduza um valor válido para o crédito.'); return; }
    if (reason.trim().length < 10) { toast.error('A justificação deve conter pelo menos 10 caracteres explicativos.'); return; }
    submit.mutate();
  };

  return (
    <Modal open={!!client} onClose={onClose} title="Pedido de Excepção de Crédito" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" icon={<HiOutlineBanknotes />} loading={submit.isPending} onClick={send}>Submeter à Gerência</Button></>}>
      {client && (
        <div className="form-flow">
          <p className="text-sm text-muted">O pedido segue para aprovação da gerência.</p>
          <Input label="Cliente" readOnly value={`${client.clientName} (NUIT: ${client.clientTaxId ?? '-'})`} />
          <Input label="Valor de Crédito Adicional Requerido (MT)" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} required autoFocus />
          <Textarea label="Justificação Comercial / Motivo da Excepção" value={reason} onChange={(e) => setReason(e.target.value)} required />
        </div>
      )}
    </Modal>
  );
}
