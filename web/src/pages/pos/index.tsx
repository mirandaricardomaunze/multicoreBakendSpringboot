/**
 * POS — Caixa. Porta do POSPanel do desktop: sessão de caixa, catálogo com pesquisa e leitor de código de barras,
 * carrinho (quantidades, descontos com PIN de gerente, promoções, preços por sector), cliente, pagamento,
 * vendas em espera, importação de cotações, devoluções, histórico e atalhos de teclado F1–F12.
 */
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiArrowPath, HiOutlineArrowDownTray, HiOutlineArrowsRightLeft, HiOutlineBanknotes, HiOutlineCalculator, HiOutlineChevronLeft,
  HiOutlineChevronRight, HiOutlineClock, HiOutlineCube, HiOutlineDocumentText, HiOutlineLockClosed, HiOutlineLockOpen,
  HiOutlineMinus, HiOutlinePauseCircle, HiOutlinePlus, HiOutlineQrCode, HiOutlineQuestionMarkCircle, HiOutlineReceiptPercent,
  HiOutlineShoppingCart, HiOutlineTrash, HiOutlineUser, HiOutlineXMark, HiOutlineCheckCircle, HiArrowUturnLeft, HiArrowTrendingDown, HiArrowTrendingUp,
} from 'react-icons/hi2';
import { Badge, Button, Checkbox, ConfirmDialog, Input, Kbd, KpiMini, KpiMiniRow, Modal, PageHeader, Segmented, Select, Spinner } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { errorText } from '@/api/http';
import { fitText } from '@/lib/fitText';
import { posApi } from '@/api/modules/pos';
import { isManagerRole, useActiveRole, useSession } from '@/auth/session';
import type { ClientDTO, POSCatalogItemDTO, PosPaymentRequest, ProductDTO, QuotationDTO } from '@/contracts/generated';
import { fmtMoney, today } from '@/lib/format';
import { cn } from '@/lib/cn';
import {
  cartTotals, clientLabel, effectiveUnitPrice, fmtQty, ivaCellLabel, lineAmounts, newCartItem, priceWithVat, productCode, toCheckoutLine, uuid,
  WALK_IN_CLIENT, type CartItem,
} from './cart';
import { suspendedStore, type SuspendedSale } from './suspended';
import { PaymentDialog } from './PaymentDialog';
import { BlindCloseDialog, CashMovementDialog, OpenSessionDialog, SessionHistoryDialog, ShiftHandoverDialog } from './CashDialogs';
import { CHANGE_ONLY_SHORTCUTS, DiscountDialog, ImportQuotationDialog, QuantityDialog, ShortcutHelpDialog, SuspendedSalesDialog, shortcutsFor } from './CartDialogs';
import { SalesHistory } from './SalesHistory';
import { useSensitivePrint } from './SensitivePrint';

const CATALOG_PAGE_SIZE = 36;

type DialogId = 'open' | 'movement' | 'close' | 'handover' | 'history' | 'quotation' | 'suspended' | 'help' | 'payment' | 'walkin' | null;

export default function PosPage() {
  const { username, activeCompanyId } = useSession();
  const operator = username ?? '';
  const companyId = activeCompanyId ?? 0;
  const role = useActiveRole();
  const isManager = isManagerRole(role);
  // A seller sells but never returns a sale nor moves cash in or out of the drawer (SellerWritePolicy, 2026-12-26).
  const canChange = useCanChangeRecords();
  const { print, dialog: printDialog } = useSensitivePrint();

  const [view, setView] = useState<'sale' | 'history'>('sale');
  const [dialog, setDialog] = useState<DialogId>(null);
  const [cashMenu, setCashMenu] = useState(false);

  /* ───── Dados base ───── */
  const sessionQ = useApi(['pos', 'session', operator], () => posApi.getActiveSession(operator, companyId));
  const session = sessionQ.data ?? null;
  const todayQ = useApi(['pos', 'today-summary'], () => posApi.getPOSSalesSummary(companyId, today(), today()));
  const warehousesQ = useApi(['pos', 'warehouses'], () => posApi.getSalesWarehousesByCompany(companyId));
  const accountsQ = useApi(['pos', 'accounts'], () => posApi.getAllAccounts());
  const clientsQ = useApi(['pos', 'clients'], () => posApi.getAllClients());
  const warehouses = useMemo(() => warehousesQ.data ?? [], [warehousesQ.data]);
  const accounts = useMemo(() => accountsQ.data ?? [], [accountsQ.data]);
  const clients = useMemo(() => clientsQ.data ?? [], [clientsQ.data]);

  const [warehouseId, setWarehouseId] = useState('');
  const [accountId, setAccountId] = useState('');
  useEffect(() => { if (!warehouseId && warehouses[0]?.id != null) setWarehouseId(String(warehouses[0].id)); }, [warehouses, warehouseId]);
  useEffect(() => { if (!accountId && accounts[0]?.id != null) setAccountId(String(accounts[0].id)); }, [accounts, accountId]);
  const whId = warehouseId ? Number(warehouseId) : null;

  /* ───── Cliente ───── */
  const [clientSearch, setClientSearch] = useState('');
  const [clientId, setClientId] = useState<number | null>(null);
  const [clientDefaulted, setClientDefaulted] = useState(false);
  useEffect(() => {
    if (clientDefaulted || !clients.length) return;
    const walkIn = clients.find((c) => c.name?.trim().toLowerCase() === WALK_IN_CLIENT.toLowerCase());
    if (walkIn?.id != null) setClientId(walkIn.id);
    setClientDefaulted(true);
  }, [clients, clientDefaulted]);
  const filteredClients = useMemo(() => {
    const t = clientSearch.trim().toLowerCase();
    if (!t) return clients;
    return clients.filter((c) => c.name?.toLowerCase().includes(t) || c.taxId?.toLowerCase().includes(t));
  }, [clients, clientSearch]);
  const client: ClientDTO | null = clients.find((c) => c.id === clientId) ?? null;

  /* ───── Catálogo ───── */
  const [search, setSearch] = useState('');
  const [debounced, setDebounced] = useState('');
  const [availableOnly, setAvailableOnly] = useState(false);
  const [catalogPage, setCatalogPage] = useState(0);
  useEffect(() => { const t = setTimeout(() => { setDebounced(search.trim()); setCatalogPage(0); }, 300); return () => clearTimeout(t); }, [search]);
  const catalogQ = useApi(['pos', 'catalog', debounced, availableOnly, whId, catalogPage],
    () => posApi.getPOSCatalogPage(debounced, availableOnly, whId, catalogPage, CATALOG_PAGE_SIZE), { placeholderData: (prev) => prev });

  /* ───── Carrinho ───── */
  const [cart, setCart] = useState<CartItem[]>([]);
  /** Articles whose first click is still looking up the promotion, by product id. */
  const pendingAdds = useRef(new Map<number, Promise<CartItem | null>>());
  /** Lines added since the last render: until the cart re-renders, the `cart` above does not show them yet. */
  const addedBeforeRender = useRef(new Map<number, Promise<CartItem | null>>());
  useEffect(() => { addedBeforeRender.current.clear(); }, [cart]);
  const [selectedKey, setSelectedKey] = useState<string | null>(null);
  const [credit, setCredit] = useState(false);
  const [discountAuthorization, setDiscountAuthorization] = useState<string | null>(null);
  const [quotation, setQuotation] = useState<{ id: number; number: string } | null>(null);
  const [qtyItem, setQtyItem] = useState<CartItem | null>(null);
  const [discItem, setDiscItem] = useState<CartItem | null>(null);
  const [suspended, setSuspended] = useState<SuspendedSale[]>(() => suspendedStore.forCompany(companyId));
  const [replaceQuotation, setReplaceQuotation] = useState<QuotationDTO | null>(null);
  const [printAsk, setPrintAsk] = useState<{ id: number; number: string } | null>(null);
  const [walkInName, setWalkInName] = useState('');
  const [busy, setBusy] = useState(false);
  const totals = cartTotals(cart);
  const selected = cart.find((i) => i.key === selectedKey) ?? cart[cart.length - 1] ?? null;

  const searchRef = useRef<HTMLInputElement>(null);
  const barcodeRef = useRef<HTMLInputElement>(null);
  const clientRef = useRef<HTMLInputElement>(null);
  const [barcode, setBarcode] = useState('');

  useEffect(() => { searchRef.current?.focus(); }, []);

  const clearCart = useCallback(() => {
    setCart([]); setSelectedKey(null); setCredit(false); setDiscountAuthorization(null); setQuotation(null);
  }, []);

  /* ───── Preços por sector (PosSectorPricing) ───── */
  const pricedFor = useRef(new Map<string, string>());
  const clientHasList = useRef(new Map<number, boolean>());
  useEffect(() => {
    const pending = cart.filter((i) => i.product.id != null && i.customUnitPrice == null
      && pricedFor.current.get(i.key) !== `${clientId}|${i.qty}`);
    if (!pending.length) return;
    let cancelled = false;
    (async () => {
      let hasList = false;
      if (clientId != null) {
        if (!clientHasList.current.has(clientId)) {
          const a = await posApi.clientAssignment(companyId, clientId).catch(() => undefined);
          clientHasList.current.set(clientId, !!a?.priceListId);
        }
        hasList = !!clientHasList.current.get(clientId);
      }
      const priced = new Map<string, number | null>();
      for (const i of pending) {
        const wholesale = Number(i.product.wholesalePrice ?? 0) > 0;
        let price: number | null = null;
        if (hasList || wholesale) {
          const r = await posApi.resolvePrice(companyId, clientId, i.product.id!, i.qty).catch(() => null);
          price = r?.unitPrice ?? null;
        }
        pricedFor.current.set(i.key, `${clientId}|${i.qty}`);
        priced.set(i.key, price);
      }
      if (!cancelled) setCart((c) => c.map((i) => (priced.has(i.key) ? { ...i, listUnitPrice: priced.get(i.key) ?? null } : i)));
    })();
    return () => { cancelled = true; };
  }, [cart, clientId, companyId]);

  /* ───── Adicionar artigos ───── */
  const addProduct = useCallback(async (product: ProductDTO, sellable: boolean, qty = 1, note?: string) => {
    if (!session) return toast.error('Caixa fechado. Abra o caixa antes de adicionar artigos.');
    if (!sellable) return toast.error(`O artigo '${product.name}' está esgotado.`);
    const existing = cart.find((i) => !i.serial && i.product.id === product.id);
    if (existing) {
      setCart((c) => c.map((i) => (i.key === existing.key ? { ...i, qty: i.qty + qty } : i)));
      setSelectedKey(existing.key);
      return;
    }
    // A second click while the first is still looking up the promotion adds to the line that click creates.
    const inflight = pendingAdds.current.get(product.id!) ?? addedBeforeRender.current.get(product.id!);
    if (inflight) {
      const first = await inflight;
      if (first) {
        setCart((c) => c.map((i) => (i.key === first.key ? { ...i, qty: i.qty + qty } : i)));
        setSelectedKey(first.key);
      }
      return;
    }
    const adding = (async (): Promise<CartItem | null> => {
      let promo = null;
      try {
        promo = await posApi.bestPromotion(companyId, product.id!, product.categoryId, qty);
      } catch (e) {
        toast.error(`Não foi possível consultar promoções: ${errorText(e)}`);
        return null;
      }
      const item = newCartItem(product, qty, Number(promo?.discountPercent ?? 0), { note: promo ? `Promo: ${promo.name}` : (note ?? '-') });
      setCart((c) => [...c, item]);
      setSelectedKey(item.key);
      if (product.saleType === 'WEIGHT') setQtyItem(item);
      return item;
    })();
    pendingAdds.current.set(product.id!, adding);
    try {
      const item = await adding;
      if (item) addedBeforeRender.current.set(product.id!, adding);
    } finally { pendingAdds.current.delete(product.id!); }
  }, [session, cart, companyId]);

  const addCatalogItem = (it: POSCatalogItemDTO) => { if (it.product) void addProduct(it.product, it.sellable); };

  async function submitBarcode() {
    const code = barcode.trim();
    if (!code) return;
    setBarcode('');
    try {
      const item = await posApi.findPOSCatalogItemByBarcode(code, whId);
      if (item?.product) {
        if (!item.sellable) return toast.error(`Sem stock: o artigo '${item.product.name}' está esgotado.`);
        return void addProduct(item.product, true);
      }
      const unit = await posApi.findUnitByBarcode(companyId, code, whId).catch(() => null);
      if (unit?.item?.product) {
        if (!unit.item.sellable) return toast.error(`Sem stock: o artigo '${unit.item.product.name}' está esgotado.`);
        const factor = Number(unit.factorToBase ?? 1);
        return void addProduct(unit.item.product, true, factor, `1 ${(unit.unitName ?? '').toLowerCase()} = ${fmtQty(factor)}`);
      }
      toast.error(`Produto não encontrado: ${code}`);
    } catch (e) {
      toast.error(errorText(e));
    } finally {
      barcodeRef.current?.focus();
    }
  }

  /* ───── Linhas ───── */
  const changeQty = (item: CartItem | null, delta: number) => {
    if (!item) return;
    const q = item.qty + delta;
    if (q <= 0) return removeLine(item);
    setCart((c) => c.map((i) => (i.key === item.key ? { ...i, qty: q } : i)));
  };
  const removeLine = (item: CartItem | null) => {
    if (!item) return;
    setCart((c) => c.filter((i) => i.key !== item.key));
    if (selectedKey === item.key) setSelectedKey(null);
  };

  /* ───── Vendas em espera ───── */
  function suspendSale() {
    if (!cart.length) return toast.error('O carrinho está vazio: não há venda para pôr em espera.');
    const sale: SuspendedSale = {
      id: uuid(), companyId, operator, suspendedAt: new Date().toISOString(), clientId, clientName: client?.name ?? clientSearch.trim(),
      warehouseId: whId, quotationId: quotation?.id ?? null, quotationNumber: quotation?.number ?? null, total: totals.total,
      lines: cart.map((i) => ({
        productId: i.product.id!, productName: i.product.name ?? '', quantity: i.qty, discount: i.discount,
        batch: i.batch, serial: i.serial, note: i.note, customUnitPrice: i.customUnitPrice,
      })),
    };
    try {
      suspendedStore.add(sale);
    } catch (e) {
      return toast.error(errorText(e));
    }
    setSuspended(suspendedStore.forCompany(companyId));
    clearCart();
    toast.success(`Venda posta em espera (${fmtMoney(sale.total)}). Retome-a com Ctrl+R.`);
  }
  async function resumeSale(s: SuspendedSale) {
    if (cart.length) return toast.error('Conclua ou ponha em espera a venda actual antes de retomar outra.');
    try {
      const products = await posApi.getAllProducts();
      const byId = new Map(products.map((p) => [p.id, p]));
      const missing = s.lines.filter((l) => !byId.has(l.productId));
      const items = s.lines.filter((l) => byId.has(l.productId)).map((l) => newCartItem(byId.get(l.productId)!, l.quantity, l.discount, {
        batch: l.batch, serial: l.serial, note: l.note, customUnitPrice: l.customUnitPrice,
      }));
      setCart(items);
      setClientId(s.clientId);
      if (!s.clientId) setClientSearch(s.clientName);
      if (s.warehouseId) setWarehouseId(String(s.warehouseId));
      setQuotation(s.quotationId ? { id: s.quotationId, number: s.quotationNumber ?? '' } : null);
      suspendedStore.remove(s.id);
      setSuspended(suspendedStore.forCompany(companyId));
      setDialog(null);
      if (missing.length) toast.error(`${missing.length} artigo(s) já não existem e foram ignorados: ${missing.map((m) => m.productName).join(', ')}`);
      else toast.success('Venda retomada.');
    } catch (e) {
      toast.error(`Não foi possível retomar a venda: ${errorText(e)}`);
    }
  }

  /* ───── Cotação ───── */
  function importQuotation(q: QuotationDTO, force = false) {
    if (cart.length && !force) { setReplaceQuotation(q); return; }
    void (async () => {
      try {
        const products = await posApi.getAllProducts();
        const byId = new Map(products.map((p) => [p.id, p]));
        const items = (q.lines ?? []).filter((l) => byId.has(l.productId)).map((l) => newCartItem(byId.get(l.productId)!, Number(l.quantity ?? 1),
          Number(l.discountPercentage ?? 0), { customUnitPrice: l.unitPrice ?? null, note: `Cotação ${q.quotationNumber}` }));
        if (!items.length) return toast.error('A cotação não tem artigos disponíveis para venda.');
        setCart(items);
        setDiscountAuthorization(null);
        if (q.clientId) setClientId(q.clientId); else { setClientId(null); setClientSearch(q.walkInName ?? ''); }
        if (q.warehouseId) setWarehouseId(String(q.warehouseId));
        setQuotation({ id: q.id!, number: q.quotationNumber ?? '' });
        setDialog(null);
        toast.success(`Cotação ${q.quotationNumber} importada para o carrinho.`);
      } catch (e) {
        toast.error(errorText(e));
      }
    })();
  }

  /* ───── Checkout (PosCheckoutCoordinator) ───── */
  function startCheckout(nameOverride?: string) {
    if (!session) return toast.error('Caixa Fechada. É necessário abrir sessão antes de vender.');
    if (!cart.length) return toast.error('O carrinho está vazio.');
    if (!warehouses.length) return toast.error('Configuração incompleta: falta um armazém. Um gestor pode registá-lo em Armazéns.');
    if (!accounts.length) return toast.error('Configuração incompleta: falta uma conta de tesouraria. Um gestor pode abri-la em Tesouraria, «Nova conta».');
    if (!whId || !accountId) return toast.error('Seleccione o armazém e a conta de tesouraria.');
    const name = client ? null : (nameOverride ?? clientSearch).trim();
    if (!client && !name) { setWalkInName(''); setDialog('walkin'); return; }
    if (credit) {
      if (!client) return toast.error('Crédito não autorizado: vendas a crédito exigem a selecção de um cliente registado.');
      const limit = client.creditLimit;
      if (limit != null && limit <= 0) return toast.error(`Crédito não autorizado: o cliente '${client.name}' não tem autorização para vendas a crédito (limite de 0,00 MT).`);
      if (limit != null && totals.total > limit) {
        return toast.error(`Crédito não autorizado: limite de crédito excedido. Limite: ${fmtMoney(limit)} | Requerido: ${fmtMoney(totals.total)}.`);
      }
      return void submitSale([{ method: 'CREDIT', amount: totals.total, tenderedAmount: 0, reference: 'Venda a crédito', treasuryAccountId: null }], name);
    }
    setDialog('payment');
  }

  async function submitSale(payments: PosPaymentRequest[], walkIn: string | null) {
    setBusy(true);
    const fiado = credit;
    try {
      const inv = await posApi.checkout({
        operator, companyId, clientId: client?.id ?? null, walkInName: client ? null : walkIn, warehouseId: whId,
        treasuryAccountId: null, lines: cart.map(toCheckoutLine), payments, contingencyReference: `POS-${uuid()}`,
        quotationId: quotation?.id ?? null, discountAuthorization,
      });
      toast.success(`Venda concluída · ${inv.invoiceNumber} · ${fmtMoney(inv.totalAmount)} · ${fiado ? 'EM DÍVIDA (fiado)' : 'PAGO'}.`);
      setDialog(null);
      clearCart();
      if (inv.id) setPrintAsk({ id: inv.id, number: inv.invoiceNumber ?? '' });
      sessionQ.refetch(); todayQ.refetch(); catalogQ.refetch();
    } catch (e) {
      toast.error(`Não foi possível concluir a venda: ${errorText(e)}`);
    } finally {
      setBusy(false);
      searchRef.current?.focus();
    }
  }

  /* ───── Atalhos (PosKeyboardShortcutsHandler) ───── */
  const anyDialog = dialog !== null || !!qtyItem || !!discItem || !!replaceQuotation || !!printAsk;
  const handlers = useRef<(e: KeyboardEvent) => void>(() => {});
  handlers.current = (e: KeyboardEvent) => {
    if (e.ctrlKey && !e.altKey) {
      const k = e.key.toLowerCase();
      if (k === 'n') { e.preventDefault(); if (!anyDialog) { clearCart(); setClientSearch(''); searchRef.current?.focus(); } return; }
      if (k === 's') { e.preventDefault(); if (!anyDialog && view === 'sale') suspendSale(); return; }
      if (k === 'r') { e.preventDefault(); if (!anyDialog) setDialog('suspended'); return; }
      return;
    }
    if (/^F\d{1,2}$/.test(e.key)) {
      e.preventDefault();
      if (anyDialog) return;
      if (!canChange && CHANGE_ONLY_SHORTCUTS.has(e.key)) return;
      switch (e.key) {
        case 'F1': setDialog('help'); break;
        case 'F2': setView('sale'); setTimeout(() => searchRef.current?.focus()); break;
        case 'F3': setView('sale'); setTimeout(() => barcodeRef.current?.focus()); break;
        case 'F4': setView('sale'); setTimeout(() => clientRef.current?.focus()); break;
        case 'F5': if (selected) setDiscItem(selected); else toast.error('Seleccione uma linha do carrinho.'); break;
        case 'F6': if (selected) setQtyItem(selected); else toast.error('Seleccione uma linha do carrinho.'); break;
        case 'F7': setDialog('quotation'); break;
        case 'F8': setView('history'); toast('Seleccione a venda no histórico e use «Devolver / Trocar».'); break;
        case 'F9': if (session) setDialog('movement'); else toast.error('Abra o caixa primeiro.'); break;
        case 'F10': startCheckout(); break;
        case 'F11': setView((v) => (v === 'sale' ? 'history' : 'sale')); break;
        case 'F12': if (session) setDialog('close'); else toast.error('Não há caixa aberto para fechar.'); break;
      }
      return;
    }
    if (anyDialog) return;
    const target = e.target as HTMLElement | null;
    const typing = target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT');
    if (e.key === 'Escape') {
      if (search) setSearch(''); else if (barcode) setBarcode('');
      return;
    }
    if (typing || view !== 'sale') return;
    if (e.key === 'Delete') { e.preventDefault(); removeLine(selected); }
    else if (e.key === '+') { e.preventDefault(); changeQty(selected, 1); }
    else if (e.key === '-') { e.preventDefault(); changeQty(selected, -1); }
  };
  useEffect(() => {
    const fn = (e: KeyboardEvent) => handlers.current(e);
    window.addEventListener('keydown', fn);
    return () => window.removeEventListener('keydown', fn);
  }, []);

  const refreshAll = () => { sessionQ.refetch(); todayQ.refetch(); catalogQ.refetch(); clientsQ.refetch(); warehousesQ.refetch(); accountsQ.refetch(); };
  const t = todayQ.data;
  const catalog = catalogQ.data;

  return (
    // From lg the sale fills the window (less the 3.5rem top bar and the page padding) and only the product and cart
    // lists scroll, so totals and "Finalizar Venda" are always on screen. In a very low window the page scrolls.
    <div className={cn(view === 'sale' && 'lg:flex lg:h-[calc(100dvh-6.5rem)] lg:min-h-[30rem] lg:flex-col')}>
      <PageHeader title="POS — Caixa" subtitle="Venda rápida ao balcão" icon={<HiOutlineCalculator />}
        actions={(
          <>
            {/* F11 goes to the other view, so the key sits on the button it opens (a lone F11 at the end did not say which). */}
            <Segmented size="md" tone="solid" label="Vista do POS" value={view} onChange={setView}
              options={(['sale', 'history'] as const).map((v) => ({ value: v, title: `Ir para ${v === 'sale' ? 'Venda' : 'Histórico'} (F11)`,
                label: <>{v === 'sale' ? 'Venda' : 'Histórico'}{view !== v && <Kbd>F11</Kbd>}</> }))} />
            {/* On a phone the header shows icons only: the count moves to a badge on the icon. */}
            <Button variant="outline" onClick={() => setDialog('suspended')}
              icon={<span className="relative flex"><HiOutlinePauseCircle className="h-[1.1em] w-[1.1em]" />
                {suspended.length > 0 && <span className="absolute -right-2 -top-2 min-w-[16px] rounded-full bg-brand-600 px-1 text-center text-[10px] font-bold leading-4 text-white sm:hidden">{suspended.length}</span>}</span>}>
              {`Em espera (${suspended.length})`}
            </Button>
            <div className="relative">
              <Button variant="outline" icon={<HiOutlineBanknotes />} onClick={() => setCashMenu((m) => !m)}>Caixa e Turno</Button>
              {/* A touch screen has no mouse leaving the menu: a tap anywhere else closes it. */}
              {cashMenu && <div className="fixed inset-0 z-20" onClick={() => setCashMenu(false)} aria-hidden />}
              {cashMenu && (
                <div className="absolute right-0 z-30 mt-1 w-64 rounded-lg border border-hairline bg-surface py-1 shadow-lg"
                  onMouseLeave={() => setCashMenu(false)}>
                  {[
                    ...(canChange ? [{ label: 'Movimento de caixa (F9)', icon: <HiOutlineArrowsRightLeft />, on: () => setDialog('movement'), needs: true }] : []),
                    { label: 'Passagem de turno', icon: <HiOutlineUser />, on: () => setDialog('handover'), needs: true },
                    { label: 'Histórico de fechos (Z)', icon: <HiOutlineClock />, on: () => setDialog('history'), needs: false },
                    { label: 'Atalhos de teclado (F1)', icon: <HiOutlineQuestionMarkCircle />, on: () => setDialog('help'), needs: false },
                  ].map((a) => (
                    <button key={a.label} type="button" disabled={a.needs && !session}
                      onClick={() => { setCashMenu(false); a.on(); }}
                      className="flex w-full items-center gap-2 px-3 py-2 text-left text-sm hover:bg-slate-50 disabled:opacity-40 dark:hover:bg-slate-800">
                      {a.icon}{a.label}
                    </button>
                  ))}
                </div>
              )}
            </div>
            {session
              ? <Button variant="danger" icon={<HiOutlineLockClosed />} onClick={() => setDialog('close')}>Fechar Caixa (F12)</Button>
              : <Button variant="success" icon={<HiOutlineLockOpen />} onClick={() => setDialog('open')}>Abrir Caixa</Button>}
            <Button variant="ghost" icon={<HiArrowPath />} onClick={refreshAll} title="Actualizar" />
          </>
        )} />

      {/* Session state: one short line, then today's figures on three small cards; side by side from lg. */}
      <div className="shrink-0 lg:grid lg:grid-cols-[minmax(0,1fr)_26rem] lg:gap-2">
        <div className={cn('mb-2 flex min-w-0 items-center lg:mb-3 gap-2 rounded-lg px-3 py-2 text-sm font-semibold',
          sessionQ.isLoading ? 'bg-slate-100 text-muted dark:bg-slate-800'
            : session ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-300' : 'bg-amber-50 text-amber-700 dark:bg-amber-900/30 dark:text-amber-300')}>
          {sessionQ.isLoading ? <><Spinner className="h-4 w-4" /> A verificar sessão de caixa…</>
            : session ? <><HiOutlineLockOpen className="h-4 w-4 shrink-0" /><span className="truncate">Caixa aberta · {session.currentOperator || session.operator} · Fundo {fmtMoney(session.openingBalance ?? 0)}</span></>
              : <><HiOutlineLockClosed className="h-4 w-4 shrink-0" /><span className="truncate">Caixa fechada. Abra a caixa antes de vender.</span></>}
        </div>
        <KpiMiniRow>
          <KpiMini label="Vendas hoje" value={t?.count ?? 0} tone="blue" icon={<HiOutlineReceiptPercent />} />
          <KpiMini label="Total hoje" value={fmtMoney(t?.totalAmount ?? 0)} tone="green" icon={<HiOutlineBanknotes />} />
          <KpiMini label="Vs ontem" title="Total de hoje comparado com o de ontem"
            tone={t?.totalVariationPercent == null ? 'slate' : t.totalVariationPercent >= 0 ? 'green' : 'red'}
            icon={t?.totalVariationPercent != null && t.totalVariationPercent < 0 ? <HiArrowTrendingDown /> : <HiArrowTrendingUp />}
            value={t?.totalVariationPercent == null ? '—' : `${t.totalVariationPercent >= 0 ? '+' : ''}${t.totalVariationPercent.toFixed(1).replace('.', ',')}%`} />
        </KpiMiniRow>
      </div>

      {view === 'history' ? (
        <SalesHistory companyId={companyId} operator={operator} warehouses={warehouses} accounts={accounts} />
      ) : (
        <>
          {/* Barra de selecção */}
          <div className="mb-3 grid shrink-0 grid-cols-1 gap-2 md:grid-cols-6 2xl:grid-cols-5">
            <div className="relative md:col-span-2 2xl:col-span-1">
              <HiOutlineQrCode className="pointer-events-none absolute left-3 top-1/2 h-5 w-5 -translate-y-1/2 text-muted" />
              <Input ref={barcodeRef} value={barcode} onChange={(e) => setBarcode(e.target.value)} placeholder="Código de barras (F3) + Enter"
                onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); void submitBarcode(); } }}
                className="h-12 [@media(max-height:800px)]:lg:h-control pl-10 text-base" />
            </div>
            <div className="flex gap-2 md:contents">
              <Input ref={clientRef} value={clientSearch} placeholder="Cliente / NUIT (F4)" onChange={(e) => setClientSearch(e.target.value)}
                className="h-12 [@media(max-height:800px)]:lg:h-control min-w-0 flex-1 text-base md:col-span-2 2xl:col-span-1" />
              <Select aria-label="Cliente" value={clientId ?? ''} onChange={(e) => setClientId(e.target.value ? Number(e.target.value) : null)}
                className="h-12 [@media(max-height:800px)]:lg:h-control min-w-0 flex-[1.3] md:col-span-2 2xl:col-span-1">
                <option value="">{clientSearch.trim() ? `Não registado: ${clientSearch.trim()}` : 'Cliente não registado'}</option>
                {client && !filteredClients.includes(client) && <option value={client.id ?? ''}>{clientLabel(client)}</option>}
                {filteredClients.slice(0, 200).map((c) => <option key={c.id} value={c.id ?? ''}>{clientLabel(c)}</option>)}
              </Select>
            </div>
            <Select value={warehouseId} onChange={(e) => setWarehouseId(e.target.value)} className="h-12 [@media(max-height:800px)]:lg:h-control md:col-span-3 2xl:col-span-1" placeholder="Armazém…"
              options={warehouses.map((w) => ({ value: w.id ?? '', label: `Armazém: ${w.name}` }))} />
            <Select value={accountId} onChange={(e) => setAccountId(e.target.value)} className="h-12 [@media(max-height:800px)]:lg:h-control md:col-span-3 2xl:col-span-1" placeholder="Conta…"
              options={accounts.map((a) => ({ value: a.id ?? '', label: `Conta: ${a.name}` }))} />
          </div>

          {quotation && (
            <div className="mb-3 flex shrink-0 items-center gap-3 rounded-lg bg-blue-50 px-4 py-2 text-sm text-blue-700 dark:bg-blue-900/30 dark:text-blue-200">
              <HiOutlineDocumentText /> Cotação vinculada: <b>{quotation.number}</b>
              <Button size="xs" variant="ghost" icon={<HiOutlineXMark />} className="ml-auto" onClick={() => setQuotation(null)}>Desvincular</Button>
            </div>
          )}

          <div className="grid grid-cols-1 items-start gap-4 lg:min-h-0 lg:flex-1 lg:grid-cols-[minmax(0,36fr)_minmax(0,64fr)] lg:grid-rows-[minmax(0,1fr)] lg:items-stretch">
            {/* Catálogo */}
            <section className="card min-w-0 p-3 lg:flex lg:min-h-0 lg:flex-col">
              <div className="mb-3 flex shrink-0 flex-wrap items-center gap-2">
                <div className="relative min-w-0 flex-1 sm:min-w-[220px]">
                  <HiOutlineCube className="pointer-events-none absolute left-3 top-1/2 h-5 w-5 -translate-y-1/2 text-muted" />
                  <Input ref={searchRef} value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Pesquisar produto (F2)" title="Pesquisar por nome, código ou referência"
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        const items = catalog?.items ?? [];
                        if (items.length === 1) { addCatalogItem(items[0]); setSearch(''); }
                      }
                    }}
                    className="h-12 [@media(max-height:800px)]:lg:h-control pl-10 text-base" />
                </div>
                <Segmented size="lg" tone="solid" label="Artigos" value={availableOnly} onChange={(a: boolean) => { setAvailableOnly(a); setCatalogPage(0); }}
                  options={[{ value: false, label: 'Todos' }, { value: true, label: 'Disponíveis' }]} />
              </div>
              {catalogQ.isLoading ? <div className="flex justify-center py-16"><Spinner /></div>
                : catalogQ.error ? <p className="py-10 text-center text-sm text-red-600">{errorText(catalogQ.error)}</p>
                  : !catalog?.items?.length ? <p className="py-16 text-center text-sm text-muted">Nenhum produto encontrado.</p> : (
                    <div className="grid auto-rows-max grid-cols-2 content-start gap-2 sm:grid-cols-3 lg:min-h-0 lg:flex-1 lg:grid-cols-2 lg:overflow-y-auto 2xl:grid-cols-3">
                      {catalog.items.map((it) => {
                        const p = it.product;
                        if (!p) return null;
                        return (
                          <button key={p.id} type="button" onClick={() => addCatalogItem(it)} disabled={!session}
                            title={session ? `Adicionar ${p.name}` : 'Abra o caixa para vender'}
                            className={cn('flex min-h-[112px] flex-col [container-type:inline-size] rounded-lg border p-2.5 text-left transition-all active:scale-[0.98]',
                              it.sellable ? 'border-hairline bg-surface hover:border-brand-500 hover:shadow'
                                : 'border-hairline bg-thead opacity-60', !session && 'cursor-not-allowed')}>
                            <span className="line-clamp-2 shrink-0 text-sm font-semibold leading-tight">{p.name}</span>
                            <span className="mt-0.5 truncate text-[11px] text-muted">{productCode(p)}</span>
                            <span className="mt-auto flex flex-wrap items-end justify-between gap-1 pt-1">
                              <span className="flex flex-col leading-tight" title={`Sem IVA: ${fmtMoney(p.unitPrice)}`}>
                                <span className="whitespace-nowrap text-base font-bold text-brand-700 dark:text-brand-100" style={fitText(fmtMoney(priceWithVat(p)), '1rem')}>{fmtMoney(priceWithVat(p))}</span>
                                <span className="text-[10px] text-muted">com IVA</span>
                              </span>
                              {it.sellable
                                ? (p.stockTracked && it.stockQuantity != null ? <span className="text-[11px] text-muted">{fmtQty(Number(it.stockQuantity))} un</span> : null)
                                : <Badge tone="red">ESGOTADO</Badge>}
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  )}
              {catalog && catalog.totalPages > 0 && (
                <div className="mt-3 flex shrink-0 items-center justify-between text-sm text-muted">
                  <span>{catalogPage + 1} de {Math.max(1, catalog.totalPages)} · {catalog.totalElements} produtos</span>
                  <div className="flex gap-2">
                    <Button variant="outline" icon={<HiOutlineChevronLeft />} disabled={catalogPage === 0} onClick={() => setCatalogPage((p) => p - 1)} />
                    <Button variant="outline" icon={<HiOutlineChevronRight />} disabled={catalogPage + 1 >= catalog.totalPages} onClick={() => setCatalogPage((p) => p + 1)} />
                  </div>
                </div>
              )}
            </section>

            {/* Carrinho */}
            <section className="card flex min-w-0 flex-col lg:min-h-0">
              <div className="flex items-center gap-2 border-b border-hairline px-3 py-2.5">
                <HiOutlineShoppingCart className="h-5 w-5 text-brand-600" />
                <span className="font-semibold">Carrinho</span>
                <span className="text-xs text-muted">{cart.length} {cart.length === 1 ? 'linha' : 'linhas'} · {fmtQty(totals.units)} un</span>
                <div className="ml-auto flex gap-1">
                  <Button size="sm" variant="ghost" icon={<HiOutlineArrowDownTray />} onClick={() => setDialog('quotation')} title="Importar cotação (F7)">Cotação</Button>
                  {canChange && <Button size="sm" variant="ghost" icon={<HiArrowUturnLeft />} onClick={() => setView('history')} title="Devolução (F8)">Devolução</Button>}
                </div>
              </div>
              <div className="max-h-[46vh] min-h-[200px] flex-1 overflow-y-auto lg:max-h-none lg:min-h-0">
                {cart.length === 0 ? (
                  <div className="flex h-full flex-col items-center justify-center gap-2 py-12 text-center text-sm text-muted">
                    <HiOutlineShoppingCart className="h-10 w-10" />
                    {session ? 'Leia um código de barras ou toque num produto.' : 'Abra o caixa para começar a vender.'}
                  </div>
                ) : (
                  <ul className="divide-y divide-hairline">
                    {cart.map((i) => {
                      const a = lineAmounts(i);
                      const isSel = selected?.key === i.key;
                      return (
                        <li key={i.key} onClick={() => setSelectedKey(i.key)}
                          className={cn('cursor-pointer px-3 py-2', isSel && 'bg-brand-50 dark:bg-brand-900/20')}>
                          <div className="flex items-start gap-2">
                            <div className="min-w-0 flex-1">
                              <div className="truncate text-sm font-semibold">{i.product.name}</div>
                              <div className="text-xs text-muted">
                                {fmtMoney(effectiveUnitPrice(i))}{i.listUnitPrice != null && i.customUnitPrice == null && i.listUnitPrice !== Number(i.product.unitPrice) ? ' (tabela)' : ''}
                                {' · IVA '}{ivaCellLabel(i)}
                                {i.discount > 0 && <span className="text-amber-600"> · Desc. {String(i.discount).replace('.', ',')}%</span>}
                              </div>
                              {i.note && i.note !== '-' && <div className="truncate text-[11px] text-blue-600">{i.note}</div>}
                            </div>
                            <div className="text-right text-sm font-bold">{fmtMoney(a.total)}</div>
                          </div>
                          <div className="mt-1.5 flex items-center gap-1">
                            <Button size="sm" variant="outline" icon={<HiOutlineMinus />} onClick={(e) => { e.stopPropagation(); changeQty(i, -1); }} />
                            <button type="button" onClick={(e) => { e.stopPropagation(); setQtyItem(i); }}
                              className="h-8 min-w-[56px] rounded-md border border-slate-300 px-2 text-sm font-bold dark:border-slate-600">{fmtQty(i.qty)}</button>
                            <Button size="sm" variant="outline" icon={<HiOutlinePlus />} onClick={(e) => { e.stopPropagation(); changeQty(i, 1); }} />
                            <Button size="sm" variant="ghost" icon={<HiOutlineReceiptPercent />} onClick={(e) => { e.stopPropagation(); setDiscItem(i); }}>Desc.</Button>
                            <Button size="sm" variant="ghost" className="ml-auto text-red-600" icon={<HiOutlineTrash />} onClick={(e) => { e.stopPropagation(); removeLine(i); }} />
                          </div>
                        </li>
                      );
                    })}
                  </ul>
                )}
              </div>
              <div className="space-y-1 border-t border-hairline px-4 py-3 text-sm lg:grid lg:shrink-0 lg:grid-cols-2 lg:items-center lg:gap-x-8 lg:gap-y-1 lg:space-y-0 lg:px-3 lg:py-2">
                <div className="flex justify-between"><span className="text-muted">Subtotal (s/ IVA)</span><span>{fmtMoney(totals.net)}</span></div>
                <div className="flex justify-between"><span className="text-muted">IVA</span><span>{fmtMoney(totals.tax)}</span></div>
                <div className="flex items-end justify-between pt-1 lg:order-1 lg:pt-0">
                  <span className="text-base font-semibold">TOTAL</span>
                  <span className="whitespace-nowrap text-2xl sm:text-3xl lg:text-2xl 2xl:text-3xl font-extrabold text-brand-700 dark:text-brand-100">{fmtMoney(totals.total)}</span>
                </div>
                <div className="pt-1 lg:pt-0">
                  <Checkbox label="Venda a Crédito (Conta Corrente)" checked={credit} onChange={setCredit} />
                </div>
                {discountAuthorization && <div className="text-xs text-emerald-600 lg:order-2 lg:col-span-2"><HiOutlineCheckCircle className="mr-1 inline" />Desconto autorizado por gerente</div>}
              </div>
              {/* Below lg the catalogue sits above the cart, so a sticky bar would stay inside the cart card and leave the
                  screen while browsing products: it is fixed to the bottom of the screen instead (the spacer keeps the end
                  of the page reachable). On lg it is part of the cart column. */}
              {/* harness-allow: UI-04 barra de cobrança do POS: dois botões grandes lado a lado também no telemóvel */}
              <div className="safe-bottom fixed inset-x-0 bottom-0 z-30 grid grid-cols-2 gap-2 border-t border-hairline bg-surface px-3 py-3 shadow-[0_-6px_16px_-8px_rgb(0_0_0/0.15)] lg:static lg:z-auto lg:shrink-0 lg:grid-cols-[auto_auto_minmax(0,1fr)] lg:rounded-b-card lg:border-0 lg:pt-0 lg:shadow-none">
                <Button variant="outline" size="lg" icon={<HiOutlinePauseCircle />} onClick={suspendSale} disabled={!cart.length}>Espera</Button>
                <Button variant="outline" size="lg" icon={<HiOutlineXMark />} onClick={clearCart} disabled={!cart.length}>Limpar</Button>
                <Button variant="success" size="lg" loading={busy} disabled={!cart.length || !session} onClick={() => startCheckout()} className="col-span-2 h-14 text-lg lg:col-span-1 lg:h-12">
                  Finalizar Venda<span className="hidden lg:inline"> (F10)</span>
                  {cart.length > 0 && <span className="lg:hidden"> · {fmtMoney(totals.total)}</span>}
                </Button>
              </div>
            </section>
          </div>
          <div aria-hidden className="h-40 lg:hidden" />

          <div className="mt-3 hidden shrink-0 flex-wrap gap-x-4 gap-y-1 text-xs text-muted [@media(min-width:1024px)_and_(min-height:900px)]:flex">
            {shortcutsFor(canChange).slice(0, 15).map(([k, d]) => <span key={k}><kbd className="font-mono font-semibold text-slate-700 dark:text-slate-300">{k}</kbd> {d}</span>)}
          </div>
        </>
      )}

      {/* Diálogos */}
      <OpenSessionDialog open={dialog === 'open'} onClose={() => setDialog(null)} operator={operator} companyId={companyId} onOpened={() => sessionQ.refetch()} />
      <CashMovementDialog open={dialog === 'movement'} onClose={() => setDialog(null)} sessionId={session?.id ?? null} onDone={() => sessionQ.refetch()} />
      <BlindCloseDialog open={dialog === 'close'} onClose={() => setDialog(null)} session={session} accounts={accounts}
        onClosed={() => { sessionQ.refetch(); todayQ.refetch(); }} />
      <ShiftHandoverDialog open={dialog === 'handover'} onClose={() => setDialog(null)} session={session} onDone={() => sessionQ.refetch()} />
      <SessionHistoryDialog open={dialog === 'history'} onClose={() => setDialog(null)} companyId={companyId} />
      <ImportQuotationDialog open={dialog === 'quotation'} onClose={() => setDialog(null)} companyId={companyId} onImport={(q) => importQuotation(q)} />
      <SuspendedSalesDialog open={dialog === 'suspended'} onClose={() => setDialog(null)} sales={suspended} onResume={resumeSale}
        onDiscard={(s) => { suspendedStore.remove(s.id); setSuspended(suspendedStore.forCompany(companyId)); }} />
      <ShortcutHelpDialog open={dialog === 'help'} onClose={() => setDialog(null)} canChange={canChange} />
      <PaymentDialog open={dialog === 'payment'} total={totals.total} accountId={accountId ? Number(accountId) : null} companyId={companyId}
        onClose={() => setDialog(null)} onConfirm={(p) => void submitSale([p], client ? null : clientSearch.trim())} />
      <QuantityDialog item={qtyItem} onClose={() => setQtyItem(null)}
        onApply={(q) => { setCart((c) => c.map((i) => (i.key === qtyItem?.key ? { ...i, qty: q } : i))); setQtyItem(null); }} />
      <DiscountDialog item={discItem} isManager={isManager} onClose={() => setDiscItem(null)}
        onApply={(pct, token) => {
          setCart((c) => c.map((i) => (i.key === discItem?.key ? { ...i, discount: pct } : i)));
          if (token) setDiscountAuthorization(token);
          setDiscItem(null);
        }} />
      <ConfirmDialog open={!!replaceQuotation} title="Substituir carrinho" tone="primary" confirmLabel="Substituir"
        message={`O carrinho actual será substituído pelos artigos da cotação ${replaceQuotation?.quotationNumber ?? ''}. Continuar?`}
        onClose={() => setReplaceQuotation(null)} onConfirm={() => { const q = replaceQuotation; setReplaceQuotation(null); if (q) importQuotation(q, true); }} />
      <ConfirmDialog open={!!printAsk} title="Imprimir recibo" tone="primary" confirmLabel="Imprimir"
        message={`Deseja imprimir o recibo da venda ${printAsk?.number ?? ''}?`} onClose={() => setPrintAsk(null)}
        onConfirm={() => {
          const p = printAsk; setPrintAsk(null);
          if (p) void print('RECEIPT', p.id, `Recibo da venda ${p.number}`, () => posApi.renderReceipt(p.id));
        }} />
      <Modal open={dialog === 'walkin'} onClose={() => setDialog(null)} size="sm" title="Identificação do Cliente"
        footer={<><Button variant="outline" onClick={() => setDialog(null)}>Cancelar</Button>
          <Button onClick={() => {
            const n = walkInName.trim();
            if (!n) return toast.error('É obrigatório indicar o nome do cliente para efectuar a venda no POS.');
            setClientSearch(n); setDialog(null); startCheckout(n);
          }}>Continuar</Button></>}>
        <p className="mb-3 text-sm text-muted">Venda a Cliente Não Registado</p>
        <Input label="Introduza o nome do cliente" autoFocus value={walkInName} maxLength={120} onChange={(e) => setWalkInName(e.target.value)}
          onKeyDown={(e) => { if (e.key === 'Enter' && walkInName.trim()) { const n = walkInName.trim(); setClientSearch(n); setDialog(null); startCheckout(n); } }} />
      </Modal>
      {printDialog}
    </div>
  );
}
