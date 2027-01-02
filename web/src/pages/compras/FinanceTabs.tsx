/** Reposição, Contas a Pagar (+ Antiguidade e Pagamento), Divergências e Devoluções, Conta Corrente de fornecedor. */
import { useEffect, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineBanknotes, HiOutlineShoppingCart, HiOutlineCheck, HiOutlineClock, HiOutlineDocumentArrowDown, HiOutlineExclamationTriangle, HiOutlineFire, HiOutlineCube, HiOutlineCurrencyDollar } from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, Input, KpiCard, KpiGrid, Modal, QueryState, Select, Tabs, Textarea, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { openBlob } from '@/api/http';
import { purchasesApi } from '@/api/modules/purchases';
import { purchasesSupportApi } from '@/api/modules/purchasesSupport';
import type { GoodsReceiptDiscrepancyDTO, PayableDTO, ReorderSuggestionDTO, SupplierAgingDTO, SupplierReturnDTO, SupplierStatementLineDTO } from '@/contracts/generated';
import { daysAgo, fmtDate, fmtMoney, fmtNumber, today } from '@/lib/format';
import { toNum, useCompanyId } from '@/components/domain/inventory';
import { dash, useSuppliers, useTreasuryAccounts } from './shared';
import type { OrderPrefill } from './OrdersTab';

/* ───────────── Reposição ───────────── */

const urgencyOf = (s: ReorderSuggestionDTO) => s.urgencyStatus ?? ((s.currentStock ?? 0) <= 0 ? 'ESGOTADO' : 'BAIXO');

export function ReorderTab({ onOrder }: { onOrder: (p: OrderPrefill) => void }) {
  const companyId = useCompanyId();
  const q = useApi(['purchases', 'reorder'], () => purchasesApi.suggestions(companyId), { enabled: companyId > 0 });
  const [urgency, setUrgency] = useState('');
  const [supplier, setSupplier] = useState('');
  const [bu, setBu] = useState('');
  const list = q.data ?? [];
  const out = list.filter((s) => urgencyOf(s).toUpperCase() === 'ESGOTADO').length;
  const critical = list.filter((s) => /^CR[IÍ]TICO$/i.test(urgencyOf(s))).length;
  const cost = list.reduce((a, s) => a + (s.estimatedTotalCost ?? 0), 0);
  const suppliers = [...new Set(list.map((s) => s.supplierName).filter((x): x is string => !!x))].sort();
  const bus = [...new Set(list.map((s) => s.businessUnitName).filter((x): x is string => !!x))].sort();
  const rows = list.filter((s) => (!urgency || urgencyOf(s) === urgency) && (!supplier || s.supplierName === supplier) && (!bu || (bu === '—' ? !s.businessUnitName : s.businessUnitName === bu)));
  const columns: Column<ReorderSuggestionDTO>[] = [
    { key: 'name', header: 'Produto' }, { key: 'sku', header: 'SKU', wideOnly: true },
    { key: 'currentStock', header: 'Stock Actual', align: 'right', render: (s) => fmtNumber(s.currentStock) },
    { key: 'minStock', header: 'Mínimo', wideOnly: true, align: 'right', render: (s) => fmtNumber(s.minStock) },
    { key: 'dailySalesRate', header: 'Venda/Dia', wideOnly: true, align: 'right', render: (s) => `${fmtNumber(s.dailySalesRate ?? 0)} /dia` },
    { key: 'daysRemaining', header: 'Dias Stock', align: 'right', render: (s) => (s.daysRemaining == null ? '—' : `${s.daysRemaining} ${s.daysRemaining === 1 ? 'dia' : 'dias'}`) },
    { key: 'unitsPerBox', header: 'Und/Cx', wideOnly: true, align: 'right' },
    { key: 'suggestedBoxes', header: 'Sugerido (cx)', align: 'right', render: (s) => fmtNumber(Math.round(s.suggestedBoxes ?? 0)) },
    { key: 'suggestedUnits', header: 'Sugerido (und)', wideOnly: true, align: 'right', render: (s) => fmtNumber(Math.round(s.suggestedUnits ?? 0)) },
    { key: 'supplierName', header: 'Fornecedor Habitual', value: (s) => s.supplierName ?? '—' },
    { key: 'estimatedUnitPrice', header: 'Preço Unit.', wideOnly: true, align: 'right', render: (s) => fmtMoney(s.estimatedUnitPrice ?? 0) },
    { key: 'estimatedTotalCost', header: 'Custo Total', align: 'right', render: (s) => fmtMoney(s.estimatedTotalCost ?? 0) },
    { key: 'urgency', header: 'Urgência', value: urgencyOf, render: (s) => { const u = urgencyOf(s); return <Badge tone={u === 'ESGOTADO' ? 'red' : /^CR/i.test(u) ? 'amber' : 'blue'}>{u}</Badge>; } },
    { key: 'businessUnitName', header: 'Negócio', wideOnly: true, value: (s) => s.businessUnitName ?? '—' },
    { key: 'a', header: '', sortable: false, render: (s) => <Button size="xs" variant="success" onClick={() => onOrder({ supplierId: s.supplierId, productId: s.productId, quantity: s.suggestedUnits, unitPrice: s.estimatedUnitPrice })}>Encomendar</Button> },
  ];
  return (
    <>
      <KpiGrid>
        <KpiCard label="Produtos Esgotados" value={out} hint="Sem stock disponível" tone="red" icon={<HiOutlineExclamationTriangle />} />
        <KpiCard label="Ruptura Iminente" value={critical} hint="Cobertura até 7 dias" tone="amber" icon={<HiOutlineFire />} />
        <KpiCard label="Total a Repor" value={list.length} hint="Produtos com sugestão" tone="blue" icon={<HiOutlineCube />} />
        <KpiCard label="Custo Estimado" value={fmtMoney(cost)} hint="Investimento sugerido" tone="green" icon={<HiOutlineCurrencyDollar />} />
      </KpiGrid>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} rowKey={(s) => s.productId ?? 0} searchPlaceholder="Pesquisar produto, SKU ou fornecedor…"
        empty={<p className="py-8 text-center text-sm text-muted">Sem reposições pendentes — todo o stock está em níveis adequados acima do mínimo.</p>}
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={[{ value: '—', label: '—' }, ...bus.map((b) => ({ value: b, label: b }))]} />
          <Select value={urgency} onChange={(e) => setUrgency(e.target.value)} placeholder="Todas as urgências" options={['ESGOTADO', 'CRÍTICO', 'BAIXO'].map((u) => ({ value: u, label: u }))} />
          <Select value={supplier} onChange={(e) => setSupplier(e.target.value)} placeholder="Todos os fornecedores" options={suppliers.map((s) => ({ value: s, label: s }))} />
          <Button variant="success" icon={<HiOutlineShoppingCart />} onClick={() => onOrder({})}>Criar Encomenda</Button>
        </>} />
    </>
  );
}

/* ───────────── Contas a Pagar ───────────── */

const daysOverdue = (p: PayableDTO) => {
  if (!p.dueDate) return 0;
  const d = Math.floor((new Date(`${today()}T00:00:00`).getTime() - new Date(`${p.dueDate.slice(0, 10)}T00:00:00`).getTime()) / 86400000);
  return d > 0 ? d : 0;
};
const baseOutstanding = (p: PayableDTO) => p.baseOutstanding ?? p.outstanding ?? 0;
const cur = (p: PayableDTO) => p.currency || 'MZN';

export function PayablesTab() {
  const companyId = useCompanyId();
  const q = useApi(['purchases', 'payables'], () => purchasesApi.findPayablesByCompany(companyId), { enabled: companyId > 0 });
  const [bu, setBu] = useState('');
  const [paying, setPaying] = useState<PayableDTO | null>(null);
  const [aging, setAging] = useState(false);
  const list = q.data ?? [];
  const bus = [...new Set(list.map((p) => p.businessUnitName || 'Geral'))].sort();
  const rows = list.filter((p) => !bu || (p.businessUnitName || 'Geral') === bu);
  const totalBase = list.reduce((a, p) => a + baseOutstanding(p), 0);
  const columns: Column<PayableDTO>[] = [
    { key: 'purchaseNumber', header: 'Nº Compra' },
    { key: 'businessUnitName', header: 'Negócio', wideOnly: true, value: (p) => p.businessUnitName || 'Geral' },
    { key: 'supplierName', header: 'Fornecedor' },
    { key: 'currency', header: 'Moeda', wideOnly: true, value: cur },
    { key: 'totalAmount', header: 'Total', align: 'right', render: (p) => fmtMoney(p.totalAmount, cur(p)) },
    { key: 'amountPaid', header: 'Pago', wideOnly: true, align: 'right', render: (p) => fmtMoney(p.amountPaid, cur(p)) },
    { key: 'outstanding', header: 'Em Dívida', align: 'right', render: (p) => <b>{fmtMoney(p.outstanding, cur(p))}</b> },
    { key: 'base', header: 'Em Dívida (moeda base)', wideOnly: true, align: 'right', value: baseOutstanding, render: (p) => fmtMoney(baseOutstanding(p)) },
    { key: 'purchaseDate', header: 'Data', wideOnly: true, render: (p) => fmtDate(p.purchaseDate) },
    { key: 'supplierInvoiceNumber', header: 'Fatura Fornecedor', wideOnly: true, value: (p) => dash(p.supplierInvoiceNumber) },
    { key: 'dueDate', header: 'Vencimento', render: (p) => fmtDate(p.dueDate) },
    { key: 'overdue', header: 'Atraso (dias)', align: 'right', value: daysOverdue, render: (p) => { const d = daysOverdue(p); return d > 0 ? <Badge tone="red">{d}</Badge> : '0'; } },
    { key: 'a', header: '', sortable: false, render: (p) => (p.outstanding ?? 0) > 0 && <Button size="xs" variant="success" icon={<HiOutlineBanknotes />} onClick={() => setPaying(p)}>Pagar</Button> },
  ];
  return (
    <>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} rowKey={(p) => p.purchaseId ?? 0} searchPlaceholder="Nº compra ou fornecedor…"
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={bus.map((b) => ({ value: b, label: b }))} />
          <Button variant="outline" icon={<HiOutlineClock />} onClick={() => setAging(true)}>Antiguidade</Button>
        </>} />
      <p className="mt-2 text-sm text-muted">{list.length} fatura(s) em dívida · Total a pagar (moeda base): <b>{fmtMoney(totalBase)}</b></p>
      {paying && <PaymentModal payable={paying} onClose={() => setPaying(null)} />}
      {aging && <AgingModal onClose={() => setAging(false)} />}
    </>
  );
}

function PaymentModal({ payable, onClose }: { payable: PayableDTO; onClose: () => void }) {
  const accounts = useTreasuryAccounts();
  const foreign = !!payable.currency && payable.exchangeRate != null && payable.exchangeRate !== 1;
  const currency = foreign ? payable.currency! : 'MT';
  const [accountId, setAccountId] = useState('');
  const [amount, setAmount] = useState(String(payable.outstanding ?? 0));
  const [rate, setRate] = useState('');
  const [reference, setReference] = useState('');
  useEffect(() => {
    if (!foreign) return;
    purchasesSupportApi.proposeExchangeRate(payable.currency!, today()).then((p) => { if (p?.rate != null) setRate(String(p.rate)); }).catch(() => undefined);
  }, [foreign, payable.currency]);
  const save = useAction(() => {
    const acc = Number(accountId || accounts.data?.[0]?.id);
    const v = toNum(amount);
    if (!acc) throw new Error('Registe uma conta de tesouraria antes do pagamento.');
    if (v == null || v <= 0) throw new Error('Indique um valor a pagar válido.');
    return purchasesApi.registerSupplierPayment(payable.purchaseId!, v, acc, reference, foreign ? toNum(rate) : null);
  }, { success: 'Pagamento registado.', invalidate: [['purchases']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} title={`Pagar a Fornecedor — ${payable.purchaseNumber}`} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" loading={save.isPending} onClick={() => save.mutate()}>Pagar</Button></>}>
      <div className="mb-3 rounded-lg bg-thead p-3 text-sm">
        <div><b>Compra:</b> {payable.purchaseNumber} · <b>Fornecedor:</b> {payable.supplierName}</div>
        <div><b>Em dívida:</b> {fmtMoney(payable.outstanding, currency)}{foreign && ` · câmbio do documento ${payable.exchangeRate}`}</div>
      </div>
      <div className="form-flow">
        <Select label="Conta de Tesouraria" value={accountId} onChange={(e) => setAccountId(e.target.value)} options={(accounts.data ?? []).map((a) => ({ value: a.id!, label: a.name ?? '' }))} />
        <Input label={`Valor a Pagar (${currency})`} inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
        {foreign && <Input label="Câmbio do Pagamento" inputMode="decimal" value={rate} placeholder="Vazio: o servidor propõe" onChange={(e) => setRate(e.target.value)}
          hint={`Quanto vale 1 ${payable.currency} na moeda base hoje.`} />}
        <Input label="Referência" value={reference} onChange={(e) => setReference(e.target.value)} />
      </div>
    </Modal>
  );
}

function AgingModal({ onClose }: { onClose: () => void }) {
  const q = useApi(['purchases', 'aging'], purchasesApi.getPayablesAging);
  const m = (v?: number | null) => fmtMoney(v);
  return (
    <Modal open onClose={onClose} title="Antiguidade das Contas a Pagar" size="xl" footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      <p className="mb-3 text-sm text-muted">Dívida a fornecedores por escalão de atraso, pelo vencimento (moeda base).</p>
      <QueryState query={q}>{(a) => (
        <>
          <div className="mb-3 flex flex-wrap gap-2 text-sm">
            {(a.buckets ?? []).map((b, i) => <Badge key={i} tone="slate">{b.label}: {m(b.amount)} ({b.invoiceCount})</Badge>)}
            <Badge tone="blue">Total: {m(a.total)}</Badge><Badge tone="red">Vencido: {m(a.overdueTotal)}</Badge>
          </div>
          <DataTable<SupplierAgingDTO> search={false} dense rows={a.suppliers ?? []} rowKey={(s) => s.supplierId ?? 0} columns={[
            { key: 'supplierName', header: 'Fornecedor' }, { key: 'supplierTaxId', header: 'NUIT', value: (s) => dash(s.supplierTaxId) },
            { key: 'corrente', header: 'Por vencer', align: 'right', render: (s) => m(s.corrente) },
            { key: 'ate30', header: '1–30 dias', align: 'right', render: (s) => m(s.ate30) },
            { key: 'de31a60', header: '31–60 dias', align: 'right', render: (s) => m(s.de31a60) },
            { key: 'de61a90', header: '61–90 dias', align: 'right', render: (s) => m(s.de61a90) },
            { key: 'maisDe90', header: 'Mais de 90', align: 'right', render: (s) => m(s.maisDe90) },
            { key: 'total', header: 'Total', align: 'right', render: (s) => m(s.total) },
            { key: 'overdue', header: 'Vencido', align: 'right', render: (s) => m(s.overdue) },
            { key: 'oldestDueDate', header: 'Vencimento mais antigo', render: (s) => fmtDate(s.oldestDueDate) },
            { key: 'maxDaysOverdue', header: 'Maior atraso (dias)', align: 'right' },
          ]} />
        </>
      )}</QueryState>
    </Modal>
  );
}

/* ───────────── Divergências e Devoluções ───────────── */

export function IssuesTab() {
  const companyId = useCompanyId();
  const [sub, setSub] = useState('disc');
  const [scope, setScope] = useState<'open' | 'last90'>('open');
  const disc = useApi(['purchases', 'discrepancies', scope], () => purchasesApi.listDiscrepancies(scope === 'open', daysAgo(90), today()));
  const returns = useApi(['purchases', 'returns'], () => purchasesApi.listSupplierReturns(companyId), { enabled: companyId > 0 });
  const [resolving, setResolving] = useState<GoodsReceiptDiscrepancyDTO | null>(null);
  const [notes, setNotes] = useState('');
  const resolve = useAction(() => {
    if (!notes.trim()) throw new Error('Indique como a divergência foi resolvida (ex.: nota de crédito do fornecedor).');
    return purchasesApi.resolveDiscrepancy(resolving!.id!, notes.trim());
  }, { success: 'Divergência marcada como resolvida.', invalidate: [['purchases', 'discrepancies']], onSuccess: () => setResolving(null) });
  return (
    <>
      <Tabs tabs={[{ id: 'disc', label: 'Divergências de Recepção' }, { id: 'ret', label: 'Devoluções a Fornecedor (DF)' }]} active={sub} onChange={setSub} />
      {sub === 'disc' ? (
        <DataTable<GoodsReceiptDiscrepancyDTO> rows={disc.data} loading={disc.isLoading}
          toolbar={<Select value={scope} onChange={(e) => setScope(e.target.value as 'open' | 'last90')} options={[{ value: 'open', label: 'Por resolver' }, { value: 'last90', label: 'Últimos 90 dias' }]} />}
          columns={[
            { key: 'occurredOn', header: 'Data', render: (d) => fmtDate(d.occurredOn) },
            { key: 'orderNumber', header: 'Encomenda' }, { key: 'supplierName', header: 'Fornecedor' }, { key: 'productName', header: 'Artigo' },
            { key: 'typeLabel', header: 'Tipo' },
            { key: 'quantity', header: 'Quantidade', align: 'right', render: (d) => fmtNumber(d.quantity) },
            { key: 'amount', header: 'Valor (MT)', align: 'right', render: (d) => fmtMoney(d.amount) },
            { key: 'notes', header: 'Notas' },
            { key: 'resolved', header: 'Estado', render: (d) => <Badge tone={d.resolved ? 'green' : 'amber'}>{d.resolved ? 'Resolvida' : 'Por resolver'}</Badge> },
            { key: 'resolutionNotes', header: 'Resolução' },
            { key: 'a', header: '', sortable: false, render: (d) => !d.resolved && <Button size="xs" variant="success" icon={<HiOutlineCheck />} onClick={() => { setNotes(''); setResolving(d); }}>Resolver</Button> },
          ]} />
      ) : (
        <DataTable<SupplierReturnDTO> rows={returns.data} loading={returns.isLoading} columns={[
          { key: 'returnNumber', header: 'Nº DF' }, { key: 'returnDate', header: 'Data', render: (r) => fmtDate(r.returnDate) },
          { key: 'purchaseNumber', header: 'Compra' }, { key: 'supplierName', header: 'Fornecedor' },
          { key: 'netAmount', header: 'Sem IVA (MT)', align: 'right', render: (r) => fmtMoney(r.netAmount) },
          { key: 'taxAmount', header: 'IVA (MT)', align: 'right', render: (r) => fmtMoney(r.taxAmount) },
          { key: 'totalAmount', header: 'Total (MT)', align: 'right', render: (r) => fmtMoney(r.totalAmount) },
          { key: 'reason', header: 'Motivo' },
        ]} />
      )}
      <Modal open={!!resolving} onClose={() => setResolving(null)} title="Resolver Divergência" size="sm"
        footer={<><Button variant="outline" onClick={() => setResolving(null)}>Cancelar</Button><Button variant="success" loading={resolve.isPending} onClick={() => resolve.mutate()}>Marcar como Resolvida</Button></>}>
        <p className="mb-2 text-sm text-muted">{resolving?.productName} · {resolving?.typeLabel} · encomenda {resolving?.orderNumber}</p>
        <Textarea label="Como foi resolvida" required value={notes} onChange={(e) => setNotes(e.target.value)} />
      </Modal>
    </>
  );
}

/* ───────────── Conta Corrente & Reconciliação ───────────── */

interface StmtRow extends SupplierStatementLineDTO { key: number }

export function StatementTab() {
  const suppliers = useSuppliers();
  const [supplierId, setSupplierId] = useState<number | null>(null);
  const [start, setStart] = useState(`${today().slice(0, 4)}-01-01`);
  const [end, setEnd] = useState(today());
  const [bu, setBu] = useState('');
  const sid = supplierId ?? suppliers.data?.[0]?.id ?? null;
  const q = useApi(['purchases', 'statement', sid, start, end], () => purchasesSupportApi.getSupplierStatement(sid!, start || undefined, end || undefined), { enabled: sid != null });
  const s = q.data;
  const bus = [...new Set((s?.lines ?? []).map((l) => l.businessUnitName).filter((x): x is string => !!x))].sort();
  const rows: StmtRow[] = s ? [
    { key: -1, date: s.startDate, documentType: 'TRANS', documentNumber: 'SALDO-ANT', description: 'Saldo Anterior a Pagar', reference: '-', debit: 0, credit: 0, runningBalance: s.openingBalance },
    ...(s.lines ?? []).filter((l) => !bu || l.businessUnitName === bu).map((l, i) => ({ ...l, key: i })),
  ] : [];
  const pdf = async () => {
    if (!sid) { toast.error('Seleccione um fornecedor para gerar o extrato.'); return; }
    try { await openBlob(purchasesSupportApi.getSupplierStatementPdf(sid, start || undefined, end || undefined)); } catch (e) { toast.error((e as Error).message); }
  };
  return (
    <>
      <Card className="mb-4" bodyClassName="grid items-end gap-3 sm:grid-cols-2 xl:grid-cols-[minmax(0,2fr)_repeat(3,minmax(0,1fr))_auto]">
        <Select label="Fornecedor" value={sid ?? ''} onChange={(e) => setSupplierId(Number(e.target.value))}
          options={(suppliers.data ?? []).map((x) => ({ value: x.id!, label: `${x.name}${x.taxId ? ` (NUIT/NIF: ${x.taxId})` : ''}` }))} />
        <Select label="Negócio" value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={bus.map((b) => ({ value: b, label: b }))} />
        <Input label="Início" type="date" value={start} onChange={(e) => setStart(e.target.value)} />
        <Input label="Fim" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
        <Button icon={<HiOutlineDocumentArrowDown />} onClick={pdf}>Imprimir Extrato (PDF)</Button>
      </Card>
      <KpiGrid>
        <KpiCard label="Saldo Anterior a Pagar" value={fmtMoney(s?.openingBalance ?? 0)} hint="Posição inicial" tone="blue" />
        <KpiCard label="Total Compras (+)" value={fmtMoney(s?.totalCredits ?? 0)} hint="Compras do período" tone="amber" />
        <KpiCard label="Total Pagamentos (-)" value={fmtMoney(s?.totalDebits ?? 0)} hint="Pagamentos efectuados" tone="green" />
        <KpiCard label="Saldo em Dívida a Pagar" value={fmtMoney(s?.closingBalance ?? 0)} hint="Posição actual" tone="red" />
      </KpiGrid>
      <DataTable<StmtRow> rows={rows} loading={q.isLoading} rowKey={(r) => r.key} pageSize={50} columns={[
        { key: 'date', header: 'Data', render: (l) => fmtDate(l.date) }, { key: 'documentType', header: 'Tipo', wideOnly: true },
        { key: 'businessUnitName', header: 'Negócio', value: (l) => l.businessUnitName ?? '-' }, { key: 'documentNumber', header: 'Nº Documento' },
        { key: 'description', header: 'Descrição' }, { key: 'reference', header: 'Referência', wideOnly: true },
        { key: 'debit', header: 'Pagamentos (-)', align: 'right', render: (l) => fmtMoney(l.debit) },
        { key: 'credit', header: 'Compras (+)', align: 'right', render: (l) => fmtMoney(l.credit) },
        { key: 'runningBalance', header: 'Saldo a Pagar', align: 'right', render: (l) => <b>{fmtMoney(l.runningBalance)}</b> },
      ]} />
    </>
  );
}
