/**
 * Secções das fichas de detalhes dos documentos (WEB_UI_CONSISTENCY_SPEC §8): artigos e totais de faturas, notas,
 * cotações, encomendas a fornecedor e transferências. Cada função recebe a linha da tabela e devolve o que a ficha
 * genérica do DataTable não sabe mostrar — uma só forma para todos os documentos.
 */
import type { ReactNode } from 'react';
import { DetailSection, DetailTotals, DocumentLines } from '@/components/ui';
import { fmtDate, fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import type {
  CreditNoteDTO, DebitNoteDTO, InvoiceDTO, PurchaseDTO, PurchaseOrderDTO, QuotationDTO, StockTransferDTO,
} from '@/contracts/generated';

const pct = (rate?: number | null) => (rate ? `${fmtNumber(rate > 1 ? rate : rate * 100)}%` : null);
const disc = (d?: number | null) => (d ? `${fmtNumber(d)}%` : null);

function Doc({ lines, totals, extra }: { lines: ReactNode; totals?: Array<[ReactNode, ReactNode, boolean?]>; extra?: ReactNode }) {
  return <div className="space-y-4">{lines}{totals && <DetailTotals rows={totals} />}{extra}</div>;
}

export function invoiceDetails(i: InvoiceDTO): ReactNode {
  const balance = (i.totalAmount ?? 0) - (i.amountPaid ?? 0);
  return <Doc
    lines={<DocumentLines lines={(i.lines ?? []).map((l) => ({ code: l.sku, product: l.productName, quantity: fmtNumber(l.quantity), unitPrice: fmtMoney(l.unitPrice), discount: disc(l.discountPercentage), tax: pct(l.taxRate), total: fmtMoney(l.lineTotal) }))} />}
    totals={[['Subtotal', fmtMoney(i.totalBeforeTax)], ['IVA', fmtMoney(i.taxAmount)], ['Ajuste de notas', i.noteAdjustment ? fmtMoney(i.noteAdjustment) : null],
      ['Total', fmtMoney(i.totalAmount), true], ['Pago', fmtMoney(i.amountPaid)], ['Saldo em dívida', balance > 0.005 ? fmtMoney(balance) : null, true]]}
    extra={i.rejectionReason && <DetailSection title="Motivo da rejeição"><p className="text-sm">{i.rejectionReason}</p></DetailSection>} />;
}

export function creditNoteDetails(n: CreditNoteDTO): ReactNode {
  return <Doc
    lines={<DocumentLines lines={(n.lines ?? []).map((l) => ({ code: l.productSku, product: l.productName, quantity: fmtNumber(l.quantity), unitPrice: fmtMoney(l.unitPrice), tax: pct(l.taxRate), total: fmtMoney(l.lineTotal) }))} />}
    totals={[['Subtotal', fmtMoney(n.totalBeforeTax)], ['IVA', fmtMoney(n.taxAmount)], ['Total a creditar', fmtMoney(n.totalAmount), true]]}
    extra={<NoteAudit description={n.description} approvedBy={n.approvedBy} approvedAt={n.approvedAt} rejection={n.rejectionReason} />} />;
}

export function debitNoteDetails(n: DebitNoteDTO): ReactNode {
  return <Doc
    lines={<DocumentLines title="Linhas" lines={(n.lines ?? []).map((l) => ({ product: l.description, quantity: '1', unitPrice: fmtMoney(l.amount), tax: pct(l.taxRate), total: fmtMoney(l.lineTotal) }))} />}
    totals={[['Subtotal', fmtMoney(n.totalBeforeTax)], ['IVA', fmtMoney(n.taxAmount)], ['Total a debitar', fmtMoney(n.totalAmount), true]]}
    extra={<NoteAudit description={n.description} approvedBy={n.approvedBy} approvedAt={n.approvedAt} rejection={n.rejectionReason} />} />;
}

function NoteAudit({ description, approvedBy, approvedAt, rejection }: { description?: string | null; approvedBy?: string | null; approvedAt?: string | null; rejection?: string | null }) {
  const parts = [description && `Descrição: ${description}`, approvedBy && `Aprovada por ${approvedBy}${approvedAt ? ` em ${fmtDateTime(approvedAt)}` : ''}`, rejection && `Motivo da rejeição: ${rejection}`].filter(Boolean);
  return parts.length ? <DetailSection title="Registo"><ul className="space-y-1 text-sm">{parts.map((p) => <li key={p as string}>{p}</li>)}</ul></DetailSection> : null;
}

export function quotationDetails(q: QuotationDTO): ReactNode {
  const terms = [q.paymentTerms && `Pagamento: ${q.paymentTerms}`, q.deliveryTerms && `Entrega: ${q.deliveryTerms}${q.deliveryDays != null ? ` (${q.deliveryDays} dias)` : ''}`,
    q.sentAt && `Enviada em ${fmtDateTime(q.sentAt)}`, q.decidedAt && `Decidida em ${fmtDateTime(q.decidedAt)}${q.decidedBy ? ` por ${q.decidedBy}` : ''}`,
    q.rejectionReason && `Motivo da recusa: ${q.rejectionReason}`, q.notes && `Observações: ${q.notes}`].filter(Boolean);
  return <Doc
    lines={<DocumentLines lines={(q.lines ?? []).map((l) => ({ code: l.productSku, product: l.productName, quantity: fmtNumber(l.quantity), unitPrice: fmtMoney(l.unitPrice), discount: disc(l.discountPercentage), tax: pct(l.taxRate), total: fmtMoney(l.lineTotal) }))} />}
    totals={[['Subtotal', fmtMoney(q.totalBeforeTax)], ['IVA', fmtMoney(q.taxAmount)], ['Total', fmtMoney(q.totalAmount), true]]}
    extra={terms.length > 0 && <DetailSection title="Condições e histórico"><ul className="space-y-1 text-sm">{terms.map((t) => <li key={t as string}>{t}</li>)}</ul></DetailSection>} />;
}

export function purchaseOrderDetails(o: PurchaseOrderDTO): ReactNode {
  return <Doc
    lines={<DocumentLines lines={(o.lines ?? []).map((l) => ({ code: l.productSku, product: l.productName,
      quantity: `${fmtNumber(l.quantity)}${l.receivedQuantity != null ? ` (recebido ${fmtNumber(l.receivedQuantity)})` : ''}`,
      unitPrice: fmtMoney(l.unitPrice), tax: pct(l.taxRate), total: fmtMoney(l.lineTotal) }))} />}
    totals={[['IVA', fmtMoney(o.taxAmount)], ['Total', fmtMoney(o.totalAmount), true]]}
    extra={(o.notes || o.receivedAt || o.expectedDate) && <DetailSection title="Registo"><ul className="space-y-1 text-sm">
      {o.expectedDate && <li>Entrega prevista: {fmtDate(o.expectedDate)}</li>}
      {o.receivedAt && <li>Recebida em {fmtDateTime(o.receivedAt)}</li>}
      {o.notes && <li>Observações: {o.notes}</li>}
    </ul></DetailSection>} />;
}

export function transferDetails(t: StockTransferDTO): ReactNode {
  const total = (t.lines ?? []).reduce((a, l) => a + (l.quantity ?? 0) * (l.unitPrice ?? 0), 0);
  const log = [t.approvedBy && `Aprovada por ${t.approvedBy}${t.approvedAt ? ` em ${fmtDateTime(t.approvedAt)}` : ''}`,
    t.dispatchedAt && `Despachada em ${fmtDateTime(t.dispatchedAt)}`, t.receivedAt && `Recebida em ${fmtDateTime(t.receivedAt)}${t.receivedBy ? ` por ${t.receivedBy}` : ''}`,
    t.receiptNotes && `Notas da recepção: ${t.receiptNotes}`, t.rejectionReason && `Motivo da rejeição: ${t.rejectionReason}`, t.notes && `Observações: ${t.notes}`].filter(Boolean);
  return <Doc
    lines={<DocumentLines lines={(t.lines ?? []).map((l) => ({ code: l.productSku, product: l.productName,
      quantity: `${fmtNumber(l.quantity)}${l.receivedQuantity != null ? ` (recebido ${fmtNumber(l.receivedQuantity)})` : ''}`,
      unitPrice: l.unitPrice != null ? fmtMoney(l.unitPrice) : null, total: fmtMoney((l.quantity ?? 0) * (l.unitPrice ?? 0)) }))} />}
    totals={[['Valor movimentado', fmtMoney(total), true]]}
    extra={log.length > 0 && <DetailSection title="Registo"><ul className="space-y-1 text-sm">{log.map((x) => <li key={x as string}>{x}</li>)}</ul></DetailSection>} />;
}

export function purchaseDetails(p: PurchaseDTO): ReactNode {
  const balance = (p.totalAmount ?? 0) - (p.amountPaid ?? 0) - (p.returnedAmount ?? 0);
  return <Doc
    lines={<DocumentLines lines={(p.lines ?? []).map((l) => ({ code: l.sku, product: l.productName,
      quantity: `${fmtNumber(l.quantity)}${l.returnedQuantity ? ` (devolvido ${fmtNumber(l.returnedQuantity)})` : ''}`,
      unitPrice: fmtMoney(l.unitPrice), tax: pct(l.taxRate), total: fmtMoney(l.lineTotal) }))} />}
    totals={[['IVA', fmtMoney(p.taxAmount)], ['Total', fmtMoney(p.totalAmount), true], ['Pago', fmtMoney(p.amountPaid)],
      ['Devolvido', p.returnedAmount ? fmtMoney(p.returnedAmount) : null], ['Saldo a pagar', balance > 0.005 ? fmtMoney(balance) : null, true]]} />;
}
