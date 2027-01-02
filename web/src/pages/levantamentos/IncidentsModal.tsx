/**
 * Talões para Rever — equivalente a gui/sector/PickupIncidentsDialog.java (SA-C20 §3.4).
 * Talões provisórios recusados ao sincronizar: aceitar, cobrar a diferença noutra fatura do mesmo cliente ou anular,
 * sempre com nota. O servidor valida regras e perfis (ADMIN/MANAGER).
 */
import { useState } from 'react';
import { HiArrowPath } from 'react-icons/hi2';
import { Button, Card, DataTable, ErrorState, Modal, ReasonDialog, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { sectorPickupApi } from '@/api/modules/sectorPickup';
import { companyId } from '@/api/modules/sectorLookups';
import type {
  EligibleInvoiceDTO, PickupAccountSummaryDTO, PickupContingencyIncidentDTO, PickupContingencyIncidentLineDTO, PickupIncidentResolution,
} from '@/contracts/generated';
import { fmtDate, fmtDateTime, fmtNumber } from '@/lib/format';
import { PICKUP_KEY } from './keys';

interface InvoiceOption { invoiceId: number; label: string }

const LABELS: Record<PickupIncidentResolution, string> = { ACCEPTED: 'Aceitar', CHARGED_DIFFERENCE: 'Cobrar diferença', VOIDED: 'Anular' };
const SUBTITLES: Record<PickupIncidentResolution, string> = {
  ACCEPTED: 'Emite o talão LV na mesma conta, se o saldo actual chegar.',
  CHARGED_DIFFERENCE: 'Na conta original o que o saldo cobre; o resto na fatura escolhida.',
  VOIDED: 'Fecha sem talão. Indique porque o material não saiu ou como a perda é tratada.',
};

const sameClient = (a?: string | null, b?: string | null) => !!a && !!b && a.trim().toLowerCase() === b.trim().toLowerCase();

/** PickupIncidentsDialog.invoiceOptions */
function invoiceOptions(incident: PickupContingencyIncidentDTO, accounts: PickupAccountSummaryDTO[], eligible: EligibleInvoiceDTO[]): InvoiceOption[] {
  const out = new Map<number, InvoiceOption>();
  for (const a of accounts) {
    if (a.status !== 'OPEN' || a.id === incident.accountId || a.invoiceId == null) continue;
    if (!sameClient(incident.clientName, a.clientName) || a.invoiceNumber === incident.invoiceNumber) continue;
    if (!out.has(a.invoiceId)) out.set(a.invoiceId, { invoiceId: a.invoiceId, label: `${a.invoiceNumber ?? ''}${a.invoiceDate ? `  ·  ${fmtDate(a.invoiceDate)}` : ''}` });
  }
  for (const i of eligible) {
    if (i.invoiceId == null || !sameClient(incident.clientName, i.clientName) || i.invoiceNumber === incident.invoiceNumber) continue;
    if (!out.has(i.invoiceId)) out.set(i.invoiceId, { invoiceId: i.invoiceId, label: `${i.invoiceNumber ?? ''}${i.invoiceDate ? `  ·  ${fmtDate(i.invoiceDate)}` : ''}` });
  }
  return [...out.values()];
}

export function IncidentsModal({ onClose }: { onClose: () => void }) {
  const incidents = useApi([...PICKUP_KEY, 'incidents'], sectorPickupApi.reviewNeededIncidents);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [decision, setDecision] = useState<{ type: PickupIncidentResolution; invoiceId: number | null } | null>(null);
  const [choosing, setChoosing] = useState<{ options: InvoiceOption[]; invoiceId: number | null } | null>(null);
  const [warning, setWarning] = useState<string>();
  const [loadingOptions, setLoadingOptions] = useState(false);
  const selected = (incidents.data ?? []).find((i) => i.id === selectedId) ?? null;

  const resolve = useAction((v: { type: PickupIncidentResolution; note: string; invoiceId: number | null }) =>
    sectorPickupApi.resolveIncident(selected!.id!, { companyId: companyId(), decision: v.type, note: v.note, invoiceId: v.invoiceId }), {
    success: (r) => `Talão provisório ${r?.requestKey ?? ''}: ${r?.resolutionLabel ?? ''}${r?.resolutionSlips ? ` (${r.resolutionSlips})` : ''}.`,
    invalidate: [PICKUP_KEY], onSuccess: () => { setDecision(null); setWarning(undefined); },
  });

  const decide = async (type: PickupIncidentResolution) => {
    if (!selected) return;
    if (type !== 'CHARGED_DIFFERENCE') return setDecision({ type, invoiceId: null });
    setLoadingOptions(true);
    try {
      const [accounts, eligible] = await Promise.all([sectorPickupApi.accounts(), sectorPickupApi.eligibleInvoices(selected.clientName)]);
      const options = invoiceOptions(selected, accounts ?? [], eligible ?? []);
      if (!options.length) {
        setWarning(`O cliente ${selected.clientName ?? ''} não tem outra fatura emitida. Emita primeiro a fatura do material em excesso pelo circuito normal.`);
        return;
      }
      setChoosing({ options, invoiceId: options[0].invoiceId });
    } catch (e) {
      setWarning(`Não foi possível procurar as faturas do cliente: ${(e as Error).message}`);
    } finally {
      setLoadingOptions(false);
    }
  };

  const columns: Column<PickupContingencyIncidentDTO>[] = [
    { key: 'requestKey', header: 'Chave' },
    { key: 'offlineIssuedAt', header: 'Emitido sem ligação', render: (i) => fmtDateTime(i.offlineIssuedAt) },
    { key: 'clientName', header: 'Cliente' },
    { key: 'invoiceNumber', header: 'Fatura' },
    { key: 'offlineIssuedBy', header: 'Emitido por' },
    { key: 'statusLabel', header: 'Estado' },
    { key: 'reason', header: 'Motivo', className: 'max-w-xs truncate' },
  ];
  const lineCols: Column<PickupContingencyIncidentLineDTO>[] = [
    { key: 'productSku', header: 'Código' },
    { key: 'productName', header: 'Artigo' },
    { key: 'unitCode', header: 'Unid.', render: (l) => (l.unitCode ?? '').toLowerCase() },
    { key: 'quantity', header: 'Quantidade', align: 'right', render: (l) => fmtNumber(l.quantity) },
  ];

  return (
    <Modal open onClose={onClose} title="Talões para Rever" size="xl" footer={<Button onClick={onClose}>Fechar</Button>}>
      <div className="space-y-3">
        <p className="text-xs text-muted">Talões provisórios recusados ao sincronizar</p>
        {warning && <p className="rounded-lg bg-amber-50 p-2 text-sm text-amber-800 dark:bg-amber-900/30 dark:text-amber-200">{warning}</p>}
        {incidents.error ? <ErrorState error={incidents.error} onRetry={() => incidents.refetch()} /> : (
          <DataTable columns={columns} rows={incidents.data} loading={incidents.isLoading} search={false} pageSize={8}
            onRowClick={(i) => setSelectedId(i.id ?? null)} selectedKey={selectedId}
            toolbar={<Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => incidents.refetch()} aria-label="Actualizar" />} />
        )}
        <Card title="Detalhe do talão">
          {/* Decisions, always with their name: in the card header a phone showed three coloured buttons with only an icon. */}
          <div className="mb-3 flex flex-wrap gap-2">
            <Button size="sm" variant="success" disabled={!selected} title="Emite o talão LV agora na mesma conta, se o saldo actual chegar" onClick={() => decide('ACCEPTED')}>Aceitar</Button>
            <Button size="sm" disabled={!selected} loading={loadingOptions} title="O excesso fica na conta de outra fatura emitida do mesmo cliente" onClick={() => decide('CHARGED_DIFFERENCE')}>Cobrar Diferença</Button>
            <Button size="sm" variant="danger" disabled={!selected} title="Fecha sem talão: o material não saiu, ou a perda é tratada à parte" onClick={() => decide('VOIDED')}>Anular</Button>
          </div>
          {selected ? (
            <div className="space-y-2 text-sm">
              <p>
                Levantado por <b>{selected.collectorName ?? '—'}</b>
                {selected.collectorDocument ? `  ·  documento ${selected.collectorDocument}` : ''}
                {selected.vehiclePlate ? `  ·  viatura ${selected.vehiclePlate}` : ''}
                <br />Motivo da recusa: {selected.reason ?? '—'}
                {selected.notes ? <><br />Notas: {selected.notes}</> : null}
              </p>
              <DataTable columns={lineCols} rows={selected.lines} search={false} rowKey={(l, i) => l.invoiceLineId ?? i} dense />
            </div>
          ) : <p className="text-sm text-muted">Escolha um talão da lista para ver o que saiu e decidir.</p>}
        </Card>
      </div>

      <Modal open={!!choosing} onClose={() => setChoosing(null)} title="Cobrar Diferença" size="sm"
        footer={<><Button variant="outline" onClick={() => setChoosing(null)}>Cancelar</Button>
          <Button onClick={() => { if (choosing) { setDecision({ type: 'CHARGED_DIFFERENCE', invoiceId: choosing.invoiceId }); setChoosing(null); } }}>Escolher</Button></>}>
        <p className="mb-2 text-xs text-muted">Fatura de {selected?.clientName ?? ''} que cobre o material em excesso</p>
        <Select label="Fatura emitida do mesmo cliente" value={choosing?.invoiceId ?? ''}
          onChange={(e) => choosing && setChoosing({ ...choosing, invoiceId: Number(e.target.value) })}
          options={(choosing?.options ?? []).map((o) => ({ value: o.invoiceId, label: o.label }))} />
      </Modal>
      <ReasonDialog open={!!decision} onClose={() => setDecision(null)} loading={resolve.isPending}
        title={decision ? `${LABELS[decision.type]} · ${selected?.requestKey ?? ''} — ${SUBTITLES[decision.type]}` : ''}
        label="Nota / motivo da decisão" confirmLabel="Confirmar"
        onConfirm={(note) => decision && resolve.mutate({ type: decision.type, note, invoiceId: decision.invoiceId })} />
    </Modal>
  );
}
