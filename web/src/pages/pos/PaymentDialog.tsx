/**
 * Pagamento do POS (Quick Tender) — equivalente a PosPaymentDialog + MobilePaymentModal
 * (MobilePaymentInitiationPanel, MobilePaymentWaitingPanel, MobilePaymentWorkflowCoordinator) do desktop.
 */
import { useEffect, useRef, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiOutlineBanknotes, HiOutlineBuildingLibrary, HiOutlineCheck, HiOutlineCheckCircle, HiOutlineCreditCard,
  HiOutlineDevicePhoneMobile, HiOutlineTicket,
} from 'react-icons/hi2';
import { Button, Input, Modal, Select, Spinner } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { errorText } from '@/api/http';
import { posApi } from '@/api/modules/pos';
import type { MobilePaymentProvider, PosPaymentRequest, StoreVoucherDTO } from '@/contracts/generated';
import { fmtMoney } from '@/lib/format';
import { cn } from '@/lib/cn';
import { parseDecimal } from './cart';

const METHODS = [
  { code: 'CASH', label: 'Numerário', icon: <HiOutlineBanknotes /> },
  { code: 'CARD', label: 'Cartão POS', icon: <HiOutlineCreditCard /> },
  { code: 'STORE_CREDIT', label: 'Vale Compras', icon: <HiOutlineTicket /> },
  { code: 'MPESA', label: 'M-Pesa', icon: <HiOutlineDevicePhoneMobile /> },
  { code: 'EMOLA', label: 'e-Mola', icon: <HiOutlineDevicePhoneMobile /> },
  { code: 'BANK_TRANSFER', label: 'Transferência', icon: <HiOutlineBuildingLibrary /> },
] as const;
type Method = (typeof METHODS)[number]['code'];

function validateVoucher(v: StoreVoucherDTO | null | undefined, total: number, code: string): StoreVoucherDTO {
  if (!v) throw new Error(`Vale de compras não encontrado: ${code}`);
  const expired = v.expiresAt ? new Date(v.expiresAt).getTime() < Date.now() : false;
  if (v.status !== 'ACTIVE' || expired) throw new Error(`O vale ${code} está expirado ou já foi utilizado.`);
  if (Number(v.remainingAmount ?? 0) < total) {
    throw new Error(`Saldo do vale (${fmtMoney(v.remainingAmount)}) é insuficiente para cobrir o total (${fmtMoney(total)}).`);
  }
  return v;
}

export function PaymentDialog({ open, total, accountId, companyId, onClose, onConfirm }: {
  open: boolean; total: number; accountId: number | null; companyId: number; onClose: () => void; onConfirm: (p: PosPaymentRequest) => void;
}) {
  const [method, setMethod] = useState<Method>('CASH');
  const [tendered, setTendered] = useState('');
  const [reference, setReference] = useState('');
  const [display, setDisplay] = useState<{ title: string; value: string; tone: 'ok' | 'warn' | 'bad' | 'muted' } | null>(null);
  const [busy, setBusy] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const tenderedRef = useRef<HTMLInputElement>(null);
  const availability = useApi(['pos', 'mobile-availability'], () => posApi.getMobilePaymentAvailability().catch(() => ({ simulationEnabled: false })), { enabled: open });
  const simulation = !!availability.data?.simulationEnabled;

  useEffect(() => {
    if (open) { setMethod('CASH'); setTendered(total.toFixed(2)); setReference(''); setDisplay(null); setTimeout(() => tenderedRef.current?.select(), 50); }
  }, [open, total]);

  const isCash = method === 'CASH';
  const isVoucher = method === 'STORE_CREDIT';
  const isMobile = method === 'MPESA' || method === 'EMOLA';

  // Visor de troco (reactivo)
  let visor = display;
  if (!visor) {
    if (isCash) {
      const t = parseDecimal(tendered);
      if (Number.isNaN(t) && tendered.trim() !== '') visor = { title: 'VALOR INVÁLIDO', value: '—', tone: 'warn' };
      else {
        const diff = Math.round(((Number.isNaN(t) ? 0 : t) - total) * 100) / 100;
        visor = diff < 0 ? { title: 'VALOR EM FALTA', value: `-${fmtMoney(Math.abs(diff))}`, tone: 'warn' } : { title: 'TROCO A DEVOLVER', value: fmtMoney(diff), tone: 'ok' };
      }
    } else if (isVoucher) visor = { title: 'VALE DE COMPRAS', value: 'Insira e valide o código', tone: 'muted' };
    else visor = { title: 'MÉTODO ELECTRÓNICO', value: 'Troco: —', tone: 'muted' };
  }

  const pick = (m: Method) => { setMethod(m); setDisplay(null); };

  async function checkVoucher() {
    const code = reference.trim();
    if (!code) return setDisplay({ title: 'CÓDIGO DO VALE OBRIGATÓRIO', value: '—', tone: 'warn' });
    setDisplay({ title: 'A VALIDAR VALE...', value: 'Aguarde', tone: 'muted' });
    try {
      const v = validateVoucher(await posApi.getVoucher(code, companyId).catch(() => null), total, code);
      setDisplay({ title: `VALE VÁLIDO · ${v.clientName ?? ''}`, value: `Saldo: ${fmtMoney(v.remainingAmount)}`, tone: 'ok' });
    } catch (e) {
      setDisplay({ title: 'VALE NÃO VALIDADO', value: errorText(e), tone: 'bad' });
    }
  }

  async function confirm() {
    if (isCash) {
      const t = parseDecimal(tendered);
      if (Number.isNaN(t)) return toast.error('Valor entregue inválido.');
      if (t < total) return toast.error('O valor entregue é inferior ao total a pagar.');
      return onConfirm({ method: 'CASH', amount: total, tenderedAmount: t, reference: null, treasuryAccountId: null });
    }
    const ref = reference.trim();
    if (isVoucher) {
      if (!ref) return toast.error('Indique o código do vale de compras.');
      setBusy(true);
      try {
        validateVoucher(await posApi.getVoucher(ref, companyId).catch(() => null), total, ref);
        onConfirm({ method: 'STORE_CREDIT', amount: total, tenderedAmount: total, reference: ref.toUpperCase(), treasuryAccountId: null });
      } catch (e) {
        toast.error(errorText(e));
      } finally {
        setBusy(false);
      }
      return;
    }
    // Sem operador ligado, a referência é a única prova do pagamento móvel.
    if (isMobile && !ref) return toast.error('Confira o comprovativo do cliente e indique a referência do pagamento.');
    onConfirm({ method, amount: total, tenderedAmount: total, reference: ref || null, treasuryAccountId: accountId });
  }

  const tone = { ok: 'text-emerald-600', warn: 'text-amber-600', bad: 'text-red-600', muted: 'text-muted' }[visor.tone];

  return (
    <>
      <Modal open={open} onClose={onClose} title="Pagamento POS" size="lg"
        footer={<><Button variant="outline" size="lg" onClick={onClose}>Cancelar</Button>
          <Button variant="success" size="lg" icon={<HiOutlineCheck />} loading={busy} onClick={confirm}>Confirmar Pagamento</Button></>}>
        <p className="mb-4 text-sm text-muted">Receba o pagamento do cliente e confira o troco.</p>
        <div className="mb-4 grid grid-cols-3 gap-2 sm:grid-cols-6">
          {METHODS.map((m) => (
            <button key={m.code} type="button" onClick={() => pick(m.code)}
              className={cn('flex h-16 flex-col items-center justify-center gap-1 rounded-lg border text-xs font-semibold transition-colors',
                method === m.code ? 'border-brand-600 bg-brand-600 text-white' : 'border-hairline bg-surface hover:bg-slate-50')}>
              <span className="text-xl">{m.icon}</span>{m.label}
            </button>
          ))}
        </div>
        <div className="mb-3 flex flex-wrap items-center justify-between gap-x-3 gap-y-2 rounded-lg bg-thead px-4 py-3">
          <span className="text-sm font-medium text-muted">Total da venda</span>
          <span className="text-2xl font-bold">{fmtMoney(total)}</span>
        </div>
        {isCash ? (
          <>
            <Input ref={tenderedRef} label="Valor entregue pelo cliente" inputMode="decimal" value={tendered} className="h-14 text-2xl font-bold"
              onChange={(e) => { setTendered(e.target.value); setDisplay(null); }} onKeyDown={(e) => e.key === 'Enter' && confirm()} />
            <div className="mt-3">
              <div className="mb-1 text-xs font-semibold text-muted">Cédulas rápidas (Meticais):</div>
              <div className="flex flex-wrap gap-2">
                <Button variant="primary" onClick={() => { setTendered(total.toFixed(2)); setDisplay(null); }}>Exacto</Button>
                {[50, 100, 200, 500, 1000, 2000].map((d) => (
                  <Button key={d} variant="success" onClick={() => { setTendered(String(d)); setDisplay(null); }}>{d} MT</Button>
                ))}
              </div>
            </div>
          </>
        ) : (
          <div className="flex flex-wrap items-end gap-2">
            <Input containerClassName="flex-1 min-w-[220px]" label="Referência / Código" value={reference} autoFocus
              placeholder={isVoucher ? 'Código do Vale (ex.: VALE-XXXX-XXXX)' : isMobile ? 'Referência do comprovativo' : 'Nº Comprovativo / ID Transacção'}
              onChange={(e) => { setReference(e.target.value); if (!isMobile) setDisplay(null); }} />
            {isVoucher && <Button variant="secondary" icon={<HiOutlineCheckCircle />} onClick={checkVoucher}>Verificar Vale</Button>}
            {isMobile && simulation && (
              <Button variant="secondary" icon={<HiOutlineDevicePhoneMobile />} onClick={() => setMobileOpen(true)}>
                {method === 'EMOLA' ? 'Simular e-Mola' : 'Simular M-Pesa'}
              </Button>
            )}
          </div>
        )}
        <div className="mt-4 flex flex-wrap items-center justify-between gap-x-3 gap-y-2 rounded-xl bg-thead px-5 py-4">
          <span className={cn('text-xs font-bold uppercase', visor.tone === 'ok' ? 'text-muted' : tone)}>{visor.title}</span>
          <span className={cn('text-2xl sm:text-3xl font-bold break-all', tone)}>{visor.value}</span>
        </div>
      </Modal>
      <MobilePaymentDialog open={mobileOpen} onClose={() => setMobileOpen(false)} amount={total} companyId={companyId}
        initialProvider={method === 'EMOLA' ? 'EMOLA' : 'MPESA'}
        onApproved={(ref) => { setReference(ref); setDisplay({ title: 'PAGAMENTO MÓVEL CONFIRMADO', value: `Ref: ${ref}`, tone: 'ok' }); }} />
    </>
  );
}

/* ───────────────────────── Pagamento móvel (Push USSD) ───────────────────────── */

const PROVIDERS: Record<MobilePaymentProvider, { name: string; operator: string; prefixes: string[] }> = {
  MPESA: { name: 'M-Pesa', operator: 'Vodacom', prefixes: ['84', '85'] },
  EMOLA: { name: 'e-Mola', operator: 'Movitel', prefixes: ['86', '87'] },
};
const TIMEOUT_SECONDS = 60;

function MobilePaymentDialog({ open, onClose, amount, companyId, initialProvider, onApproved }: {
  open: boolean; onClose: () => void; amount: number; companyId: number; initialProvider: MobilePaymentProvider; onApproved: (ref: string) => void;
}) {
  const [provider, setProvider] = useState<MobilePaymentProvider>(initialProvider);
  const [phone, setPhone] = useState('');
  const [state, setState] = useState<{ phase: 'idle' | 'waiting' | 'success' | 'failed' | 'timeout'; message: string }>({ phase: 'idle', message: '' });
  const [remaining, setRemaining] = useState(TIMEOUT_SECONDS);
  const txRef = useRef<string | null>(null);
  const timers = useRef<number[]>([]);
  const operator = '';

  const stop = () => { timers.current.forEach((t) => window.clearInterval(t)); timers.current = []; };
  useEffect(() => {
    if (open) { setProvider(initialProvider); setPhone(''); setState({ phase: 'idle', message: '' }); setRemaining(TIMEOUT_SECONDS); txRef.current = null; }
    return stop;
  }, [open, initialProvider]);

  let digits = phone.replace(/\D/g, '');
  if (digits.startsWith('258') && digits.length === 12) digits = digits.slice(3);
  const prov = PROVIDERS[provider];
  const prefixOk = digits.length === 9 && prov.prefixes.includes(digits.slice(0, 2));
  const validation = !digits ? '' : digits.length === 9
    ? (prefixOk ? `Número ${prov.operator} válido (${digits})` : `Prefixo ${digits.slice(0, 2)} incompatível com ${prov.name} (${prov.prefixes.join('/')})`)
    : `Faltam ${9 - digits.length} dígitos (${digits.length}/9)`;

  const succeed = (ref: string) => {
    stop();
    setState({ phase: 'success', message: `Pagamento aprovado com a referência ${ref}.` });
    onApproved(ref);
    window.setTimeout(onClose, 800);
  };

  async function start() {
    setState({ phase: 'waiting', message: 'A enviar pedido USSD ao telemóvel...' });
    setRemaining(TIMEOUT_SECONDS);
    try {
      const res = await posApi.initiateMobilePayment({
        provider, phoneNumber: phone.trim(), amount, reference: `POS-${Date.now()}`, companyId, operator: operator || null,
      });
      txRef.current = res.transactionId ?? null;
      setState({ phase: 'waiting', message: res.message || 'A aguardar que o cliente digite o PIN no telemóvel...' });
      let left = TIMEOUT_SECONDS;
      timers.current.push(window.setInterval(() => {
        left -= 1;
        setRemaining(left);
        if (left <= 0) { stop(); setState({ phase: 'timeout', message: 'Tempo limite excedido (60s). Tente novamente.' }); }
      }, 1000));
      timers.current.push(window.setInterval(async () => {
        if (!txRef.current) return;
        try {
          const st = await posApi.getMobilePaymentStatus(txRef.current, companyId);
          if (st?.status === 'SUCCESS') succeed(st.financialReference ?? '');
          else if (st?.status === 'FAILED' || st?.status === 'CANCELLED') {
            stop();
            setState({ phase: 'failed', message: `Pagamento recusado: ${st.message ?? 'Erro no PIN'}` });
          }
        } catch { /* nova tentativa no próximo ciclo */ }
      }, 2000));
    } catch (e) {
      setState({ phase: 'idle', message: '' });
      toast.error(`Falha ao iniciar pagamento móvel: ${errorText(e)}`);
    }
  }

  async function simulate() {
    if (!txRef.current) return;
    try {
      const st = await posApi.simulateCompleteMobilePayment(txRef.current, companyId, true);
      if (st?.status === 'SUCCESS') succeed(st.financialReference ?? '');
    } catch (e) {
      toast.error(errorText(e));
    }
  }

  const cancel = () => { stop(); setState({ phase: 'idle', message: '' }); };
  const waiting = state.phase === 'waiting';

  return (
    <Modal open={open} onClose={() => { stop(); onClose(); }} title="Pagamento por Telemóvel" size="sm">
      <p className="mb-3 text-sm text-muted">O cliente receberá uma solicitação no visor para digitar o PIN.</p>
      <div className="mb-3 rounded-lg bg-thead px-4 py-3 text-center">
        <div className="text-xs font-semibold uppercase text-muted">Valor a cobrar</div>
        <div className="text-2xl font-bold">{fmtMoney(amount)}</div>
      </div>
      <div className="form-flow">
        <Select label="Operadora" value={provider} disabled={waiting} onChange={(e) => setProvider(e.target.value as MobilePaymentProvider)}
          options={(Object.keys(PROVIDERS) as MobilePaymentProvider[]).map((p) => ({ value: p, label: `${PROVIDERS[p].name} (${PROVIDERS[p].operator} - ${PROVIDERS[p].prefixes.join('/')})` }))} />
        <Input label="Número de telemóvel" inputMode="tel" placeholder="Ex.: 84 123 4567 ou 86 123 4567" disabled={waiting} value={phone}
          onChange={(e) => setPhone(e.target.value)} hint={validation} />
        <Button className="w-full" size="lg" disabled={!prefixOk || waiting} onClick={start}>Enviar Pedido ao Telemóvel</Button>
      </div>
      {state.phase !== 'idle' && (
        <div className="mt-4 rounded-xl border border-hairline p-4">
          <div className="flex items-center justify-between gap-2">
            <span className={cn('text-sm font-medium', state.phase === 'success' ? 'text-emerald-600' : state.phase === 'waiting' ? '' : 'text-red-600')}>
              {waiting && <Spinner className="mr-2 inline h-4 w-4" />}{state.message}
            </span>
            {waiting && <span className="text-lg font-bold">{remaining}s</span>}
          </div>
          {waiting && (
            <>
              <div className="mt-2 h-2 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                <div className="h-full bg-brand-600 transition-all" style={{ width: `${(remaining / TIMEOUT_SECONDS) * 100}%` }} />
              </div>
              <div className="mt-3 flex justify-end gap-2">
                <Button size="sm" variant="secondary" onClick={simulate}>Simular Aprovação</Button>
                <Button size="sm" variant="outline" onClick={cancel}>Cancelar</Button>
              </div>
            </>
          )}
        </div>
      )}
    </Modal>
  );
}
