/** Radar Inteligente de Cobranças — CollectionRadarDialog (KPIs, faturas por horizonte, lembrete por canal). */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArrowPath, HiOutlineClipboardDocument, HiOutlinePaperAirplane } from 'react-icons/hi2';
import { Badge, Button, DataTable, ErrorState, Input, KpiCard, Loading, Modal, SearchInput, Select, Textarea, type Column, type Tone } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { collectionRadarApi } from '@/api/modules/customers';
import type { CollectionRadarBucket, CollectionRadarItemDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney } from '@/lib/format';

/** CollectionRadarBucket.label() */
const BUCKET_LABELS: Record<CollectionRadarBucket, string> = {
  CRITICAL_OVERDUE: 'Vencidas > 15 dias', RECENT_OVERDUE: 'Vencidas 1–15 dias', DUE_TODAY: 'Vencem Hoje',
  DUE_IN_7_DAYS: 'A Vencer em 7 dias', DUE_IN_15_DAYS: 'A Vencer em 15 dias', DUE_IN_30_DAYS: 'A Vencer em 30 dias', FUTURE: 'A Vencer > 30 dias',
};
const BUCKET_TONES: Record<CollectionRadarBucket, Tone> = {
  CRITICAL_OVERDUE: 'red', RECENT_OVERDUE: 'amber', DUE_TODAY: 'amber', DUE_IN_7_DAYS: 'blue', DUE_IN_15_DAYS: 'blue', DUE_IN_30_DAYS: 'slate', FUTURE: 'slate',
};
const FILTER_BUCKETS: CollectionRadarBucket[] = ['CRITICAL_OVERDUE', 'RECENT_OVERDUE', 'DUE_TODAY', 'DUE_IN_7_DAYS', 'DUE_IN_15_DAYS', 'DUE_IN_30_DAYS'];

const daysText = (d: number) => (d < 0 ? `${Math.abs(d)}d atraso` : d === 0 ? 'Hoje' : `${d}d`);
const invoices = (n: number) => `${n} faturas`;

export function CollectionRadarModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  if (!open) return null;
  return <RadarContent onClose={onClose} />;
}

function RadarContent({ onClose }: { onClose: () => void }) {
  const summary = useApi(['customers', 'radar', 'summary'], collectionRadarApi.getCollectionRadarSummary);
  const items = useApi(['customers', 'radar', 'items'], () => collectionRadarApi.getCollectionRadarItems());
  const [q, setQ] = useState('');
  const [bucket, setBucket] = useState('');
  const [reminderFor, setReminderFor] = useState<CollectionRadarItemDTO | null>(null);

  const rows = useMemo(() => {
    const term = q.trim().toLowerCase();
    return (items.data ?? []).filter((i) => (!bucket || i.bucket === bucket)
      && (!term || [i.invoiceNumber, i.clientName, i.clientNuit].some((v) => v?.toLowerCase().includes(term))));
  }, [items.data, q, bucket]);

  const s = summary.data;
  const columns: Column<CollectionRadarItemDTO>[] = [
    { key: 'invoiceNumber', header: 'Nº Fatura', render: (i) => <span className="font-medium">{i.invoiceNumber}</span> },
    { key: 'clientName', header: 'Cliente' },
    { key: 'clientNuit', header: 'NUIT' },
    { key: 'issueDate', header: 'Emissão', render: (i) => fmtDate(i.issueDate) },
    { key: 'dueDate', header: 'Vencimento', render: (i) => fmtDate(i.dueDate) },
    { key: 'remainingBalance', header: 'Saldo em Dívida', align: 'right', render: (i) => fmtMoney(i.remainingBalance ?? 0) },
    { key: 'daysUntilDue', header: 'Dias', align: 'right', render: (i) => daysText(i.daysUntilDue) },
    { key: 'bucket', header: 'Horizonte', render: (i) => (i.bucket ? <Badge tone={BUCKET_TONES[i.bucket]}>{BUCKET_LABELS[i.bucket]}</Badge> : '-') },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (i) => <Button size="xs" variant="success" icon={<HiOutlinePaperAirplane />} onClick={() => setReminderFor(i)}>Gerar Lembrete</Button>,
    },
  ];

  return (
    <Modal open onClose={onClose} title="Radar Inteligente de Cobranças" size="xl"
      footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      <p className="mb-3 text-sm text-muted">Monitorização preditiva e lembretes preventivos de vencimento.</p>
      <div className="mb-4 grid grid-cols-2 gap-3 lg:grid-cols-5">
        <KpiCard label="Crítico (>15d)" value={fmtMoney(s?.criticalOverdueTotal ?? 0)} hint={invoices(s?.criticalOverdueCount ?? 0)} tone="red" />
        <KpiCard label="Recente (1–15d)" value={fmtMoney(s?.recentOverdueTotal ?? 0)} hint={invoices(s?.recentOverdueCount ?? 0)} tone="amber" />
        <KpiCard label="Vencem Hoje" value={fmtMoney(s?.dueTodayTotal ?? 0)} hint={invoices(s?.dueTodayCount ?? 0)} tone="amber" />
        <KpiCard label="A Vencer (7d)" value={fmtMoney(s?.dueIn7DaysTotal ?? 0)} hint={invoices(s?.dueIn7DaysCount ?? 0)} tone="blue" />
        <KpiCard label="Total em Aberto" value={fmtMoney(s?.totalReceivable ?? 0)} hint={invoices(s?.totalInvoicesCount ?? 0)} tone="green" />
      </div>
      {items.error ? <ErrorState error={items.error} onRetry={() => items.refetch()} /> : (
        <DataTable columns={columns} rows={rows} loading={items.isLoading} search={false} rowKey={(i) => i.invoiceId ?? 0} pageSize={10}
          toolbar={
            <>
              <SearchInput value={q} onChange={setQ} placeholder="Nº fatura, cliente ou NUIT..." className="w-64" />
              <Select value={bucket} onChange={(e) => setBucket(e.target.value)} className="w-52"
                options={[{ value: '', label: 'Todos os horizontes' }, ...FILTER_BUCKETS.map((b) => ({ value: b, label: BUCKET_LABELS[b] }))]} />
              <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={() => { summary.refetch(); items.refetch(); }}>Actualizar</Button>
            </>
          } />
      )}
      {reminderFor && <ReminderDialog item={reminderFor} onClose={() => setReminderFor(null)} />}
    </Modal>
  );
}

const CHANNELS = [
  { value: 'WHATSAPP', label: 'WhatsApp' }, { value: 'EMAIL', label: 'Email' }, { value: 'SMS', label: 'SMS' },
] as const;
type Channel = (typeof CHANNELS)[number]['value'];

function ReminderDialog({ item, onClose }: { item: CollectionRadarItemDTO; onClose: () => void }) {
  const [channel, setChannel] = useState<Channel>('WHATSAPP');
  const tpl = useApi(['customers', 'radar', 'reminder', item.invoiceId, channel],
    () => collectionRadarApi.getCollectionReminderTemplate(item.invoiceId!, channel));
  const [edited, setEdited] = useState<Record<string, string>>({});
  const message = edited[channel] ?? tpl.data?.message ?? '';
  const channelLabel = CHANNELS.find((c) => c.value === channel)!.label;

  const copy = async () => {
    if (!message.trim()) return;
    try {
      await navigator.clipboard.writeText(message);
      toast.success(`Lembrete por ${channelLabel} copiado para a área de transferência.`);
    } catch {
      toast.error('Não foi possível copiar para a área de transferência.');
    }
  };

  return (
    <Modal open onClose={onClose} title="Lembrete de Cobrança / Regularização"
      footer={<><Button variant="outline" icon={<HiOutlineClipboardDocument />} onClick={copy}>Copiar Mensagem</Button><Button onClick={onClose}>Fechar</Button></>}>
      <div className="space-y-3">
        <p className="text-sm text-muted">Modelo pré-formatado pronto para envio — fatura {item.invoiceNumber} · {item.clientName}.</p>
        <Select label="Canal de Comunicação" value={channel} onChange={(e) => setChannel(e.target.value as Channel)} options={CHANNELS.map((c) => ({ ...c }))} />
        {tpl.isLoading ? <Loading label="A gerar modelo de mensagem..." /> : tpl.error ? <ErrorState error={tpl.error} onRetry={() => tpl.refetch()} /> : (
          <>
            {tpl.data?.recipientContact && <Input label="Destinatário" readOnly value={tpl.data.recipientContact} />}
            <Input label="Assunto" readOnly value={tpl.data?.subject ?? ''} />
            <Textarea label="Mensagem" rows={10} value={message} onChange={(e) => setEdited({ ...edited, [channel]: e.target.value })} />
          </>
        )}
      </div>
    </Modal>
  );
}
