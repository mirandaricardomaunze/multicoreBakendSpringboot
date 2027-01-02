/**
 * Diálogos do carrinho — equivalentes a PosCartActions (quantidade, desconto com PIN de gerente),
 * PosQuotationImportDialog, PosSuspendedSalesDialog e à ajuda de atalhos do desktop.
 */
import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArrowDownTray, HiOutlineKey, HiOutlinePlay, HiOutlineTrash } from 'react-icons/hi2';
import { Button, DataTable, Input, Modal, type Column } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { errorText } from '@/api/http';
import { posApi } from '@/api/modules/pos';
import type { QuotationDTO } from '@/contracts/generated';
import { fmtDate, fmtDateTime, fmtMoney } from '@/lib/format';
import { DISCOUNT_OUT_OF_RANGE, discountInput, isValidDiscount } from '@/lib/discount';
import { fmtQty, parseDecimal, type CartItem } from './cart';
import type { SuspendedSale } from './suspended';

/** Limite de desconto do caixa sem autorização (PosCartActions.CASHIER_DISCOUNT_LIMIT). */
export const CASHIER_DISCOUNT_LIMIT = 10;

/* ───────────────────────── Quantidade ───────────────────────── */

export function QuantityDialog({ item, onClose, onApply }: { item: CartItem | null; onClose: () => void; onApply: (qty: number) => void }) {
  const [value, setValue] = useState('');
  useEffect(() => { if (item) setValue(fmtQty(item.qty)); }, [item]);
  const weight = item?.product.saleType === 'WEIGHT';
  const apply = () => {
    const q = parseDecimal(value);
    if (Number.isNaN(q) || q <= 0) return toast.error('A quantidade deve ser maior do que zero.');
    if (!weight && !Number.isInteger(q)) return toast.error('Este artigo é vendido à unidade: indique uma quantidade inteira.');
    onApply(q);
  };
  return (
    <Modal open={!!item} onClose={onClose} size="sm" title={`Quantidade — ${item?.product.name ?? ''}`}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button onClick={apply}>Aplicar</Button></>}>
      <Input label={weight ? 'Peso (kg)' : 'Quantidade'} inputMode="decimal" autoFocus value={value} className="h-14 text-2xl font-bold"
        onChange={(e) => setValue(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && apply()}
        onFocus={(e) => e.target.select()} hint={weight ? 'Peso introduzido manualmente (sem balança ligada ao navegador).' : undefined} />
    </Modal>
  );
}

/* ───────────────────────── Desconto (F5) ───────────────────────── */

export function DiscountDialog({ item, isManager, onClose, onApply }: {
  item: CartItem | null; isManager: boolean; onClose: () => void; onApply: (percent: number, authorizationToken: string | null) => void;
}) {
  const [value, setValue] = useState('');
  const [pinStep, setPinStep] = useState<number | null>(null);
  const [pin, setPin] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => { if (item) { setValue(String(item.discount).replace('.', ',')); setPinStep(null); setPin(''); } }, [item]);

  const apply = () => {
    const pct = parseDecimal(value);
    if (!isValidDiscount(pct)) return toast.error(DISCOUNT_OUT_OF_RANGE);
    if (pct > CASHIER_DISCOUNT_LIMIT && !isManager) { setPinStep(pct); return; }
    onApply(pct, null);
  };
  const authorize = async () => {
    if (pinStep == null) return;
    if (!pin.trim()) return toast.error('Um desconto acima de 10% exige o PIN de um gerente.');
    setBusy(true);
    try {
      const res = await posApi.authorizeDiscount({ pin: pin.trim(), maxDiscountPercent: pinStep });
      if (!res?.approved || !res.token) {
        toast.error(res?.message || 'Um desconto acima de 10% exige o PIN de um gerente.');
        return;
      }
      toast.success(`Desconto de ${pinStep}% autorizado por ${res.managerName ?? 'gerente'}.`);
      onApply(pinStep, res.token);
    } catch (e) {
      toast.error(errorText(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal open={!!item} onClose={onClose} size="sm" title={pinStep == null ? `Desconto — ${item?.product.name ?? ''}` : 'Autorização do Gerente'}
      footer={pinStep == null
        ? <><Button variant="outline" onClick={onClose}>Cancelar</Button><Button onClick={apply}>Aplicar Desconto</Button></>
        : <><Button variant="outline" onClick={() => setPinStep(null)}>Voltar</Button><Button icon={<HiOutlineKey />} loading={busy} onClick={authorize}>Autorizar</Button></>}>
      {pinStep == null ? (
        <>
          <Input label="Desconto da linha (%)" inputMode="decimal" autoFocus value={value} className="h-14 text-2xl font-bold"
            onChange={(e) => setValue(discountInput(e.target.value))} onKeyDown={(e) => e.key === 'Enter' && apply()} onFocus={(e) => e.target.select()} />
          <div className="mt-3 flex flex-wrap gap-2">
            {[0, 5, 10, 15, 20].map((p) => <Button key={p} variant="outline" onClick={() => setValue(String(p))}>{p}%</Button>)}
          </div>
          {!isManager && <p className="mt-3 text-xs text-muted">Descontos acima de {CASHIER_DISCOUNT_LIMIT}% exigem o PIN de um gerente.</p>}
        </>
      ) : (
        <>
          <p className="mb-3 text-sm text-slate-600 dark:text-slate-300">Um desconto de {pinStep}% excede o limite do caixa. Peça a um gerente que introduza o seu PIN.</p>
          <Input label="PIN do gerente" type="password" inputMode="numeric" autoComplete="off" autoFocus value={pin}
            onChange={(e) => setPin(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && authorize()} />
        </>
      )}
    </Modal>
  );
}

/* ───────────────────────── Importar cotação (F7) ───────────────────────── */

export function ImportQuotationDialog({ open, onClose, companyId, onImport }: {
  open: boolean; onClose: () => void; companyId: number; onImport: (q: QuotationDTO) => void;
}) {
  const q = useApi(['pos', 'open-quotations'], () => posApi.getOpenQuotationsByCompany(companyId), { enabled: open });
  const [selected, setSelected] = useState<QuotationDTO | null>(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => { if (open) setSelected(null); }, [open]);
  const columns = useMemo<Column<QuotationDTO>[]>(() => [
    { key: 'quotationNumber', header: 'Nº' },
    { key: 'quotationDate', header: 'Data', render: (x) => fmtDate(x.quotationDate) },
    { key: 'clientName', header: 'Cliente', render: (x) => x.clientName || x.walkInName || '—' },
    { key: 'clientTaxId', header: 'NUIT', render: (x) => x.clientTaxId || '—' },
    { key: 'totalAmount', header: 'Total', align: 'right', render: (x) => fmtMoney(x.totalAmount) },
    { key: 'validUntil', header: 'Validade', render: (x) => fmtDate(x.validUntil) },
    { key: 'lines', header: 'Linhas', align: 'right', value: (x) => x.lines?.length ?? 0, render: (x) => x.lines?.length ?? 0 },
  ], []);
  const doImport = async (row: QuotationDTO | null) => {
    if (!row?.id) return toast.error('Seleccione uma cotação.');
    setBusy(true);
    try {
      onImport(await posApi.getQuotationById(row.id));
    } catch (e) {
      toast.error(`Não foi possível carregar a cotação: ${errorText(e)}`);
    } finally {
      setBusy(false);
    }
  };
  return (
    <Modal open={open} onClose={onClose} size="xl" title="Importar Cotação para o POS"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button icon={<HiOutlineArrowDownTray />} loading={busy} disabled={!selected} onClick={() => doImport(selected)}>Importar</Button></>}>
      <p className="mb-3 text-sm text-muted">Cotações abertas e válidas. Os preços e descontos acordados são mantidos.</p>
      <DataTable columns={columns} rows={q.data} loading={q.isLoading} rowKey={(x) => x.id ?? 0} dense pageSize={12}
        selectedKey={selected?.id ?? null} onRowClick={setSelected} empty="Não há cotações abertas para importar." />
    </Modal>
  );
}

/* ───────────────────────── Vendas em espera ───────────────────────── */

export function SuspendedSalesDialog({ open, onClose, sales, onResume, onDiscard }: {
  open: boolean; onClose: () => void; sales: SuspendedSale[]; onResume: (s: SuspendedSale) => void; onDiscard: (s: SuspendedSale) => void;
}) {
  const [confirm, setConfirm] = useState<SuspendedSale | null>(null);
  return (
    <Modal open={open} onClose={onClose} size="lg" title={`Vendas em Espera (${sales.length})`}
      footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      {sales.length === 0 ? <p className="py-8 text-center text-sm text-muted">Não há vendas em espera neste posto.</p> : (
        <ul className="divide-y divide-hairline">
          {sales.map((s) => (
            <li key={s.id} className="flex flex-wrap items-center gap-3 py-3">
              <div className="min-w-0 flex-[1_1_100%] sm:flex-1">
                <div className="font-semibold">{s.clientName || 'Consumidor Final'} · {fmtMoney(s.total)}</div>
                <div className="text-xs text-muted">
                  {fmtDateTime(s.suspendedAt)} · {s.operator} · {s.lines.length} {s.lines.length === 1 ? 'linha' : 'linhas'}
                  {s.quotationNumber ? ` · Cotação ${s.quotationNumber}` : ''}
                </div>
              </div>
              <Button size="lg" variant="success" icon={<HiOutlinePlay />} onClick={() => onResume(s)}>Retomar</Button>
              {confirm?.id === s.id ? (
                <Button size="lg" variant="danger" onClick={() => { onDiscard(s); setConfirm(null); }}>Confirmar</Button>
              ) : (
                <Button size="lg" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setConfirm(s)}>Descartar</Button>
              )}
            </li>
          ))}
        </ul>
      )}
    </Modal>
  );
}

/* ───────────────────────── Atalhos ───────────────────────── */

export const SHORTCUTS: [string, string][] = [
  ['F1', 'Ajuda de atalhos'], ['F2', 'Pesquisar produto'], ['F3', 'Leitor de código de barras'], ['F4', 'Pesquisar cliente'],
  ['F5', 'Desconto na linha seleccionada'], ['F6', 'Alterar quantidade'], ['F7', 'Importar cotação'], ['F8', 'Devolução / troca'],
  ['F9', 'Movimento de caixa (sangria / suprimento)'], ['F10', 'Finalizar venda'], ['F11', 'Venda / Histórico'], ['F12', 'Fecho de caixa'],
  ['Ctrl+N', 'Nova venda (limpar carrinho)'], ['Ctrl+S', 'Pôr venda em espera'], ['Ctrl+R', 'Retomar venda em espera'],
  ['Del', 'Remover linha seleccionada'], ['+ / -', 'Aumentar / diminuir quantidade'], ['ESC', 'Fechar diálogo / limpar pesquisa'],
];

/** Shortcuts of actions the server refuses to a seller (returns, cash movements): neither run nor listed for one. */
export const CHANGE_ONLY_SHORTCUTS = new Set(['F8', 'F9']);

/** The shortcut list a profile may use. */
export const shortcutsFor = (canChange: boolean) => SHORTCUTS.filter(([k]) => canChange || !CHANGE_ONLY_SHORTCUTS.has(k));

export function ShortcutHelpDialog({ open, onClose, canChange = true }: { open: boolean; onClose: () => void; canChange?: boolean }) {
  return (
    <Modal open={open} onClose={onClose} size="md" title="Atalhos de Teclado do POS" footer={<Button onClick={onClose}>Fechar</Button>}>
      <div className="grid grid-cols-1 gap-x-6 gap-y-1.5 sm:grid-cols-2">
        {shortcutsFor(canChange).map(([k, d]) => (
          <div key={k} className="flex items-center gap-3 text-sm">
            <kbd className="min-w-[56px] rounded border border-slate-300 bg-thead px-2 py-0.5 text-center font-mono text-xs font-semibold dark:border-slate-600">{k}</kbd>
            <span>{d}</span>
          </div>
        ))}
      </div>
    </Modal>
  );
}
