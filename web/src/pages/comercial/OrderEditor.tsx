/**
 * Editor de encomendas (CommercialOrderHeaderForm + CommercialOrderEditorActions + CommercialOrderSubmission + CommercialOrderCreditPolicy).
 * Ecrã inteiro que substitui a lista, como o DocumentEditorHost do desktop.
 */
import { useEffect, useState } from 'react';
import { HiOutlineArrowLeft, HiOutlineInformationCircle, HiOutlineExclamationTriangle } from 'react-icons/hi2';
import { Button, Card, FormGrid, Input, Select, ConfirmDialog } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { comercialOrdersApi } from '@/api/modules/comercialOrders';
import { activeCompanyId, comercialCoreApi } from '@/api/modules/comercialCore';
import { fmtMoney } from '@/lib/format';
import type { CreateOrderRequest, OrderDTO, OrderKind, UpdateOrderRequest } from '@/contracts/generated';
import {
  LineItemsEditor, blankToNull, clientOptions, effectiveClientId, newLine, openPdf, toInvoiceLines, validateLines,
  type CommercialLookups, type DraftLine,
} from './shared';
import { OrderProjectField, useOrderProject } from './OrderProjectField';

export const ORDER_KIND_LABELS: Record<OrderKind, string> = {
  FORMAL_ORDER: 'Encomenda (A4)', PICKING_REQUEST: 'Pedido de separação', INTERNAL_REPLENISHMENT: 'Reposição interna',
};
const kindHint = (k: OrderKind) => (k !== 'FORMAL_ORDER'
  ? 'Reserva stock e imprime talão para o armazém separar. Não passa por aprovação.'
  : 'Documento A4 igual à fatura. Passa por aprovação antes de poder ser faturada.');
const BASE_TERMS = ['Pronto Pagamento', '15 dias', '30 dias', '45 dias', '60 dias', '90 dias'];

export function isAmendableInSeparation(s?: string | null) { return !!s && ['IN_SEPARATION', 'SEPARATED'].includes(s.toUpperCase()); }
export function isEditableOrderStatus(s?: string | null) { return !!s && ['PENDING_APPROVAL', 'PENDING', 'AWAITING_SEPARATION'].includes(s.toUpperCase()); }

export function OrderEditor({ lookups, editing, onClose }: { lookups: CommercialLookups; editing: OrderDTO | null; onClose: () => void }) {
  const { clients, products, warehouses } = lookups;
  const [clientId, setClientId] = useState<string>(editing?.clientId ? String(editing.clientId) : '');
  const [walkIn, setWalkIn] = useState(editing?.walkInName ?? '');
  const [terms, setTerms] = useState(editing?.paymentTerms || 'Pronto Pagamento');
  const [termOptions, setTermOptions] = useState<string[]>(() => (editing?.paymentTerms && !BASE_TERMS.includes(editing.paymentTerms) ? [...BASE_TERMS, editing.paymentTerms] : BASE_TERMS));
  const [termsEnabled, setTermsEnabled] = useState(false);
  const [creditWarning, setCreditWarning] = useState<string | null>(null);
  const [warehouseId, setWarehouseId] = useState<string>(editing?.warehouseId ? String(editing.warehouseId) : String(warehouses[0]?.id ?? ''));
  const [destId, setDestId] = useState<string>(editing?.destinationWarehouseId ? String(editing.destinationWarehouseId) : '');
  const managesDiscounts = useCanChangeRecords();
  const [kind, setKind] = useState<OrderKind>(editing?.kind ?? 'PICKING_REQUEST');
  const [notes, setNotes] = useState(editing?.notes ?? '');
  const [deliveryDays, setDeliveryDays] = useState('');
  const [deliveryTerms, setDeliveryTerms] = useState(editing?.deliveryTerms ?? '');
  const [lines, setLines] = useState<DraftLine[]>(() => (editing?.lines ?? []).map((l) => newLine({
    productId: l.productId ?? null, quantity: String(l.quantity ?? 1), discountPercentage: String(l.discountPercentage ?? 0),
    serialNumber: l.serialNumber ?? '', batchNumber: l.batchNumber ?? null, fixedUnitPrice: l.unitPrice ?? null, taxRate: l.taxRate ?? null,
  })));
  const [dirty, setDirty] = useState(false);
  const [confirmLeave, setConfirmLeave] = useState(false);
  const [adjustFor, setAdjustFor] = useState<OrderDTO | null>(null);
  const project = useOrderProject(editing?.id);

  // CommercialOrderCreditPolicy.handleClientChanged
  useEffect(() => {
    let cancelled = false;
    const client = clients.find((c) => String(c.id) === clientId);
    if (!client) { setTermsEnabled(false); setTerms((t) => (editing ? t : 'Pronto Pagamento')); setCreditWarning(null); return; }
    if (client.creditLimit != null && client.creditLimit === 0) {
      setTermsEnabled(false); setTerms('Pronto Pagamento');
      setCreditWarning('Cliente sem autorização para crédito (limite zero) — encomenda limitada a Pronto Pagamento.');
      return;
    }
    comercialCoreApi.getClientCreditEligibility(client.id!).then((e) => {
      if (cancelled) return;
      if (!e.creditAllowed || e.problematic) {
        setTermsEnabled(false); setTerms('Pronto Pagamento');
        setCreditWarning(`Restrição de Crédito: ${e.restrictionReason ?? 'Risco de crédito'} — Encomenda limitada a Pronto Pagamento.`);
      } else {
        setTermsEnabled(true); setCreditWarning(null);
        if (!editing) {
          if (e.defaultPaymentTermsDays > 0) {
            const opt = `${e.defaultPaymentTermsDays} dias`;
            setTermOptions((o) => (o.includes(opt) ? o : [...o, opt]));
            setTerms(opt);
          } else setTerms('Pronto Pagamento');
        }
      }
    }).catch(() => { /* falha suave como no desktop */ });
    return () => { cancelled = true; };
  }, [clientId, clients, editing]);

  const touch = <T,>(fn: (v: T) => void) => (v: T) => { fn(v); setDirty(true); };

  const save = useAction(async () => {
    const err = validateLines(lines, products, 'à encomenda');
    if (err) throw new Error(err);
    if (!warehouseId) throw new Error('Seleccione o armazém.');
    const cid = effectiveClientId(clients, clientId ? Number(clientId) : null);
    const invLines = toInvoiceLines(lines, products);
    const requiresDest = kind === 'INTERNAL_REPLENISHMENT';
    let dest: number | null = null;
    if (requiresDest) {
      if (!destId) throw new Error('Seleccione o armazém de destino: uma reposição interna tem de dizer para que loja vai a mercadoria.');
      if (destId === warehouseId) throw new Error('O armazém de destino tem de ser diferente do de origem.');
      dest = Number(destId);
    }
    let days: number | null = null;
    if (deliveryDays.trim()) {
      days = Number(deliveryDays);
      if (!Number.isInteger(days) || days <= 0) throw new Error('O prazo de entrega tem de ser de pelo menos um dia.');
    }
    if (editing) {
      const req: UpdateOrderRequest = {
        version: editing.version, clientId: cid, walkInName: blankToNull(walkIn), warehouseId: Number(warehouseId),
        destinationWarehouseId: dest, lines: invLines, notes: blankToNull(notes), paymentTerms: terms.trim() || null,
      };
      const updated = await comercialOrdersApi.updateOrder(editing.id!, req);
      return { order: updated, msg: `Encomenda ${updated.orderNumber} actualizada.${await project.attach(updated.id)}` };
    }
    const req: CreateOrderRequest = requiresDest
      ? { clientId: null, walkInName: null, companyId: activeCompanyId(), warehouseId: Number(warehouseId), lines: invLines,
          kind: 'INTERNAL_REPLENISHMENT', paymentTerms: null, deliveryTerms: null, deliveryDays: null, destinationWarehouseId: dest, notes: null }
      : { clientId: cid, walkInName: blankToNull(walkIn), companyId: activeCompanyId(), warehouseId: Number(warehouseId), lines: invLines,
          kind, paymentTerms: terms.trim() || 'Pronto Pagamento', deliveryTerms: blankToNull(deliveryTerms), deliveryDays: days,
          destinationWarehouseId: null, notes: blankToNull(notes) };
    if (kind === 'FORMAL_ORDER') {
      const o = await comercialOrdersApi.createOrder(req);
      return { order: o, msg: `Encomenda ${o.orderNumber} criada. Submetida a aprovação (${fmtMoney(o.totalAmount)}).${await project.attach(o.id)}` };
    }
    if (kind === 'INTERNAL_REPLENISHMENT') {
      const o = await comercialOrdersApi.createOrder(req);
      return { order: o, msg: `Encomenda ${o.orderNumber} criada. Pronta para conversão em transferência entre armazéns.` };
    }
    const o = await comercialOrdersApi.submitFulfillmentOrder(req, crypto.randomUUID());
    return { order: o, msg: `Encomenda ${o.orderNumber} criada. Enviado para separação e stock reservado (${fmtMoney(o.totalAmount)}).${await project.attach(o.id)}` };
  }, {
    success: (r) => r.msg,
    invalidate: [['comercial', 'orders'], ['sector', 'projects']],
    onSuccess: (r) => {
      const wasWithWarehouse = editing && isAmendableInSeparation(editing.status);
      if (wasWithWarehouse && r.order.status === 'IN_SEPARATION') setAdjustFor(r.order);
      else onClose();
    },
  });

  const amending = editing && isAmendableInSeparation(editing.status);
  const replenishment = kind === 'INTERNAL_REPLENISHMENT';
  const whOpts = warehouses.map((w) => ({ value: String(w.id), label: w.name ?? '' }));

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Button variant="ghost" icon={<HiOutlineArrowLeft />} onClick={() => (dirty ? setConfirmLeave(true) : onClose())}>Voltar</Button>
          <h2 className="text-lg font-semibold">{editing ? `Editar Encomenda ${editing.orderNumber}` : 'Nova Encomenda'}</h2>
        </div>
        <Button loading={save.isPending} onClick={() => save.mutate()}>{editing ? 'Guardar alterações' : 'Guardar encomenda'}</Button>
      </div>
      {amending && (
        <div className="flex gap-2 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
          <HiOutlineExclamationTriangle className="mt-0.5 shrink-0" />
          Esta encomenda está em "{editing?.statusLabel}". Pode acrescentar ou reduzir artigos; ao guardar volta a "Em separação" e sai uma folha de ajuste só com o que mudou. O armazém não pode ser trocado.
        </div>
      )}
      <Card>
        <FormGrid>
          <Select label="Tipo de encomenda" value={kind} disabled={!!editing}
            options={(Object.keys(ORDER_KIND_LABELS) as OrderKind[]).map((k) => ({ value: k, label: ORDER_KIND_LABELS[k] }))}
            onChange={(e) => touch(setKind)(e.target.value as OrderKind)} />
          <Select label="Armazém" value={warehouseId} disabled={!!amending} options={whOpts} placeholder="Seleccionar…" onChange={(e) => touch(setWarehouseId)(e.target.value)} />
          {replenishment
            ? <Select label="Armazém de destino" value={destId} options={whOpts} placeholder="Seleccionar…" onChange={(e) => touch(setDestId)(e.target.value)} />
            : <Select label="Modalidade de pagamento" value={terms} disabled={!termsEnabled} options={termOptions.map((t) => ({ value: t, label: t }))} onChange={(e) => touch(setTerms)(e.target.value)} />}
          {!replenishment && <>
            <Select label="Cliente" value={clientId} options={clientOptions(clients)} onChange={(e) => { touch(setClientId)(e.target.value); project.setProjectId(''); if (e.target.value) setWalkIn(''); }} />
            {project.enabled && <OrderProjectField clientId={effectiveClientId(clients, clientId ? Number(clientId) : null)}
              value={project.projectId} onChange={touch(project.setProjectId)} />}
            <Input label="Comprador (se Consumidor Final)" placeholder="Nome do comprador..." value={walkIn} disabled={!!clientId} onChange={(e) => touch(setWalkIn)(e.target.value)} />
            <Input label="Observações" value={notes} maxLength={1000} onChange={(e) => touch(setNotes)(e.target.value)} />
            {!editing && <Input label="Entregar em (dias)" type="number" min={1} max={365} placeholder="ex.: 3" value={deliveryDays} onChange={(e) => touch(setDeliveryDays)(e.target.value)} />}
            {!editing && <Input label="Condições de entrega" placeholder="ex.: entrega na obra, descarga pelo cliente" value={deliveryTerms} onChange={(e) => touch(setDeliveryTerms)(e.target.value)} containerClassName="field-full" />}
          </>}
        </FormGrid>
        <div className="mt-3 flex flex-wrap gap-4 text-xs">
          <span className="flex items-center gap-1 text-muted"><HiOutlineInformationCircle /> {kindHint(kind)}</span>
          {creditWarning && !replenishment && <span className="flex items-center gap-1 text-amber-600"><HiOutlineExclamationTriangle /> {creditWarning}</span>}
        </div>
      </Card>
      <LineItemsEditor title="Itens da Encomenda" lines={lines} onChange={touch(setLines)} products={products} showWeights discountLocked={!managesDiscounts} />

      <ConfirmDialog open={confirmLeave} onClose={() => setConfirmLeave(false)} title="Descartar alterações?"
        message="Há alterações por guardar nesta encomenda. Sair sem guardar?" confirmLabel="Sair sem guardar" onConfirm={onClose} />
      <ConfirmDialog open={!!adjustFor} tone="primary" title="Folha de ajuste de separação" confirmLabel="Imprimir folha"
        message={`A encomenda ${adjustFor?.orderNumber} voltou a "Em separação". Imprimir agora a folha de ajuste com os artigos a separar e a devolver à prateleira?`}
        onClose={() => { setAdjustFor(null); onClose(); }}
        onConfirm={() => { if (adjustFor?.id) void openPdf(comercialOrdersApi.printSeparationAdjustment(adjustFor.id)); setAdjustFor(null); onClose(); }} />
    </div>
  );
}
