/**
 * A Minha Assinatura — ConfigSubscriptionPanel / ConfigSubscriptionCardRenderer + SubscriptionRenewalDialog
 * (com o fluxo de pagamento móvel do MobilePaymentWorkflowCoordinator: iniciar, consultar estado a cada 2 s, 60 s de limite).
 */
import { useEffect, useRef, useState } from 'react';
import { HiArrowPath, HiOutlineSparkles } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, Card, ErrorState, FormGrid, Input, Loading, Modal, Select, Textarea, toastWarning } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText } from '@/api/http';
import { configMobilePaymentApi, subscriptionApi } from '@/api/modules/configSubscription';
import { useSession } from '@/auth/session';
import type { MobilePaymentProvider } from '@/contracts/generated';
import { fmtDate, fmtMoney } from '@/lib/format';
import { cn } from '@/lib/cn';

const days = (n: number) => { const a = Math.abs(n); return `${a} ${a === 1 ? 'dia' : 'dias'}`; };

export function SubscriptionTab() {
  const q = useApi(['config', 'subscription'], subscriptionApi.getMySubscription);
  const [renew, setRenew] = useState(false);
  const sub = q.data;
  const statusCls = (s?: string | null) => (s === 'ACTIVE' || s === 'TRIAL' ? 'text-emerald-600' : s === 'EXPIRED' || s === 'SUSPENDED' ? 'text-red-600' : '');
  const d = sub?.daysRemaining;
  const daysText = d == null ? '—' : d < 0 ? `Expirada há ${days(d)}` : d === 0 ? 'Expira hoje' : days(d);
  const daysCls = d == null ? '' : d < 0 ? 'text-red-600' : d <= 7 ? 'text-amber-600' : 'text-emerald-600';
  const Field = ({ label, value, cls }: { label: string; value: string; cls?: string }) => (
    <div><div className="text-xs text-muted">{label}</div><div className={cn('text-lg font-semibold', cls)}>{value}</div></div>
  );
  return (
    <Card title="Estado da Assinatura" actions={<>
      <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
      <Button size="sm" variant="success" icon={<HiOutlineSparkles />} onClick={() => setRenew(true)}>Renovar / Activar Plano</Button>
    </>}>
      {q.isLoading ? <Loading /> : q.error ? <ErrorState error={new Error(`Não foi possível carregar a assinatura. ${q.error.message}`)} onRetry={() => q.refetch()} />
        : !sub || !sub.hasSubscription ? (
          <div className="py-8 text-center"><div className="text-lg font-semibold">Sem assinatura definida</div><div className="text-sm text-muted">A sua empresa ainda não tem um plano associado.</div></div>
        ) : (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Field label="Empresa" value={sub.companyName ?? '—'} />
            <Field label="Plano" value={sub.planLabel ?? '—'} />
            <Field label="Estado" value={sub.statusLabel ?? '—'} cls={statusCls(sub.status)} />
            <Field label="Válida até" value={fmtDate(sub.validUntil)} />
            <Field label="Dias restantes" value={daysText} cls={daysCls} />
            <Field label="Mensalidade" value={sub.monthlyPrice == null ? '—' : fmtMoney(sub.monthlyPrice)} />
          </div>
        )}
      {renew && <SubscriptionRenewalDialog onClose={() => setRenew(false)} />}
    </Card>
  );
}

const PLANS = [
  { value: 'PRO', label: 'PRO — Profissional (3.500 MT/mês)', monthly: 3500 },
  { value: 'BASIC', label: 'BASIC — Básico (1.500 MT/mês)', monthly: 1500 },
  { value: 'ENTERPRISE', label: 'ENTERPRISE — Empresarial (7.500 MT/mês)', monthly: 7500 },
];
const PERIODS = [
  { value: 1, label: '1 Mês (Sem desconto)' }, { value: 3, label: '3 Meses (5% de Desconto)' },
  { value: 6, label: '6 Meses (10% de Desconto)' }, { value: 12, label: '12 Meses (15% Desconto Anual)' },
];
function total(plan: string, months: number) {
  let t = (PLANS.find((p) => p.value === plan)?.monthly ?? 3500) * months;
  if (months >= 12) t *= 0.85; else if (months >= 6) t *= 0.9; else if (months >= 3) t *= 0.95;
  return Math.round(t * 100) / 100;
}
const discountLabel = (m: number) => (m >= 12 ? '(15% de Desconto Anual Aplicado)' : m >= 6 ? '(10% de Desconto Semestral)' : m >= 3 ? '(5% de Desconto Trimestral)' : '');

export function SubscriptionRenewalDialog({ onClose }: { onClose: () => void }) {
  const [plan, setPlan] = useState('PRO');
  const [months, setMonths] = useState(1);
  const [method, setMethod] = useState<'MPESA' | 'EMOLA' | 'BANK'>('MPESA');
  const [phone, setPhone] = useState('');
  const [ref, setRef] = useState('');
  const [notes, setNotes] = useState('');
  const [mobile, setMobile] = useState<{ provider: MobilePaymentProvider; phone: string } | null>(null);
  const amount = total(plan, months);

  const renew = useAction(subscriptionApi.renewSubscription, {
    invalidate: [['config', 'subscription']],
    onSuccess: (r) => { if (r?.success) { toast.success(r.message ?? 'Plano activado.'); onClose(); } else toastWarning(r?.message ?? 'Aviso'); },
  });

  const submit = () => {
    if (method === 'BANK') {
      if (!ref.trim()) return toast.error('Referência Obrigatória: por favor introduza o número do comprovativo ou referência.');
      renew.mutate({ plan, months, paymentMethod: 'BANK_TRANSFER', phoneNumber: null, reference: ref.trim(), notes: notes.trim() });
    } else {
      if (!phone.trim()) return toast.error('Telemóvel Obrigatório: por favor introduza o número de telemóvel.');
      setMobile({ provider: method, phone: phone.trim() });
    }
  };
  const onApproved = (approvedRef: string) => {
    const prov = mobile!.provider;
    setMobile(null);
    subscriptionApi.renewSubscription({ plan, months, paymentMethod: prov, phoneNumber: phone.trim(), reference: approvedRef, notes: `Pagamento aprovado via ${prov === 'MPESA' ? 'M-Pesa' : 'e-Mola'}` })
      .then((r) => {
        if (r?.success) { toast.success(`Plano activado por ${months} ${months === 1 ? 'mês' : 'meses'} (referência ${approvedRef}).`); onClose(); }
        else toastWarning(r?.message ?? 'Aviso');
      })
      .catch((e) => toast.error(`Não foi possível finalizar activação: ${errorText(e)}`));
  };

  return (
    <Modal open onClose={onClose} size="sm" title={<div>Activar ou Renovar Plano do Sistema<div className="text-xs font-normal text-muted">Seleccione o seu plano comercial e efectue o pagamento.</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={renew.isPending} onClick={submit}>{method === 'BANK' ? 'Submeter Comprovativo' : 'Enviar Pedido USSD'}</Button></>}>
      <div className="space-y-4">
        <FormGrid>
          <Select label="Plano comercial pretendido" value={plan} onChange={(e) => setPlan(e.target.value)} options={PLANS} />
          <Select label="Período de subscrição" value={months} onChange={(e) => setMonths(Number(e.target.value))} options={PERIODS} />
        </FormGrid>
        <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2 rounded-lg border border-hairline p-3">
          <div className="text-sm font-semibold">VALOR TOTAL: <span className="text-xs font-normal text-emerald-600">{discountLabel(months)}</span></div>
          <div className="text-xl font-bold">{fmtMoney(amount)}</div>
        </div>
        <div>
          <div className="mb-1 text-sm font-semibold">Forma de Pagamento:</div>
          <div className="flex flex-wrap gap-3 text-sm">
            {([['MPESA', 'M-Pesa (pedido no telemóvel)'], ['EMOLA', 'e-Mola (pedido no telemóvel)'], ['BANK', 'Transferência Bancária / Comprovativo Manual']] as const).map(([v, l]) => (
              <label key={v} className="inline-flex items-center gap-1.5"><input type="radio" checked={method === v} onChange={() => setMethod(v)} />{l}</label>
            ))}
          </div>
        </div>
        {method === 'BANK' ? (
          <div className="space-y-2 rounded-lg border border-hairline p-3">
            <p className="text-xs text-muted">Coordenadas Bancárias da Plataforma: Millennium BIM: 123456789 | BCI: 987654321</p>
            <Input label="Referência do Pagamento" placeholder="Nº de Comprovativo ou Código de Depósito" value={ref} onChange={(e) => setRef(e.target.value)} />
            <Textarea label="Observações adicionais" rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} />
          </div>
        ) : (
          <Input label="Número de Telemóvel para receber o prompt de PIN" placeholder="Ex.: 84 123 4567 ou 86 123 4567" value={phone} onChange={(e) => setPhone(e.target.value)} />
        )}
      </div>
      {mobile && <MobilePaymentDialog provider={mobile.provider} phone={mobile.phone} amount={amount} onCancel={() => setMobile(null)} onApproved={onApproved} />}
    </Modal>
  );
}

/** Pagamento móvel (USSD) — MobilePaymentModal / MobilePaymentWorkflowCoordinator. */
function MobilePaymentDialog({ provider, phone, amount, onCancel, onApproved }: {
  provider: MobilePaymentProvider; phone: string; amount: number; onCancel: () => void; onApproved: (ref: string) => void;
}) {
  const { activeCompanyId, username } = useSession.getState();
  const [txId, setTxId] = useState<string | null>(null);
  const [remaining, setRemaining] = useState(60);
  const [state, setState] = useState<'starting' | 'waiting' | 'failed' | 'timeout'>('starting');
  const [message, setMessage] = useState('A enviar pedido USSD ao telemóvel...');
  const done = useRef(false);
  const availability = useApi(['config', 'mobile-availability'], configMobilePaymentApi.getMobilePaymentAvailability, { retry: false });

  useEffect(() => {
    configMobilePaymentApi.initiateMobilePayment({ provider, phoneNumber: phone, amount, reference: `POS-${Date.now()}`, companyId: activeCompanyId, operator: username })
      .then((r) => { setTxId(r?.transactionId ?? null); setState('waiting'); setMessage('Aguarde a confirmação do PIN no telemóvel do cliente.'); })
      .catch((e) => { setState('failed'); setMessage(errorText(e)); });
  }, [provider, phone, amount, activeCompanyId, username]);

  useEffect(() => {
    if (state !== 'waiting' || !txId) return;
    const tick = setInterval(() => setRemaining((r) => {
      if (r <= 1) { setState('timeout'); setMessage('O tempo para confirmar o pagamento esgotou.'); return 0; }
      return r - 1;
    }), 1000);
    const poll = setInterval(() => {
      configMobilePaymentApi.getMobilePaymentStatus(txId, activeCompanyId).then((st) => {
        if (done.current || !st) return;
        if (st.status === 'SUCCESS') { done.current = true; onApproved(st.financialReference ?? txId); }
        else if (st.status === 'FAILED' || st.status === 'CANCELLED') { setState('failed'); setMessage(st.message ?? 'Pagamento recusado.'); }
      }).catch(() => { /* ignora e volta a tentar */ });
    }, 2000);
    return () => { clearInterval(tick); clearInterval(poll); };
  }, [state, txId, activeCompanyId, onApproved]);

  const simulate = () => txId && configMobilePaymentApi.simulateCompleteMobilePayment(txId, activeCompanyId, true).then((st) => {
    if (!done.current && st?.status === 'SUCCESS') { done.current = true; onApproved(st.financialReference ?? txId); }
  }).catch((e) => toast.error(errorText(e)));

  return (
    <Modal open onClose={onCancel} size="sm" title={`Pagamento ${provider === 'MPESA' ? 'M-Pesa' : 'e-Mola'} — ${fmtMoney(amount)}`}
      footer={<>
        {state === 'waiting' && availability.data?.simulationEnabled && <Button variant="outline" onClick={simulate}>Simular Aprovação</Button>}
        <Button variant="outline" onClick={onCancel}>Cancelar</Button>
      </>}>
      <div className="space-y-2 py-4 text-center">
        {state === 'starting' || state === 'waiting' ? <Loading label={message} /> : <p className="text-sm text-red-600">{message}</p>}
        {state === 'waiting' && <p className="text-xs text-muted">Telemóvel {phone} · {remaining}s restantes</p>}
      </div>
    </Modal>
  );
}

