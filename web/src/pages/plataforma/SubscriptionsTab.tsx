/** Assinaturas & Pagamentos — PlatformSubscriptionsView + DefineSubscriptionDialog + RecordSubscriptionPaymentDialog + SubscriptionPaymentsHistoryDialog. */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiArrowPath, HiOutlineAdjustmentsHorizontal, HiOutlineBanknotes, HiOutlineCheckCircle, HiOutlineExclamationTriangle, HiOutlinePower, HiOutlineReceiptPercent,
} from 'react-icons/hi2';
import {
  Button, Card, ConfirmDialog, DataTable, ErrorState, FormGrid, Input, KpiCard, KpiGrid, Modal, Select, Textarea, type Column, ActionMenu, toastWarning, useRevealDetail,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { platformApi } from '@/api/modules/platform';
import type { RecordPaymentRequest, SubscriptionDTO, SubscriptionPaymentDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney, fmtNumber, today } from '@/lib/format';
import { PAYMENT_METHODS, PLAN_CODES, PLAN_LABELS, parseAmount } from './shared';

function severity(s: SubscriptionDTO): -1 | 0 | 1 {
  if (!s.hasSubscription) return 1;
  if (s.status === 'EXPIRED' || s.status === 'SUSPENDED') return -1;
  if (s.validUntil) {
    const d = Math.round((new Date(`${s.validUntil}T00:00:00`).getTime() - new Date(`${today()}T00:00:00`).getTime()) / 86400000);
    if (d >= 0 && d <= 7) return 0;
  }
  return 1;
}

const STATUS_FILTERS = ['Activa', 'Suspensa', 'Expirada', 'Avaliação', 'Sem assinatura'];

export function SubscriptionsTab() {
  const q = useApi(['platform', 'subscriptions'], platformApi.listOverview);
  const [statusF, setStatusF] = useState('');
  const [planF, setPlanF] = useState('');
  const [selected, setSelected] = useState<SubscriptionDTO | null>(null);
  const detailGrid = useRevealDetail(selected?.companyId ?? null);
  const [dialog, setDialog] = useState<'define' | 'pay' | 'payments' | 'toggle' | null>(null);

  const subs = useMemo(() => q.data ?? [], [q.data]);
  const stats = useMemo(() => {
    let mrr = 0, active = 0, risk = 0, payments = 0;
    const plans = new Map<string, number>();
    for (const s of subs) {
      if (s.hasSubscription) {
        if (s.status === 'ACTIVE') { active++; mrr += s.monthlyPrice ?? 0; }
        if (severity(s) <= 0) risk++;
        payments += s.paymentCount;
        const k = s.plan ?? 'Sem Plano';
        plans.set(k, (plans.get(k) ?? 0) + 1);
      } else plans.set('Sem Plano', (plans.get('Sem Plano') ?? 0) + 1);
    }
    return { mrr, active, risk, payments, plans };
  }, [subs]);

  const rows = useMemo(() => subs.filter((s) =>
    (!statusF || (s.statusLabel ?? '') === statusF) && (!planF || (s.planLabel ?? '') === planF)), [subs, statusF, planF]);

  const need = (d: 'define' | 'pay' | 'payments' | 'toggle') => {
    if (!selected) { toast.error('Seleccione uma empresa — escolha uma empresa na lista para continuar.'); return; }
    if (d === 'toggle' && !selected.hasSubscription) { toast.error('Assinatura necessária: defina primeiro a assinatura desta empresa.'); return; }
    setDialog(d);
  };

  const sevClass = (s: SubscriptionDTO) => { const v = severity(s); return v === -1 ? 'text-red-600' : v === 0 ? 'text-amber-600' : ''; };
  const columns: Column<SubscriptionDTO>[] = [
    { key: 'companyName', header: 'Empresa', render: (s) => <span className={sevClass(s)}>{s.companyName}</span> },
    { key: 'planLabel', header: 'Plano' },
    { key: 'statusLabel', header: 'Estado', render: (s) => <span className={sevClass(s)}>{s.statusLabel ?? '—'}</span> },
    { key: 'validUntil', header: 'Válida até', render: (s) => fmtDate(s.validUntil) },
    { key: 'monthlyPrice', header: 'Preço/mês', align: 'right', render: (s) => (s.monthlyPrice == null ? '—' : fmtMoney(s.monthlyPrice)) },
    { key: 'paymentCount', header: 'Nº Pagamentos', align: 'right' },
  ];
  const total = subs.length || 1;

  return (
    <>
      <KpiGrid>
        <KpiCard label="Receita Recorrente (MRR)" value={fmtMoney(stats.mrr)} hint="Faturação mensal das assinaturas" icon={<HiOutlineBanknotes />} tone="green" />
        <KpiCard label="Assinaturas Activas" value={`${stats.active} / ${subs.length}`} hint="Empresas regularizadas" icon={<HiOutlineCheckCircle />} tone="blue" />
        <KpiCard label="Em Risco / Expiradas" value={stats.risk} hint="Até 7 dias ou vencidas" icon={<HiOutlineExclamationTriangle />} tone={stats.risk > 0 ? 'red' : 'green'} />
        <KpiCard label="Pagamentos Registados" value={stats.payments} hint="Histórico liquidado" icon={<HiOutlineReceiptPercent />} tone="amber" />
      </KpiGrid>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <div ref={detailGrid} className="grid gap-4 xl:grid-cols-[1fr_280px]">
          <DataTable columns={columns} rows={rows} loading={q.isLoading} rowKey={(s) => s.companyId ?? 0} searchPlaceholder="Empresa…"
            selectedKey={selected?.companyId ?? null} onRowClick={setSelected}
            toolbar={<>
              <Select value={statusF} onChange={(e) => setStatusF(e.target.value)} placeholder="Todos os estados" options={STATUS_FILTERS.map((s) => ({ value: s, label: s }))} />
              <Select value={planF} onChange={(e) => setPlanF(e.target.value)} placeholder="Todos os planos" options={PLAN_CODES.map((p) => ({ value: PLAN_LABELS[p], label: PLAN_LABELS[p] }))} />
              <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
              <ActionMenu label="Acções">
                <Button size="sm" variant="outline" icon={<HiOutlineAdjustmentsHorizontal />} onClick={() => need('define')}>Definir Plano/Validade</Button>
              <Button size="sm" variant="outline" icon={<HiOutlineReceiptPercent />} onClick={() => need('payments')}>Ver Pagamentos</Button>
              <Button size="sm" variant="outline" icon={<HiOutlinePower />} onClick={() => need('toggle')}>Suspender/Reactivar</Button>
              <Button size="sm" variant="success" icon={<HiOutlineBanknotes />} onClick={() => need('pay')}>Registar Pagamento</Button>
              </ActionMenu>
            </>} />
          <Card title="Distribuição por Plano">
            <div className="space-y-2">
              {[...stats.plans.entries()].filter(([, v]) => v > 0).map(([k, v]) => (
                <div key={k}>
                  <div className="flex justify-between text-xs"><span>{PLAN_LABELS[k] ?? k}</span><span>{v} ({fmtNumber((v / total) * 100)}%)</span></div>
                  <div className="h-2 rounded bg-slate-100 dark:bg-slate-800"><div className="h-2 rounded bg-brand-600" style={{ width: `${(v / total) * 100}%` }} /></div>
                </div>
              ))}
              {stats.plans.size === 0 && <p className="text-sm text-muted">Sem dados.</p>}
            </div>
          </Card>
        </div>
      )}
      {selected && dialog === 'define' && <DefineSubscriptionDialog sub={selected} onClose={() => setDialog(null)} />}
      {selected && dialog === 'pay' && <RecordPaymentDialog sub={selected} onClose={() => setDialog(null)} />}
      {selected && dialog === 'payments' && <PaymentsHistoryDialog sub={selected} onClose={() => setDialog(null)} />}
      {selected && dialog === 'toggle' && <ToggleStatusDialog sub={selected} onClose={() => setDialog(null)} />}
    </>
  );
}

function DefineSubscriptionDialog({ sub, onClose }: { sub: SubscriptionDTO; onClose: () => void }) {
  const [plan, setPlan] = useState(sub.plan ?? 'TRIAL');
  const [price, setPrice] = useState(sub.monthlyPrice == null ? '' : String(sub.monthlyPrice));
  const [validUntil, setValidUntil] = useState(sub.validUntil ?? '');
  const notice = useAction(() => platformApi.sendPlanNotice(sub.companyId!), {
    onSuccess: (n) => (n?.sent ? toast.success(n.message ?? 'Aviso do plano enviado.') : toastWarning(`Aviso do plano não enviado: ${n?.message ?? ''}`)),
  });
  const save = useAction(() => {
    const p = price.trim() ? Number(price.trim().replace(',', '.')) : null;
    if (p !== null && Number.isNaN(p)) return Promise.reject(new Error('Valor inválido para preço mensal.'));
    return platformApi.saveSubscription(sub.companyId!, { plan, monthlyPrice: p, validUntil: validUntil || null });
  }, {
    success: `Assinatura de ${sub.companyName} actualizada.`, invalidate: [['platform']],
    onSuccess: () => { onClose(); notice.mutate(); },
  });
  return (
    <Modal open onClose={onClose} size="sm" title={<div>Definir Assinatura<div className="text-xs font-normal text-muted">{sub.companyName}</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Guardar</Button></>}>
      <FormGrid>
        <Select label="Plano" value={plan} onChange={(e) => setPlan(e.target.value)} options={PLAN_CODES.map((p) => ({ value: p, label: PLAN_LABELS[p] }))} />
        <Input label="Preço mensal (MT)" value={price} onChange={(e) => setPrice(e.target.value)} inputMode="decimal" />
        <Input label="Válida até" type="date" value={validUntil} onChange={(e) => setValidUntil(e.target.value)} />
      </FormGrid>
    </Modal>
  );
}

const BANKS = ['Millennium BIM', 'BCI', 'Standard Bank', 'Moza Banco', 'Absa Bank', 'Nedbank', 'FNB', 'Outro Banco'];
const CASH_LOCATIONS = ['Sede / Escritório Principal', 'Balcão Comercial', 'Cobrança Externa / Caixa', 'Outro Local'];

function RecordPaymentDialog({ sub, onClose }: { sub: SubscriptionDTO; onClose: () => void }) {
  const [f, setF] = useState({ amount: '', method: 'TRANSFERENCIA', reference: '', paidAt: today(), periodStart: '', periodEnd: '', note: '' });
  const [d, setD] = useState({ bank: BANKS[0], holder: '', cashLocation: CASH_LOCATIONS[0], receipt: '', phone: '', mobileHolder: '', other: '' });
  const set = (k: keyof typeof f, v: string) => setF({ ...f, [k]: v });
  const setDet = (k: keyof typeof d, v: string) => setD({ ...d, [k]: v });

  const details = () => {
    switch (f.method) {
      case 'TRANSFERENCIA': return `Banco: ${d.bank}${d.holder.trim() ? ` | Titular/Conta: ${d.holder.trim()}` : ''}`;
      case 'DINHEIRO': return `Local: ${d.cashLocation}${d.receipt.trim() ? ` | Recibo: ${d.receipt.trim()}` : ''}`;
      case 'MPESA': case 'EMOLA': {
        const phone = d.phone.trim(), holder = d.mobileHolder.trim();
        return (phone ? `Telemóvel: ${phone}` : '') + (holder ? `${phone ? ' | ' : ''}Titular: ${holder}` : '');
      }
      default: return d.other.trim();
    }
  };

  const save = useAction(() => {
    const amount = f.amount.trim() ? parseAmount(f.amount) : null;
    if (f.amount.trim() && amount === null) return Promise.reject(new Error('Valor inválido para valor.'));
    const det = details();
    const req: RecordPaymentRequest = {
      amount, method: f.method, paidAt: f.paidAt || null, periodStart: f.periodStart || null, periodEnd: f.periodEnd || null,
      reference: f.reference.trim() || null, paymentDetails: det || null, note: f.note.trim(),
    };
    return platformApi.recordPayment(sub.companyId!, req);
  }, { success: `Pagamento da assinatura de ${sub.companyName} registado.`, invalidate: [['platform']], onSuccess: onClose });

  return (
    <Modal open onClose={onClose} size="md"
      title={<div>Registar Pagamento<div className="text-xs font-normal text-muted">{sub.companyName} — o período até estende a validade</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Registar</Button></>}>
      <FormGrid>
        <Input label="Valor (MT)" required value={f.amount} onChange={(e) => set('amount', e.target.value)} inputMode="decimal" />
        <Select label="Método de Pagamento" required value={f.method} onChange={(e) => set('method', e.target.value)} options={PAYMENT_METHODS} />
        <Input label="Referência (Opcional)" value={f.reference} onChange={(e) => set('reference', e.target.value)}
          placeholder="Nº talão, ID de transacção M-Pesa/e-Mola, Nº de recibo…" />
        <Input label="Pago em" required type="date" value={f.paidAt} onChange={(e) => set('paidAt', e.target.value)} />
        <Input label="Período de" type="date" value={f.periodStart} onChange={(e) => set('periodStart', e.target.value)} />
        <Input label="Período até" type="date" value={f.periodEnd} onChange={(e) => set('periodEnd', e.target.value)} />
      </FormGrid>
      <div className="mt-3 rounded-lg border border-hairline p-3">
        <FormGrid>
          {f.method === 'TRANSFERENCIA' && <>
            <Select label="Banco" value={d.bank} onChange={(e) => setDet('bank', e.target.value)} options={BANKS.map((b) => ({ value: b, label: b }))} />
            <Input label="Titular / Conta de Origem" value={d.holder} onChange={(e) => setDet('holder', e.target.value)} />
          </>}
          {f.method === 'DINHEIRO' && <>
            <Select label="Local / Caixa de Recebimento" value={d.cashLocation} onChange={(e) => setDet('cashLocation', e.target.value)} options={CASH_LOCATIONS.map((b) => ({ value: b, label: b }))} />
            <Input label="Nº Recibo Físico / Manual" value={d.receipt} onChange={(e) => setDet('receipt', e.target.value)} />
          </>}
          {(f.method === 'MPESA' || f.method === 'EMOLA') && <>
            <Input label="Nº de Telemóvel" placeholder="Ex: 841234567" value={d.phone} onChange={(e) => setDet('phone', e.target.value)} />
            <Input label="Titular da Conta Móvel" value={d.mobileHolder} onChange={(e) => setDet('mobileHolder', e.target.value)} />
          </>}
          {f.method === 'OUTRO' && <Input label="Descrição do Meio" value={d.other} onChange={(e) => setDet('other', e.target.value)} />}
        </FormGrid>
      </div>
      <div className="mt-3"><Textarea label="Observações" value={f.note} onChange={(e) => set('note', e.target.value)} /></div>
    </Modal>
  );
}

function PaymentsHistoryDialog({ sub, onClose }: { sub: SubscriptionDTO; onClose: () => void }) {
  const q = useApi(['platform', 'payments', sub.companyId], () => platformApi.listPayments(sub.companyId!));
  const columns: Column<SubscriptionPaymentDTO>[] = [
    { key: 'paidAt', header: 'Pago em', render: (p) => fmtDate(p.paidAt) },
    { key: 'amount', header: 'Valor', align: 'right', render: (p) => fmtMoney(p.amount) },
    { key: 'methodLabel', header: 'Método' },
    { key: 'reference', header: 'Referência' },
    { key: 'paymentDetails', header: 'Detalhes' },
    { key: 'period', header: 'Período', value: (p) => `${p.periodStart ? fmtDate(p.periodStart) : '—'} a ${p.periodEnd ? fmtDate(p.periodEnd) : '—'}` },
    { key: 'note', header: 'Nota' },
  ];
  return (
    <Modal open onClose={onClose} size="lg" title={<div>Histórico de Pagamentos<div className="text-xs font-normal text-muted">{sub.companyName}</div></div>}
      footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : <DataTable columns={columns} rows={q.data} loading={q.isLoading} search={false} />}
    </Modal>
  );
}

function ToggleStatusDialog({ sub, onClose }: { sub: SubscriptionDTO; onClose: () => void }) {
  const suspended = sub.status === 'SUSPENDED';
  const m = useAction(() => platformApi.changeSubscriptionStatus(sub.companyId!, suspended ? 'ACTIVE' : 'SUSPENDED'),
    { success: 'Assinatura actualizada.', invalidate: [['platform']], onSuccess: onClose });
  return (
    <ConfirmDialog open onClose={onClose} loading={m.isPending} onConfirm={() => m.mutate()}
      title={suspended ? 'Reactivar assinatura' : 'Suspender assinatura'} tone={suspended ? 'success' : 'danger'} confirmLabel={suspended ? 'Reactivar' : 'Suspender'}
      message={`Deseja ${suspended ? 'reactivar' : 'suspender'} a assinatura de '${sub.companyName}'?${suspended ? '' : ' Os utilizadores desta empresa deixam de poder iniciar sessão.'}`} />
  );
}
