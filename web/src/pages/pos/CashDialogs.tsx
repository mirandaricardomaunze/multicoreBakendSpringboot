/**
 * Ciclo da caixa — equivalente a PosCashSessionActions, PosCashMovementDialog, PosBlindCloseDialog (+ PosCashBreakdownPanel,
 * PosBlindCloseResultPanel), PosShiftHandoverDialog e PosSessionHistoryDialog do desktop.
 */
import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiArrowPath, HiOutlineCheck, HiOutlineLockClosed, HiOutlineLockOpen, HiOutlinePrinter } from 'react-icons/hi2';
import { Badge, Button, DataTable, Input, Modal, Select, Textarea, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText } from '@/api/http';
import { posApi } from '@/api/modules/pos';
import type { PosSessionSummaryDTO, PosZReportDTO, ShiftReconciliationDTO, TillSessionDTO, PosPaymentAccountDTO } from '@/contracts/generated';
import { fmtDateTime, fmtMoney } from '@/lib/format';
import { cn } from '@/lib/cn';
import { parseDecimal } from './cart';
import { useSensitivePrint } from './SensitivePrint';

/* ───────────────────────── Abrir caixa ───────────────────────── */

export function OpenSessionDialog({ open, onClose, operator, companyId, onOpened }: {
  open: boolean; onClose: () => void; operator: string; companyId: number; onOpened: () => void;
}) {
  const [amount, setAmount] = useState('0');
  useEffect(() => { if (open) setAmount('0'); }, [open]);
  const value = parseDecimal(amount);
  const m = useAction(() => posApi.openSession({ operator, openingBalance: value, companyId }), {
    success: `Sessão de caixa aberta com ${fmtMoney(value)} na gaveta.`,
    onSuccess: () => { onOpened(); onClose(); },
  });
  return (
    <Modal open={open} onClose={onClose} title="Abrir Caixa" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button variant="success" size="lg" icon={<HiOutlineLockOpen />} loading={m.isPending}
          disabled={Number.isNaN(value) || value < 0} onClick={() => m.mutate()}>Abrir Caixa</Button></>}>
      <p className="mb-3 text-sm text-muted">Saldo inicial em numerário na gaveta.</p>
      <Input label="Saldo de Abertura (MT)" inputMode="decimal" autoFocus value={amount} className="h-14 text-2xl font-bold"
        onChange={(e) => setAmount(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && !m.isPending && m.mutate()} />
    </Modal>
  );
}

/* ───────────────────────── Sangria / Suprimento ───────────────────────── */

export function CashMovementDialog({ open, onClose, sessionId, onDone }: { open: boolean; onClose: () => void; sessionId: number | null; onDone: () => void }) {
  const [type, setType] = useState<'SUPRIMENTO' | 'SANGRIA'>('SUPRIMENTO');
  const [amount, setAmount] = useState('');
  const [desc, setDesc] = useState('');
  useEffect(() => { if (open) { setType('SUPRIMENTO'); setAmount(''); setDesc(''); } }, [open]);
  const value = parseDecimal(amount);
  const m = useAction(() => posApi.addCashMovement(sessionId!, { type, amount: value, description: desc.trim() }), {
    success: () => `${type === 'SUPRIMENTO' ? 'Suprimento de ' : 'Sangria de '}${fmtMoney(value)} ${type === 'SUPRIMENTO' ? 'registado' : 'registada'} na caixa («${desc.trim()}»).`,
    onSuccess: () => { onDone(); onClose(); },
  });
  const submit = () => {
    if (Number.isNaN(value) || value <= 0) return toast.error('O valor do movimento deve ser maior do que zero.');
    if (!desc.trim()) return toast.error('Indique o motivo ou justificação do movimento de caixa.');
    m.mutate();
  };
  return (
    <Modal open={open} onClose={onClose} title={`Movimento de Caixa — Sessão #${sessionId ?? 'Activa'}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={m.isPending} onClick={submit}>Registar</Button></>}>
      <p className="mb-3 text-sm text-muted">Registo auditável de entrada de trocos ou retirada de numerário da gaveta.</p>
      <div className="mb-4 grid grid-cols-1 sm:grid-cols-2 gap-2">
        {(['SUPRIMENTO', 'SANGRIA'] as const).map((t) => (
          <Button key={t} size="lg" variant={type === t ? (t === 'SUPRIMENTO' ? 'success' : 'primary') : 'outline'} onClick={() => setType(t)}>
            <span className="flex flex-col leading-tight">{t === 'SUPRIMENTO' ? 'Suprimento' : 'Sangria'}
              <span className="text-[11px] font-normal">{t === 'SUPRIMENTO' ? 'entrada de troco' : 'retirada para cofre'}</span></span>
          </Button>
        ))}
      </div>
      <div className="form-flow">
        <Input label="Valor do Movimento (MT)" inputMode="decimal" autoFocus value={amount} onChange={(e) => setAmount(e.target.value)} className="h-12 text-lg font-semibold" />
        <Input label="Motivo / Justificação Obrigatória" value={desc} onChange={(e) => setDesc(e.target.value)} />
      </div>
    </Modal>
  );
}

/* ───────────────────────── Contagem por notas e moedas ───────────────────────── */

const NOTES = [1000, 500, 200, 100, 50, 20];
const COINS = [10, 5, 2, 1, 0.5];

interface Breakdown { mode: 'breakdown' | 'direct'; counts: Record<string, string>; direct: string }
const emptyBreakdown = (): Breakdown => ({ mode: 'breakdown', counts: {}, direct: '' });

function countOf(b: Breakdown, d: number) {
  const n = parseInt(b.counts[String(d)] ?? '', 10);
  return Number.isNaN(n) || n < 0 ? 0 : n;
}
function computeBreakdown(b: Breakdown) {
  if (b.mode === 'direct') {
    const v = parseDecimal(b.direct);
    return { total: Number.isNaN(v) ? 0 : Math.round(v * 100) / 100, valid: b.direct.trim() === '' || !Number.isNaN(v), notes: null, coins: null };
  }
  const notes = NOTES.reduce((s, d) => s + d * countOf(b, d), 0);
  const coins = COINS.reduce((s, d) => s + d * countOf(b, d), 0);
  return { total: Math.round((notes + coins) * 100) / 100, valid: true, notes, coins };
}
/** JSON de CashDenominationDTO (denomination, count) — null no modo de montante global ou sem contagem. */
function denominationsJson(b: Breakdown): string | null {
  if (b.mode === 'direct') return null;
  const list = [...NOTES, ...COINS].filter((d) => countOf(b, d) > 0).map((d) => ({ denomination: d, count: countOf(b, d) }));
  return list.length ? JSON.stringify(list) : null;
}

function CashBreakdownPanel({ value, onChange, disabled }: { value: Breakdown; onChange: (b: Breakdown) => void; disabled?: boolean }) {
  const totals = computeBreakdown(value);
  const setCount = (d: number, v: string) => onChange({ ...value, counts: { ...value.counts, [String(d)]: v.replace(/\D/g, '') } });
  const inc = (d: number, n: number) => setCount(d, String(Math.max(0, countOf(value, d) + n)));
  const row = (d: number, note: boolean) => (
    <div key={d} className="flex items-center gap-2 rounded-lg border border-hairline bg-thead px-2 py-1.5">
      <span className={cn('w-20 text-sm font-bold', note ? '' : 'text-amber-600')}>{d >= 1 ? `${d} MT` : '0,50 MT'}</span>
      <Input inputMode="numeric" disabled={disabled} value={value.counts[String(d)] ?? ''} placeholder="0" aria-label={`Quantidade de ${d} MT`} onChange={(e) => setCount(d, e.target.value)}
        className="h-10 w-16 min-w-0 px-1 text-center text-base font-semibold" />
      <Button size="sm" variant="outline" disabled={disabled} onClick={() => inc(d, 1)}>+1</Button>
      <Button size="sm" variant="outline" disabled={disabled} onClick={() => inc(d, 5)}>+5</Button>
      <span className={cn('ml-auto text-right text-sm', countOf(value, d) > 0 ? 'font-medium' : 'text-muted')}>{fmtMoney(d * countOf(value, d))}</span>
    </div>
  );
  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-2 text-sm">
        <span className="w-full font-semibold sm:w-auto">Método de Contagem:</span>
        <Button size="sm" disabled={disabled} variant={value.mode === 'breakdown' ? 'primary' : 'outline'} onClick={() => onChange({ ...value, mode: 'breakdown' })} title="Recomendado: contar nota a nota e moeda a moeda">Contar Notas e Moedas</Button>
        <Button size="sm" disabled={disabled} variant={value.mode === 'direct' ? 'primary' : 'outline'} onClick={() => onChange({ ...value, mode: 'direct' })} title="Escrever só o total contado">Introdução Directa do Total</Button>
      </div>
      {value.mode === 'breakdown' ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <div className="space-y-1.5"><div className="text-sm font-semibold text-emerald-600">Notas (Cédulas MZN)</div>{NOTES.map((d) => row(d, true))}</div>
          <div className="space-y-1.5"><div className="text-sm font-semibold text-amber-600">Moedas Metálicas</div>{COINS.map((d) => row(d, false))}</div>
        </div>
      ) : (
        <Input label="Montante Total Contado (MT)" inputMode="decimal" disabled={disabled} value={value.direct} className="h-14 text-2xl font-bold"
          onChange={(e) => onChange({ ...value, direct: e.target.value })} />
      )}
      <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2 rounded-xl border border-brand-500 bg-brand-50 px-4 py-3 dark:bg-brand-900/20">
        <div>
          <div className="text-xs font-semibold uppercase text-muted">Total físico contado na gaveta</div>
          <div className="text-2xl font-bold text-brand-700 dark:text-brand-100">{fmtMoney(totals.total)}</div>
        </div>
        <div className="text-right text-sm">
          <div>Notas: {totals.notes == null ? '—' : fmtMoney(totals.notes)}</div>
          <div>Moedas: {totals.coins == null ? '—' : fmtMoney(totals.coins)}</div>
        </div>
      </div>
    </div>
  );
}

function DiffLabel({ diff, exact = 'Caixa Bate Certo' }: { diff: number; exact?: string }) {
  if (diff === 0) return <span className="font-bold text-emerald-600">Diferença: 0,00 MT ({exact})</span>;
  if (diff < 0) return <span className="font-bold text-red-600">Diferença: {fmtMoney(diff)} (Falta / Quebra na Gaveta)</span>;
  return <span className="font-bold text-cyan-600">Diferença: +{fmtMoney(diff)} (Sobra na Gaveta)</span>;
}

/* ───────────────────────── Fecho cego ───────────────────────── */

export function BlindCloseDialog({ open, onClose, session, accounts, onClosed }: {
  open: boolean; onClose: () => void; session: TillSessionDTO | null; accounts: PosPaymentAccountDTO[]; onClosed: () => void;
}) {
  const [b, setB] = useState<Breakdown>(emptyBreakdown);
  const [notes, setNotes] = useState('');
  const [depositAccountId, setDepositAccountId] = useState('');
  const [result, setResult] = useState<{ z: PosZReportDTO | null; counted: number; sessionId: number } | null>(null);
  const [busy, setBusy] = useState(false);
  const { print, dialog } = useSensitivePrint();
  useEffect(() => { if (open) { setB(emptyBreakdown()); setNotes(''); setDepositAccountId(''); setResult(null); } }, [open]);
  if (!session?.id && !result) return null;
  // Depois do fecho, a página recarrega e a sessão aberta desaparece: guarda-se o número da sessão fechada.
  const sessionId = result?.sessionId ?? session?.id ?? 0;

  async function confirm() {
    const t = computeBreakdown(b);
    if (!t.valid) return toast.error('Valor contado inválido. Introduza um montante numérico.');
    if (t.total < 0) return toast.error('O montante contado não pode ser negativo.');
    setBusy(true);
    try {
      await posApi.closeSession(sessionId, {
        closingBalanceReal: t.total, depositAccountId: depositAccountId ? Number(depositAccountId) : null,
        notes: notes.trim(), cashBreakdownJson: denominationsJson(b),
      });
      const z = await posApi.getZReport(sessionId).catch(() => null);
      setResult({ z, counted: t.total, sessionId });
      onClosed();
      toast.success(`Caixa de ${session?.operator ?? ''} fechada com ${fmtMoney(t.total)} contados. Pode agora imprimir o Relatório Z.`);
    } catch (e) {
      toast.error(`Não foi possível fechar caixa: ${errorText(e)}`);
    } finally {
      setBusy(false);
    }
  }

  const done = !!result;
  return (
    <>
      <Modal open={open} onClose={onClose} size="lg"
        title={<span>Fecho Cego de Caixa <span className="text-sm font-normal text-muted">— Operador: {session?.operator ?? '—'} | Sessão #{sessionId} | Abertura: {fmtMoney(session?.openingBalance ?? 0)}</span></span>}
        footer={<>
          <Button variant="outline" onClick={onClose}>{done ? 'Fechar Janela' : 'Cancelar'}</Button>
          <Button variant="secondary" icon={<HiOutlinePrinter />} disabled={!done}
            onClick={() => {
              if (!sessionId) return toast.error('Sessão de caixa desconhecida: reimprima o Relatório Z a partir do Histórico de Fechos.');
              print('POS_Z_REPORT', sessionId, `Relatório Z da sessão ${sessionId}`, () => posApi.renderZReport(sessionId));
            }}>Imprimir Relatório Z (A4)</Button>
          <Button variant="success" icon={<HiOutlineLockClosed />} loading={busy} disabled={done} onClick={confirm}>Confirmar Fecho de Caixa</Button>
        </>}>
        <div className="space-y-4">
          <CashBreakdownPanel value={b} onChange={setB} disabled={done} />
          <Select label="Conta de depósito do numerário" value={depositAccountId} disabled={done} onChange={(e) => setDepositAccountId(e.target.value)}
            placeholder="Automática (conta de tesouraria do tipo Caixa)" options={accounts.map((a) => ({ value: a.id ?? '', label: a.name ?? '' }))} />
          <Textarea label="Observações / Justificação de Diferença (opcional)" value={notes} disabled={done} onChange={(e) => setNotes(e.target.value)} />
          {result && (
            <div className="space-y-1 rounded-xl border border-hairline p-4 text-sm">
              <div className="flex items-center gap-2 font-semibold text-emerald-600"><HiOutlineCheck /> Sessão de Caixa Fechada com Sucesso</div>
              <div>Esperado pelo Sistema: {fmtMoney(result.z?.expectedCash ?? 0)}</div>
              <div>Contado pelo Operador: {fmtMoney(result.counted)}</div>
              <DiffLabel diff={Number(result.z?.difference ?? 0)} />
              {notes.trim() && <div className="text-xs italic text-muted">Observações: {notes.trim()}</div>}
            </div>
          )}
        </div>
      </Modal>
      {dialog}
    </>
  );
}

/* ───────────────────────── Passagem de turno ───────────────────────── */

export function ShiftHandoverDialog({ open, onClose, session, onDone }: { open: boolean; onClose: () => void; session: TillSessionDTO | null; onDone: () => void }) {
  const [b, setB] = useState<Breakdown>(emptyBreakdown);
  const [incoming, setIncoming] = useState('');
  const [notes, setNotes] = useState('');
  const [result, setResult] = useState<ShiftReconciliationDTO | null>(null);
  useEffect(() => { if (open) { setB(emptyBreakdown()); setIncoming(''); setNotes(''); setResult(null); } }, [open]);
  const effective = session?.currentOperator || session?.operator || '';
  const m = useAction(() => {
    const t = computeBreakdown(b);
    return posApi.performShiftHandover(session!.id!, {
      sessionId: session!.id, outgoingOperator: effective, incomingOperator: incoming.trim(), countedCash: t.total,
      cashBreakdownJson: denominationsJson(b), notes: notes.trim() || null,
    });
  }, {
    onSuccess: (r) => { setResult(r); toast.success(`Passagem de turno concluída: ${r.outgoingOperator} -> ${r.incomingOperator}`); onDone(); },
  });
  const submit = () => {
    if (!incoming.trim()) return toast.error('Indique o username do operador seguinte.');
    const t = computeBreakdown(b);
    if (!t.valid || t.total < 0) return toast.error('Introduza o valor total contado na gaveta.');
    m.mutate();
  };
  const diff = Number(result?.difference ?? 0);
  return (
    <Modal open={open} onClose={onClose} size="lg"
      title={<span>Passagem de Turno <span className="text-sm font-normal text-muted">— Operador actual: {effective || '—'} | Sessão #{session?.id}</span></span>}
      footer={<><Button variant="outline" onClick={onClose}>{result ? 'Fechar' : 'Cancelar'}</Button>
        {!result && <Button icon={<HiOutlineCheck />} loading={m.isPending} onClick={submit}>Confirmar Passagem</Button>}</>}>
      <div className="form-flow">
        <Input label="Operador Seguinte (username)" placeholder="Ex.: operador2" autoFocus disabled={!!result} value={incoming} onChange={(e) => setIncoming(e.target.value)} />
        <CashBreakdownPanel value={b} onChange={setB} disabled={!!result} />
        <Textarea label="Observações / Justificação (opcional)" disabled={!!result} value={notes} onChange={(e) => setNotes(e.target.value)} />
        {result && (
          <div className="space-y-1 rounded-xl border border-hairline p-4 text-sm">
            <div className="font-semibold">Resultado da Reconciliação:</div>
            <div>Esperado: {fmtMoney(result.expectedCash ?? 0)}</div>
            <div>Contado: {fmtMoney(result.countedCash ?? 0)}</div>
            <div className={cn('font-bold', diff === 0 ? 'text-emerald-600' : diff > 0 ? 'text-amber-600' : 'text-red-600')}>
              Diferença: {fmtMoney(diff)} ({diff === 0 ? 'exacto' : diff > 0 ? 'sobra' : 'quebra'})
            </div>
          </div>
        )}
      </div>
    </Modal>
  );
}

/* ───────────────────────── Histórico de fechos (Z) ───────────────────────── */

export function SessionHistoryDialog({ open, onClose, companyId }: { open: boolean; onClose: () => void; companyId: number }) {
  const q = useApi(['pos', 'sessions-history'], () => posApi.getSessionsHistory(companyId), { enabled: open });
  const [selected, setSelected] = useState<PosSessionSummaryDTO | null>(null);
  const { print, dialog } = useSensitivePrint();
  const fmtDiff = (d: number | null | undefined) => (d == null ? '—' : d === 0 ? '0,00 MT' : `${d > 0 ? '+' : ''}${fmtMoney(d)}`);
  const columns = useMemo<Column<PosSessionSummaryDTO>[]>(() => [
    { key: 'sessionId', header: 'ID', render: (s) => `#${s.sessionId}` },
    { key: 'operator', header: 'Operador' },
    { key: 'openDate', header: 'Abertura', render: (s) => fmtDateTime(s.openDate) },
    { key: 'closeDate', header: 'Fecho', render: (s) => (s.closeDate ? fmtDateTime(s.closeDate) : '— (Aberta)') },
    { key: 'expectedCash', header: 'Esperado', align: 'right', render: (s) => (s.expectedCash == null ? '—' : fmtMoney(s.expectedCash)) },
    { key: 'countedCash', header: 'Contado', align: 'right', render: (s) => (s.countedCash == null ? '—' : fmtMoney(s.countedCash)) },
    { key: 'difference', header: 'Diferença', align: 'right', render: (s) => <span className={cn(Number(s.difference ?? 0) < 0 && 'text-red-600')}>{fmtDiff(s.difference)}</span> },
    { key: 'totalSalesAmount', header: 'Total Vendas', align: 'right', render: (s) => (s.totalSalesAmount == null ? '—' : fmtMoney(s.totalSalesAmount)) },
    { key: 'status', header: 'Estado', render: (s) => <Badge tone={s.status === 'OPEN' ? 'blue' : 'slate'}>{s.status === 'OPEN' ? 'Aberta' : s.status === 'CLOSED' ? 'Fechada' : s.status ?? '—'}</Badge> },
  ], []);
  const printZ = () => {
    if (!selected?.sessionId) return toast.error('Seleccione uma sessão na tabela para reimprimir o Relatório Z.');
    const id = selected.sessionId;
    print('POS_Z_REPORT', id, `Relatório Z da sessão ${id}`, () => posApi.renderZReport(id), () => q.refetch());
  };
  return (
    <>
      <Modal open={open} onClose={onClose} size="xl" title="Histórico de Fechos de Caixa (Relatório Z)"
        footer={<><Button variant="ghost" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button variant="outline" onClick={onClose}>Fechar</Button>
          <Button icon={<HiOutlinePrinter />} onClick={printZ}>Re-imprimir Relatório Z (A4)</Button></>}>
        <p className="mb-3 text-sm text-muted">Consulta de sessões anteriores, reconciliação de gaveta e reimpressão de dossiês fiscais.</p>
        <DataTable columns={columns} rows={q.data} loading={q.isLoading} rowKey={(s) => s.sessionId ?? 0} dense
          selectedKey={selected?.sessionId ?? null} onRowClick={setSelected} pageSize={15} />
      </Modal>
      {dialog}
    </>
  );
}
