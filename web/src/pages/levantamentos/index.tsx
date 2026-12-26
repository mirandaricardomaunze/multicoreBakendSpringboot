/**
 * Levantamentos — equivalente a gui/sector/PickupsPanel.java (SectorModules.addPickups) com IssuePickupDialog,
 * RegisterPickupAccountDialog, PendingYardStockDialog e PickupIncidentsDialog.
 * Faturas por levantar à esquerda; saldo por artigo e talões LV à direita. «Entregar Material» emite o talão LV.
 * A contingência sem ligação (talões provisórios guardados no computador) é exclusiva do desktop.
 */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiArrowPath, HiOutlineBuildingStorefront, HiOutlineCheckBadge, HiOutlineCube, HiOutlineDocumentText, HiOutlineExclamationTriangle,
  HiOutlineInboxArrowDown, HiOutlinePlus, HiOutlinePrinter, HiOutlineNoSymbol, HiOutlineTruck,
} from 'react-icons/hi2';
import {
  Badge, Button, Card, ConfirmDialog, DataTable, EmptyState, ErrorState, Input, KpiCard, KpiGrid, Loading, Modal, PageHeader,
  ReasonDialog, Select, Tabs, type Column, useRevealDetail,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { errorText, openBlob } from '@/api/http';
import { sectorPickupApi } from '@/api/modules/sectorPickup';
import { companyId, requestKey } from '@/api/modules/sectorLookups';
import { useSession } from '@/auth/session';
import type {
  IssuePickupRequest, MaterialPickupDTO, OpenPickupAccountRequest, PickupAccountDTO, PickupAccountSummaryDTO, PickupBalanceLineDTO,
  PendingPickupStockDTO,
} from '@/contracts/generated';
import { fmtDate, fmtDateTime, fmtInt, fmtMoney, fmtNumber } from '@/lib/format';
import { parseNum, sum } from '@/components/sector/shared';
import { SearchPicker } from '@/components/sector/SearchPicker';
import { IncidentsModal } from './IncidentsModal';
import { PICKUP_KEY } from './keys';

const STATES: Record<string, { label: string; tone: 'blue' | 'green' | 'red' | 'slate' }> = {
  OPEN: { label: 'Aberto', tone: 'blue' }, COMPLETED: { label: 'Concluído', tone: 'green' }, CANCELLED: { label: 'Cancelado', tone: 'red' },
};
const unit = (c: string | null | undefined) => (c ?? '').toLowerCase();
function deadlineText(a: PickupAccountSummaryDTO): string {
  if (!a.deadline) return 'Sem prazo';
  return `${a.overdue ? 'Prazo vencido ' : 'Até '}${fmtDate(a.deadline)}`;
}

async function printSlip(slip: MaterialPickupDTO) {
  try { await openBlob(sectorPickupApi.slipPdf(slip.id!)); } catch (e) { toast.error(`Não foi possível gerar o talão: ${errorText(e)}`); }
}

export default function LevantamentosPage() {
  const accounts = useApi([...PICKUP_KEY, 'accounts'], sectorPickupApi.accounts);
  const role = useSession((s) => s.companies.find((c) => c.id === s.activeCompanyId)?.role ?? null);
  const superAdmin = useSession((s) => s.superAdmin);
  const manager = superAdmin || role === 'ADMIN' || role === 'MANAGER';
  const incidents = useApi([...PICKUP_KEY, 'incidents'], sectorPickupApi.reviewNeededIncidents, { enabled: manager, retry: false });

  const [state, setState] = useState('OPEN');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const detailGrid = useRevealDetail(selectedId);
  const [registering, setRegistering] = useState(false);
  const [yardOpen, setYardOpen] = useState(false);
  const [reviewOpen, setReviewOpen] = useState(false);

  const all = accounts.data ?? [];
  const rows = all.filter((a) => !state || a.status === state);
  const busy = accounts.isLoading;
  const reviewCount = incidents.data?.length ?? 0;

  const columns: Column<PickupAccountSummaryDTO>[] = [
    { key: 'invoiceNumber', header: 'Fatura' },
    { key: 'invoiceDate', header: 'Data', render: (a) => fmtDate(a.invoiceDate) },
    { key: 'clientName', header: 'Cliente' },
    { key: 'pending', header: 'Por levantar', value: (a) => a.pendingLineCount, render: (a) => `${a.pendingLineCount} de ${a.lineCount} ${a.lineCount === 1 ? 'artigo' : 'artigos'}` },
    { key: 'deadline', header: 'Prazo', value: deadlineText, render: (a) => <span className={a.overdue ? 'font-semibold text-red-600' : ''}>{deadlineText(a)}</span> },
    { key: 'status', header: 'Estado', value: (a) => STATES[a.status ?? '']?.label ?? a.status, render: (a) => <Badge tone={STATES[a.status ?? '']?.tone ?? 'slate'}>{a.statusLabel ?? STATES[a.status ?? '']?.label ?? a.status}</Badge> },
  ];

  return (
    <>
      <PageHeader title="Levantamentos" icon={<HiOutlineInboxArrowDown />}
        subtitle="Material pago que o cliente levanta aos poucos. Cada entrega gera um talão LV para o portão." />
      <KpiGrid>
        <KpiCard label="Faturas por levantar" hint="Clientes com saldo" tone="blue" icon={<HiOutlineDocumentText />} value={busy ? '…' : fmtInt(all.filter((a) => a.status === 'OPEN').length)} />
        <KpiCard label="Prazo vencido" hint="Precisam de decisão" tone="red" icon={<HiOutlineExclamationTriangle />} value={busy ? '…' : fmtInt(all.filter((a) => a.overdue).length)} />
        <KpiCard label="Artigos por entregar" hint="Linhas com saldo" tone="amber" icon={<HiOutlineCube />} value={busy ? '…' : fmtInt(sum(all.filter((a) => a.status === 'OPEN'), (a) => a.pendingLineCount))} />
        <KpiCard label="Concluídas" hint="Tudo levantado" tone="green" icon={<HiOutlineCheckBadge />} value={busy ? '…' : fmtInt(all.filter((a) => a.status === 'COMPLETED').length)} />
      </KpiGrid>

      <div ref={detailGrid} className="grid gap-4 xl:grid-cols-[minmax(0,5fr)_minmax(0,6fr)]">
        <div>
          {accounts.error ? <ErrorState error={accounts.error} onRetry={() => accounts.refetch()} /> : (
            <DataTable columns={columns} rows={rows} loading={busy} searchPlaceholder="Fatura ou cliente…"
              onRowClick={(a) => setSelectedId(a.id ?? null)} selectedKey={selectedId}
              toolbar={<>
                <Select value={state} onChange={(e) => setState(e.target.value)} className="w-40"
                  options={[{ value: '', label: 'Todos os estados' }, { value: 'OPEN', label: 'Aberto' }, { value: 'COMPLETED', label: 'Concluído' }, { value: 'CANCELLED', label: 'Cancelado' }]} />
                <Button variant="outline" icon={<HiOutlineBuildingStorefront />} title="Material vendido que ainda está no estaleiro (ajuda a conferir a contagem física)"
                  aria-label="Material vendido no estaleiro" onClick={() => setYardOpen(true)} />
                {manager && reviewCount > 0 && (
                  <Button variant="danger" icon={<HiOutlineExclamationTriangle />} title="Talões provisórios recusados ao sincronizar, à espera da decisão da gestão"
                    onClick={() => setReviewOpen(true)}>Para rever ({reviewCount})</Button>
                )}
                <Button variant="outline" icon={<HiArrowPath />} aria-label="Actualizar" onClick={() => { accounts.refetch(); if (manager) incidents.refetch(); }} />
                <Button variant="success" icon={<HiOutlinePlus />} title="O cliente pagou e vai levantar aos poucos" onClick={() => setRegistering(true)}>Registar Fatura</Button>
              </>} />
          )}
        </div>
        <div>
          {selectedId != null ? <AccountDetail accountId={selectedId} /> : (
            <Card>
              <EmptyState title="Pagou tudo, levanta aos poucos"
                description="Escolha uma fatura à esquerda, ou registe uma nova. Cada entrega gera um talão LV com o que saiu e o que ainda falta levantar. O stock já saiu na fatura: os levantamentos não o voltam a mexer." />
            </Card>
          )}
        </div>
      </div>

      {registering && <RegisterModal onClose={() => setRegistering(false)} onOpened={(a) => { setRegistering(false); setSelectedId(a.summary?.id ?? null); }} />}
      {yardOpen && <YardModal onClose={() => setYardOpen(false)} />}
      {reviewOpen && <IncidentsModal onClose={() => setReviewOpen(false)} />}
    </>
  );
}

function AccountDetail({ accountId }: { accountId: number }) {
  const account = useApi([...PICKUP_KEY, 'account', accountId], () => sectorPickupApi.account(accountId));
  const [tab, setTab] = useState('balance');
  const [slipId, setSlipId] = useState<number | null>(null);
  const [delivering, setDelivering] = useState(false);
  const [askPrint, setAskPrint] = useState<MaterialPickupDTO | null>(null);
  const [cancelling, setCancelling] = useState<MaterialPickupDTO | null>(null);
  // Voiding a slip is management only; the seller issues slips but never voids one.
  const canChange = useCanChangeRecords();

  const cancel = useAction((v: { id: number; reason: string }) => sectorPickupApi.cancel(v.id, v.reason), {
    success: (s) => `Talão ${s?.number ?? ''} anulado.`, invalidate: [PICKUP_KEY], onSuccess: () => setCancelling(null),
  });

  if (account.isLoading) return <Card><Loading /></Card>;
  if (account.error) return <ErrorState error={account.error} onRetry={() => account.refetch()} />;
  const a = account.data;
  const s = a?.summary;
  if (!a || !s) return null;
  const canDeliver = s.status === 'OPEN' && a.invoiceActive;
  const slips = a.pickups ?? [];
  const slip = slips.find((x) => x.id === slipId) ?? null;

  const balanceCols: Column<PickupBalanceLineDTO>[] = [
    { key: 'productSku', header: 'Código' },
    { key: 'productName', header: 'Artigo' },
    { key: 'unitCode', header: 'Unid.', render: (l) => unit(l.unitCode) },
    { key: 'invoiced', header: 'Faturado', align: 'right', render: (l) => fmtNumber(l.invoiced) },
    { key: 'credited', header: 'Creditado', align: 'right', render: (l) => fmtNumber(l.credited) },
    { key: 'picked', header: 'Levantado', align: 'right', render: (l) => fmtNumber(l.picked) },
    { key: 'balance', header: 'Por levantar', align: 'right', render: (l) => <b>{fmtNumber(l.balance)}</b> },
  ];
  const slipCols: Column<MaterialPickupDTO>[] = [
    { key: 'number', header: 'Talão' },
    { key: 'pickedAt', header: 'Data', render: (x) => fmtDateTime(x.pickedAt) },
    { key: 'collectorName', header: 'Levantado por' },
    { key: 'vehiclePlate', header: 'Viatura', render: (x) => x.vehiclePlate || '—' },
    { key: 'lines', header: 'Linhas', align: 'right', value: (x) => x.lines?.length ?? 0, render: (x) => fmtInt(x.lines?.length ?? 0) },
    { key: 'status', header: 'Estado', render: (x) => <Badge tone={x.status === 'ISSUED' ? 'green' : 'red'}>{x.statusLabel ?? x.status}</Badge> },
  ];

  return (
    <div className="space-y-3">
      <Card>
        <div className="flex flex-wrap items-center gap-3">
          <HiOutlineDocumentText className="h-7 w-7 text-blue-500" />
          <div className="min-w-0 flex-1">
            <div className="text-base font-semibold">{s.clientName} · {s.invoiceNumber}</div>
            <div className="text-sm text-muted">
              {s.statusLabel} · {s.warehouseName ? `${s.warehouseName} · ` : ''}{deadlineText(s)}
              {s.lastPickupAt ? ` · último levantamento ${fmtDateTime(s.lastPickupAt)}` : ''}{a.invoiceActive ? '' : ' · fatura anulada'}
            </div>
          </div>
          <Button variant="success" icon={<HiOutlineTruck />} disabled={!canDeliver} title="Registar o que sai agora e imprimir o talão para o portão"
            onClick={() => {
              if (!(a.lines ?? []).some((l) => (l.balance ?? 0) > 0)) toast('Já não há material por levantar nesta fatura.');
              else setDelivering(true);
            }}>Entregar Material</Button>
        </div>
      </Card>
      <Tabs active={tab} onChange={setTab} tabs={[{ id: 'balance', label: 'Saldo por Artigo' }, { id: 'slips', label: 'Talões de Levantamento' }]} />
      {tab === 'balance' ? (
        <Card title="O que o cliente ainda tem no estaleiro" bodyClassName="p-0">
          <DataTable columns={balanceCols} rows={a.lines} rowKey={(l, i) => l.invoiceLineId ?? i} search={false} />
        </Card>
      ) : (
        <Card title="Talões emitidos" bodyClassName="p-0" actions={<>
          <Button size="sm" variant="outline" icon={<HiOutlinePrinter />} disabled={!slip} onClick={() => slip && printSlip(slip)}>Imprimir Talão</Button>
          {canChange && <Button size="sm" variant="danger" icon={<HiOutlineNoSymbol />} disabled={!slip || slip.status !== 'ISSUED'}
            title="Só gestão. A quantidade volta ao saldo do cliente." onClick={() => slip && setCancelling(slip)}>Anular Talão</Button>}
        </>}>
          <DataTable columns={slipCols} rows={slips} search={false} onRowClick={(x) => setSlipId(x.id ?? null)} selectedKey={slipId} />
        </Card>
      )}

      {delivering && <IssueModal account={a} onClose={() => setDelivering(false)} onIssued={(x) => { setDelivering(false); setAskPrint(x); }} />}
      <ConfirmDialog open={!!askPrint} onClose={() => setAskPrint(null)} tone="primary" title="Imprimir talão" confirmLabel="Imprimir"
        message={`Imprimir o talão ${askPrint?.number ?? ''} para o portão?`}
        onConfirm={() => { if (askPrint) void printSlip(askPrint); setAskPrint(null); }} />
      <ReasonDialog open={!!cancelling} onClose={() => setCancelling(null)} loading={cancel.isPending}
        title={`Anular Talão ${cancelling?.number ?? ''}`} label="Motivo da anulação (a quantidade volta ao saldo do cliente)" confirmLabel="Anular"
        onConfirm={(reason) => cancelling?.id && cancel.mutate({ id: cancelling.id, reason })} />
    </div>
  );
}

function IssueModal({ account, onClose, onIssued }: { account: PickupAccountDTO; onClose: () => void; onIssued: (s: MaterialPickupDTO) => void }) {
  const lines = (account.lines ?? []).filter((l) => (l.balance ?? 0) > 0);
  const [key] = useState(() => requestKey());
  const [collector, setCollector] = useState('');
  const [document, setDocument] = useState('');
  const [plate, setPlate] = useState('');
  const [notes, setNotes] = useState('');
  const [qty, setQty] = useState<Record<number, string>>({});
  const [error, setError] = useState<string>();
  const s = account.summary!;

  const issue = useAction((req: IssuePickupRequest) => sectorPickupApi.issue(req), {
    success: (x) => `Talão ${x?.number ?? ''} emitido.`, invalidate: [PICKUP_KEY], onSuccess: onIssued,
  });

  const submit = () => {
    if (!collector.trim()) return setError('Indique quem levanta o material.');
    const requested: Array<{ invoiceLineId: number; quantity: number }> = [];
    for (const [i, l] of lines.entries()) {
      const text = (qty[i] ?? '').trim();
      if (!text) continue;
      const q = parseNum(text);
      if (q == null) return setError(`Quantidade inválida na linha ${i + 1}: ${text}`);
      if (q < 0) return setError('As quantidades não podem ser negativas.');
      if (q === 0) continue;
      if (q > (l.balance ?? 0)) return setError(`Só restam ${fmtNumber(l.balance)} ${unit(l.unitCode)} de ${l.productName}.`);
      requested.push({ invoiceLineId: l.invoiceLineId!, quantity: q });
    }
    if (!requested.length) return setError('Indique a quantidade a entregar em pelo menos um artigo.');
    setError(undefined);
    issue.mutate({
      companyId: companyId(), accountId: s.id, collectorName: collector.trim(), collectorDocument: document.trim(),
      vehiclePlate: plate.trim(), notes: notes.trim(), requestKey: key, lines: requested,
    });
  };

  return (
    <Modal open onClose={onClose} title="Entregar Material" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={issue.isPending} onClick={submit}>Emitir Talão</Button></>}>
      <div className="space-y-3">
        <p className="text-xs text-muted">{s.clientName} · fatura {s.invoiceNumber}</p>
        <div className="form-flow">
          <Input label="Quem levanta" required hint="Nome do cliente ou do motorista" value={collector} onChange={(e) => setCollector(e.target.value)} />
          <Input label="Documento (BI, carta)" value={document} onChange={(e) => setDocument(e.target.value)} />
          <Input label="Matrícula da viatura" value={plate} onChange={(e) => setPlate(e.target.value)} />
          <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
        </div>
        <Card title="Quantidades a entregar" actions={<>
          <Button size="sm" variant="outline" onClick={() => setQty({})}>Limpar</Button>
          <Button size="sm" variant="outline" onClick={() => setQty(Object.fromEntries(lines.map((l, i) => [i, String(l.balance ?? 0)])))}>Levantar tudo</Button>
        </>} bodyClassName="p-0">
          <div className="overflow-x-auto"><table className="min-w-full text-sm">
            <thead className="bg-thead text-xs uppercase text-muted">
              <tr><th className="px-3 py-2 text-left">Código</th><th className="px-3 py-2 text-left">Artigo</th><th className="px-3 py-2 text-left">Unid.</th><th className="px-3 py-2 text-right">Por levantar</th><th className="px-3 py-2 text-right">Levantar agora</th></tr>
            </thead>
            <tbody className="divide-y divide-hairline">
              {lines.map((l, i) => (
                <tr key={l.invoiceLineId ?? i}>
                  <td className="px-3 py-1.5">{l.productSku}</td>
                  <td className="px-3 py-1.5">{l.productName}</td>
                  <td className="px-3 py-1.5">{unit(l.unitCode)}</td>
                  <td className="px-3 py-1.5 text-right">{fmtNumber(l.balance)}</td>
                  <td className="px-3 py-1.5 text-right">
                    <Input className="ml-auto w-28 text-right" inputMode="decimal" value={qty[i] ?? ''} onChange={(e) => setQty({ ...qty, [i]: e.target.value })} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table></div>
        </Card>
        {error && <p className="text-sm text-red-600">{error}</p>}
      </div>
    </Modal>
  );
}

function RegisterModal({ onClose, onOpened }: { onClose: () => void; onOpened: (a: PickupAccountDTO) => void }) {
  const invoices = useApi([...PICKUP_KEY, 'eligible'], () => sectorPickupApi.eligibleInvoices(null));
  const [invoiceId, setInvoiceId] = useState<number | null>(null);
  const [deadline, setDeadline] = useState('');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string>();
  const items = useMemo(() => (invoices.data ?? []).filter((i) => i.invoiceId != null).map((i) => ({
    id: i.invoiceId!, label: `${i.invoiceNumber ?? ''}  ·  ${i.clientName ?? ''}  ·  ${fmtMoney(i.totalAmount)}`, search: `${i.invoiceNumber ?? ''} ${i.clientName ?? ''}`,
  })), [invoices.data]);
  const open = useAction((req: OpenPickupAccountRequest) => sectorPickupApi.open(req), {
    success: (a) => `Fatura ${a?.summary?.invoiceNumber ?? ''} registada como material por levantar.`, invalidate: [PICKUP_KEY], onSuccess: onOpened,
  });
  const empty = !invoices.isLoading && !invoices.error && items.length === 0;
  return (
    <Modal open onClose={onClose} title="Registar Material por Levantar" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={open.isPending} disabled={empty} onClick={() => {
          if (invoiceId == null) return setError('Escolha a fatura.');
          open.mutate({ companyId: companyId(), invoiceId, deadline: deadline || null, notes: notes.trim() || null });
        }}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">O cliente pagou e vai levantar aos poucos</p>
        {invoices.error ? <ErrorState error={invoices.error} onRetry={() => invoices.refetch()} />
          : empty ? <p className="text-sm">Não há faturas emitidas por registar como material por levantar.</p> : (
            <SearchPicker label="Fatura" required items={items} value={invoiceId} onChange={(id) => { setInvoiceId(id); setError(undefined); }} error={error}
              placeholder={invoices.isLoading ? 'A carregar faturas…' : 'Pesquisar por número ou cliente'} />
          )}
        <Input label="Levantar até" type="date" value={deadline} onChange={(e) => setDeadline(e.target.value)} />
        <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
        <p className="text-xs text-muted">O stock já saiu na fatura. A partir daqui cada entrega gera um talão LV, e o sistema nunca deixa entregar mais do que foi pago. Deixe o prazo vazio se não houver limite.</p>
      </div>
    </Modal>
  );
}

function YardModal({ onClose }: { onClose: () => void }) {
  const stock = useApi([...PICKUP_KEY, 'pending-stock'], sectorPickupApi.pendingStock);
  const columns: Column<PendingPickupStockDTO>[] = [
    { key: 'productSku', header: 'Código' },
    { key: 'productName', header: 'Artigo' },
    { key: 'warehouseName', header: 'Armazém' },
    { key: 'unitCode', header: 'Unid.', render: (r) => unit(r.unitCode) },
    { key: 'pendingQuantity', header: 'Por levantar', align: 'right', render: (r) => fmtNumber(r.pendingQuantity) },
    { key: 'accountCount', header: 'Faturas', align: 'right' },
  ];
  const n = stock.data?.length ?? 0;
  return (
    <Modal open onClose={onClose} title="Material Vendido no Estaleiro" size="lg" footer={<Button onClick={onClose}>Fechar</Button>}>
      <div className="space-y-3">
        <p className="text-xs text-muted">{n} {n === 1 ? 'artigo por levantar' : 'artigos por levantar'}</p>
        <p className="text-sm">Material já faturado (e já fora do stock do sistema) que continua fisicamente no estaleiro. Some estas quantidades ao stock do sistema quando conferir uma contagem física.</p>
        {stock.error ? <ErrorState error={stock.error} onRetry={() => stock.refetch()} />
          : <DataTable columns={columns} rows={stock.data} loading={stock.isLoading} rowKey={(r, i) => `${r.productId}-${r.warehouseName}-${i}`} />}
      </div>
    </Modal>
  );
}
