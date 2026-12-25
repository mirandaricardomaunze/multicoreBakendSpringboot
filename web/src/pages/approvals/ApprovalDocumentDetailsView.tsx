/** Detalhe do documento no dossiê de aprovação — ApprovalDocumentDetailsView do desktop. */
import { HiOutlineDocumentText } from 'react-icons/hi2';
import { Button, Card, DataTable, ErrorState, Loading, type Column } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { approvalsApi } from '@/api/modules/approvals';
import type { ApprovalRequestDTO, InvoiceLineDTO, OrderLineDTO, StockTransferLineDTO } from '@/contracts/generated';
import { fmtMoney, fmtNumber } from '@/lib/format';
import { useSensitivePrint } from './SensitivePrint';

export function ApprovalDocumentDetailsView({ request }: { request: ApprovalRequestDTO }) {
  const type = (request.documentType ?? '').toUpperCase();
  if ((type === 'STOCK_TRANSFER' || type === 'TRANSFER') && request.documentId != null) return <TransferDetails id={request.documentId} />;
  if (type === 'ORDER' && request.documentId != null) return <OrderDetails id={request.documentId} />;
  if (type === 'INVOICE' && request.documentId != null) return <InvoiceDetails id={request.documentId} description={request.description} />;
  return (
    <Card title="Especificações do Documento">
      <p className="whitespace-pre-wrap text-sm">{request.description || 'Sem detalhes adicionais.'}</p>
    </Card>
  );
}

function Meta({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <div className="text-xs font-semibold text-muted">{label}</div>
      <div className="text-sm font-medium">{value}</div>
    </div>
  );
}

function TransferDetails({ id }: { id: number }) {
  const q = useApi(['approvals', 'transfer', id], () => approvalsApi.getTransfer(id));
  const printer = useSensitivePrint();
  if (q.isLoading) return <Loading />;
  if (q.error || !q.data) return <ErrorState error={q.error ?? 'Erro ao carregar'} onRetry={() => q.refetch()} />;
  const t = q.data;
  const driver = t.driverName?.trim() ? t.driverName : t.responsible;
  const plate = t.vehiclePlate?.trim() ? ` (${t.vehiclePlate})` : '';
  const safe = (v?: number | null) => (v != null && v > 0 ? v : 1);
  const columns: Column<StockTransferLineDTO>[] = [
    { key: 'productName', header: 'Artigo / Produto', value: (l) => l.productName ?? `Artigo #${l.productId}` },
    { key: 'productSku', header: 'SKU / Código', value: (l) => l.productSku ?? '—' },
    { key: 'quantity', header: 'Quantidade', align: 'right', render: (l) => fmtNumber(l.quantity ?? 0) },
    { key: 'batchNumber', header: 'Lote Atribuído', value: (l) => l.batchNumber ?? 'Automático (FEFO)' },
    { key: 'volumes', header: 'Notas / Volumes', value: (l) => `${safe(l.packagesPerBox)} cx / ${safe(l.unitsPerPackage)} un` },
  ];
  return (
    <div className="space-y-3">
      <Card>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
          <Meta label="Armazém Origem" value={t.originWarehouseName ?? '—'} />
          <Meta label="Armazém Destino" value={t.destinationWarehouseName ?? '—'} />
          <Meta label="Motorista / Viatura" value={`${driver ?? 'Não especificado'}${plate}`} />
        </div>
      </Card>
      <Card title="Linhas da Guia de Transferência" bodyClassName="p-0"
        actions={<Button size="sm" variant="outline" icon={<HiOutlineDocumentText />} loading={printer.busy}
          onClick={() => printer.print({
            type: 'STOCK_TRANSFER', documentId: t.id!, label: `Guia de transferência ${t.transferNumber ?? ''}`,
            firstPrint: () => approvalsApi.renderTransfer(t.id!),
          })}>Ver Guia em PDF</Button>}>
        <DataTable columns={columns} rows={t.lines ?? []} search={false} dense />
      </Card>
      {printer.dialog}
    </div>
  );
}

function OrderDetails({ id }: { id: number }) {
  const q = useApi(['approvals', 'order', id], () => approvalsApi.getOrder(id));
  if (q.isLoading) return <Loading />;
  if (q.error || !q.data) return <ErrorState error={q.error ?? 'Erro ao carregar'} onRetry={() => q.refetch()} />;
  const o = q.data;
  const columns: Column<OrderLineDTO>[] = [
    { key: 'productName', header: 'Produto', value: (l) => l.productName ?? `Produto #${l.productId}` },
    { key: 'quantity', header: 'Qtd', align: 'right', render: (l) => fmtNumber(l.quantity ?? 0) },
    { key: 'unitPrice', header: 'Preço Unit.', align: 'right', render: (l) => fmtMoney(l.unitPrice) },
    { key: 'discountPercentage', header: 'Desconto', align: 'right', render: (l) => `${fmtNumber(l.discountPercentage ?? 0)}%` },
    { key: 'taxRate', header: 'Imposto', align: 'right', render: (l) => `${fmtNumber(l.taxRate ?? 0)}%` },
    { key: 'lineTotal', header: 'Total Linha', align: 'right', render: (l) => fmtMoney(l.lineTotal) },
  ];
  return (
    <div className="space-y-3">
      <Card>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
          <Meta label="Cliente" value={o.clientName ?? `Cliente #${o.clientId ?? ''}`} />
          <Meta label="Número Encomenda" value={o.orderNumber ?? `#${o.id}`} />
          <Meta label="Condição de Pagamento" value={o.paymentTerms ?? 'Pronto Pagamento'} />
        </div>
      </Card>
      <Card title="Itens da Encomenda" bodyClassName="p-0">
        <DataTable columns={columns} rows={o.lines ?? []} search={false} dense />
      </Card>
    </div>
  );
}

/** What the approver decides on: each line with its price and discount, and the reason the invoice was held. */
function InvoiceDetails({ id, description }: { id: number; description?: string | null }) {
  const q = useApi(['approvals', 'invoice', id], () => approvalsApi.getInvoice(id));
  if (q.isLoading) return <Loading />;
  if (q.error || !q.data) return <ErrorState error={q.error ?? 'Erro ao carregar'} onRetry={() => q.refetch()} />;
  const inv = q.data;
  const maxDiscount = Math.max(0, ...(inv.lines ?? []).map((l) => l.discountPercentage ?? 0));
  const columns: Column<InvoiceLineDTO>[] = [
    { key: 'productName', header: 'Artigo', value: (l) => l.productName ?? `Artigo #${l.productId}` },
    { key: 'quantity', header: 'Qtd', align: 'right', render: (l) => fmtNumber(l.quantity ?? 0) },
    { key: 'unitPrice', header: 'Preço Unit.', align: 'right', render: (l) => fmtMoney(l.unitPrice) },
    { key: 'discountPercentage', header: 'Desconto', align: 'right', render: (l) => `${fmtNumber(l.discountPercentage ?? 0)}%` },
    { key: 'taxRate', header: 'IVA', align: 'right', render: (l) => `${fmtNumber(l.taxRate ?? 0)}%` },
    { key: 'lineTotal', header: 'Total Linha', align: 'right', render: (l) => fmtMoney(l.lineTotal) },
  ];
  return (
    <div className="space-y-3">
      <Card>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-4">
          <Meta label="Cliente" value={inv.clientName ?? inv.customerName ?? 'Consumidor final'} />
          <Meta label="Fatura" value={inv.invoiceNumber ?? 'Por numerar (aguarda aprovação)'} />
          <Meta label="Total" value={fmtMoney(inv.totalAmount)} />
          <Meta label="Maior desconto" value={`${fmtNumber(maxDiscount)}%`} />
        </div>
        {description && <p className="mt-3 whitespace-pre-wrap text-sm text-muted">{description}</p>}
      </Card>
      <Card title="Linhas da fatura" bodyClassName="p-0">
        <DataTable columns={columns} rows={inv.lines ?? []} search={false} dense />
      </Card>
    </div>
  );
}
