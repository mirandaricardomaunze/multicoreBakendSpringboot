/** Integrações — gui/integrations/** do desktop: chaves de API, webhooks (com registo de entregas) e loja online. */
import { useEffect, useState } from 'react';
import toast from 'react-hot-toast';
import { HiArrowPath, HiOutlineClipboard, HiOutlineKey, HiOutlinePaperAirplane, HiOutlinePlus, HiOutlineTrash, HiOutlineBuildingStorefront } from 'react-icons/hi2';
import {
  Badge, Button, Card, Checkbox, ConfirmDialog, DataTable, ErrorState, FormGrid, Input, Loading, Modal, Select, Tabs, type Column,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { apiKeysApi, webhooksApi } from '@/api/modules/integrations';
import { onlineShopApi } from '@/api/modules/onlineShop';
import { useIsAdmin } from '@/hooks/useAccess';
import type {
  ApiKeyDTO, ApiKeyPermission, OnlineShopDeliveryZoneDTO, OnlineShopSettingsDTO, WebhookDeliveryDTO, WebhookDeliveryStatus,
  WebhookEventType, WebhookSubscriptionDTO,
} from '@/contracts/generated';
import { fmtDateTime } from '@/lib/format';

const by = (u?: string | null) => (u && u.trim() ? ` por ${u}` : '');
const dt = (v?: string | null) => (v ? fmtDateTime(v) : '');
const plural = (n: number, s: string, p: string) => `${n} ${n === 1 ? s : p}`;

export function IntegrationsTab() {
  const [tab, setTab] = useState('keys');
  return (
    <div>
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'keys', label: 'Chaves de API', icon: <HiOutlineKey /> },
        { id: 'webhooks', label: 'Webhooks', icon: <HiOutlinePaperAirplane /> },
        { id: 'shop', label: 'Loja online', icon: <HiOutlineBuildingStorefront /> },
      ]} />
      {tab === 'keys' && <ApiKeysSection />}
      {tab === 'webhooks' && <WebhooksSection />}
      {tab === 'shop' && <OnlineShopSettingsSection />}
    </div>
  );
}

/* ───────────── Chaves de API ───────────── */
const PERMISSIONS: [ApiKeyPermission, string][] = [['CATALOG_READ', 'Ler catálogo'], ['ORDERS_READ', 'Ler encomendas'], ['ORDERS_WRITE', 'Criar encomendas']];
const permLabels = (p?: ApiKeyPermission[] | null) => PERMISSIONS.filter(([k]) => p?.includes(k)).map(([, l]) => l).join(', ');
const keyId = (k: ApiKeyDTO) => `mk_live_${k.keyPrefix ?? ''}...`;

function ApiKeysSection() {
  const admin = useIsAdmin();
  const q = useApi(['config', 'api-keys'], apiKeysApi.list, { enabled: admin });
  const [sel, setSel] = useState<ApiKeyDTO | null>(null);
  const [creating, setCreating] = useState(false);
  const [secret, setSecret] = useState<string | null>(null);
  const [revoking, setRevoking] = useState(false);
  const revoke = useAction(() => apiKeysApi.revoke(sel!.id!), {
    success: (k) => `Chave ${k.name} revogada.`, invalidate: [['config', 'api-keys']], onSuccess: () => { setRevoking(false); setSel(null); },
  });
  const keys = admin ? q.data ?? [] : [];
  const active = keys.filter((k) => k.active).length;
  const columns: Column<ApiKeyDTO>[] = [
    { key: 'name', header: 'Nome' },
    { key: 'keyPrefix', header: 'Identificação', render: (k) => <code className="text-xs">{keyId(k)}</code> },
    { key: 'permissions', header: 'Permissões', render: (k) => permLabels(k.permissions) },
    { key: 'createdAt', header: 'Criada em / por', render: (k) => dt(k.createdAt) + by(k.createdBy) },
    { key: 'lastUsedAt', header: 'Último uso', render: (k) => (k.lastUsedAt ? dt(k.lastUsedAt) : 'Nunca usada') },
    { key: 'active', header: 'Estado', render: (k) => (k.active ? <Badge tone="green">Activa</Badge> : <span className="text-xs text-muted">Revogada em {dt(k.revokedAt)}{by(k.revokedBy)}</span>) },
  ];
  if (q.error) return <ErrorState error={q.error} onRetry={() => q.refetch()} />;
  return (
    <Card title="Chaves de API" actions={<span className="text-xs text-muted">{admin ? `${plural(active, 'chave activa', 'chaves activas')} de ${keys.length}` : 'Só o administrador gere as chaves de API.'}</span>}>
      <DataTable columns={columns} rows={keys} loading={admin && q.isLoading} selectedKey={sel?.id ?? null} onRowClick={setSel}
        toolbar={<>
          <Button size="sm" variant="success" icon={<HiOutlinePlus />} disabled={!admin} onClick={() => setCreating(true)}>Nova chave</Button>
          <Button size="sm" variant="danger" disabled={!admin || !sel?.active} onClick={() => setRevoking(true)}>Revogar</Button>
          <Button size="sm" variant="outline" icon={<HiArrowPath />} disabled={!admin} onClick={() => q.refetch()}>Actualizar</Button>
        </>} />
      <p className="mt-2 text-xs text-muted">Cada chave dá a um sistema externo (loja online, contabilista) acesso à API pública desta empresa. A chave só é mostrada quando é criada.</p>
      {creating && <NewApiKeyDialog onClose={() => setCreating(false)} onCreated={(s) => { setCreating(false); setSecret(s); }} />}
      {secret != null && <SecretDialog secret={secret} title="Chave de API criada" subtitle="Copie a chave e configure-a no sistema externo"
        warning="Esta chave não volta a ser mostrada. Guarde-a agora." copied="Chave copiada para a área de transferência." onClose={() => setSecret(null)} />}
      <ConfirmDialog open={revoking} onClose={() => setRevoking(false)} title="Revogar chave de API" tone="danger" confirmLabel="Revogar" loading={revoke.isPending}
        message={sel ? `A chave ${sel.name} (${keyId(sel)}) deixa de funcionar imediatamente. Revogar?` : ''} onConfirm={() => revoke.mutate()} />
    </Card>
  );
}

function NewApiKeyDialog({ onClose, onCreated }: { onClose: () => void; onCreated: (secret: string) => void }) {
  const [name, setName] = useState('');
  const [perms, setPerms] = useState<ApiKeyPermission[]>([]);
  const create = useAction(apiKeysApi.create, { invalidate: [['config', 'api-keys']], onSuccess: (r) => onCreated(r.secret ?? '') });
  const save = () => {
    const n = name.trim();
    if (!n) return toast.error('Indique o nome da chave de API (ex.: Loja online).');
    if (n.length > 100) return toast.error('O nome da chave de API tem no máximo 100 caracteres.');
    if (!perms.length) return toast.error('Escolha pelo menos uma permissão para a chave de API.');
    create.mutate({ name: n, permissions: PERMISSIONS.map(([k]) => k).filter((k) => perms.includes(k)) });
  };
  return (
    <Modal open onClose={onClose} size="sm" title={<div>Nova chave de API<div className="text-xs font-normal text-muted">Chave da empresa activa para um sistema externo</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={save}>Guardar</Button></>}>
      <FormGrid>
        <Input label="Nome" required placeholder="Ex.: Loja online, Contabilista." value={name} onChange={(e) => setName(e.target.value)} maxLength={100} />
        <div><div className="mb-1 text-sm font-medium">Permissões</div>
          {PERMISSIONS.map(([k, l]) => <Checkbox key={k} label={l} checked={perms.includes(k)} onChange={(c) => setPerms((p) => (c ? [...p, k] : p.filter((x) => x !== k)))} />)}
        </div>
      </FormGrid>
    </Modal>
  );
}

function SecretDialog({ secret, title, subtitle, warning, copied, onClose }: { secret: string; title: string; subtitle: string; warning: string; copied: string; onClose: () => void }) {
  const copy = () => navigator.clipboard.writeText(secret).then(() => toast.success(copied), () => toast.error('Não foi possível copiar.'));
  return (
    <Modal open onClose={onClose} size="md" title={<div>{title}<div className="text-xs font-normal text-muted">{subtitle}</div></div>}
      footer={<><Button variant="outline" icon={<HiOutlineClipboard />} onClick={copy}>Copiar</Button><Button onClick={onClose}>Fechar</Button></>}>
      <Input readOnly value={secret} onFocus={(e) => e.currentTarget.select()} className="font-mono" />
      <p className="mt-2 text-sm font-medium text-amber-700 dark:text-amber-400">{warning}</p>
    </Modal>
  );
}

/* ───────────── Webhooks ───────────── */
const EVENTS: [WebhookEventType, string, string][] = [
  ['INVOICE_ISSUED', 'invoice.issued', 'Factura emitida'], ['CREDIT_NOTE_ISSUED', 'credit_note.issued', 'Nota de crédito emitida'],
  ['ORDER_STATUS_CHANGED', 'order.status_changed', 'Estado da encomenda'], ['STOCK_AVAILABILITY_CHANGED', 'stock.availability_changed', 'Disponibilidade de stock'],
];
const eventsLabel = (e?: WebhookEventType[] | null) => EVENTS.filter(([k]) => e?.includes(k)).map(([, , l]) => l).join(', ');
const eventCodeLabel = (c?: string | null) => EVENTS.find(([k, code]) => code === c || k === c)?.[2] ?? c ?? '';
const DELIVERY: Record<WebhookDeliveryStatus, [string, 'amber' | 'green' | 'red']> = { PENDING: ['Pendente', 'amber'], DELIVERED: ['Entregue', 'green'], FAILED: ['Falhada', 'red'] };

function WebhooksSection() {
  const admin = useIsAdmin();
  const subs = useApi(['config', 'webhooks'], webhooksApi.list, { enabled: admin });
  const [sel, setSel] = useState<WebhookSubscriptionDTO | null>(null);
  const [status, setStatus] = useState<'' | WebhookDeliveryStatus>('');
  const deliveries = useApi(['config', 'webhook-deliveries', sel?.id, status], () => webhooksApi.deliveries(sel!.id!, status || null), { enabled: admin && sel?.id != null });
  const [delSel, setDelSel] = useState<WebhookDeliveryDTO | null>(null);
  const [creating, setCreating] = useState(false);
  const [secret, setSecret] = useState<string | null>(null);
  const [confirm, setConfirm] = useState<'deactivate' | 'resend' | null>(null);

  const list = admin ? subs.data ?? [] : [];
  const current = list.find((s) => s.id === sel?.id) ?? null;
  const toggle = useAction(() => (current!.active ? webhooksApi.deactivate(current!.id!) : webhooksApi.activate(current!.id!)), {
    success: (w) => `Webhook ${w.url}${w.active ? ' activado.' : ' desactivado.'}`, invalidate: [['config', 'webhooks']], onSuccess: () => setConfirm(null),
  });
  const resend = useAction(() => webhooksApi.resend(delSel!.id!), {
    success: (d) => `Entrega ${d.eventId} volta a ser enviada.`, invalidate: [['config', 'webhook-deliveries']], onSuccess: () => { setConfirm(null); setDelSel(null); },
  });

  const subCols: Column<WebhookSubscriptionDTO>[] = [
    { key: 'url', header: 'URL', render: (s) => <span className="break-all">{s.url}</span> },
    { key: 'events', header: 'Eventos', render: (s) => eventsLabel(s.events) },
    { key: 'consecutiveFailures', header: 'Falhas seguidas', align: 'right' },
    { key: 'createdAt', header: 'Criada em / por', render: (s) => dt(s.createdAt) + by(s.createdBy) },
    { key: 'active', header: 'Estado', render: (s) => (s.active ? <Badge tone="green">Activa</Badge> : s.autoDisabledAt ? <Badge tone="red">Desactivada automaticamente em {dt(s.autoDisabledAt)}</Badge> : <Badge tone="slate">Inactiva</Badge>) },
  ];
  const delCols: Column<WebhookDeliveryDTO>[] = [
    { key: 'eventType', header: 'Evento', render: (d) => eventCodeLabel(d.eventType) },
    { key: 'status', header: 'Estado', render: (d) => (d.status ? <Badge tone={DELIVERY[d.status][1]}>{DELIVERY[d.status][0]}</Badge> : '') },
    { key: 'attempts', header: 'Tentativas', align: 'right' },
    { key: 'lastHttpStatus', header: 'Último código', render: (d) => d.lastHttpStatus ?? '—' },
    { key: 'lastDurationMs', header: 'Duração', render: (d) => (d.lastDurationMs == null ? '—' : `${d.lastDurationMs} ms`) },
    { key: 'lastError', header: 'Último erro', render: (d) => <span className="text-xs">{d.lastError}</span> },
    { key: 'nextAttemptAt', header: 'Próxima tentativa', render: (d) => dt(d.nextAttemptAt) },
    { key: 'createdAt', header: 'Criada em', render: (d) => dt(d.createdAt) },
    { key: 'deliveredAt', header: 'Entregue em', render: (d) => dt(d.deliveredAt) },
  ];

  if (subs.error) return <ErrorState error={subs.error} onRetry={() => subs.refetch()} />;
  return (
    <div className="space-y-4">
      <Card title="Webhooks" actions={<span className="text-xs text-muted">{admin ? `${plural(list.filter((s) => s.active).length, 'webhook activo', 'webhooks activos')} de ${list.length}` : 'Só o administrador gere os webhooks.'}</span>}>
        <DataTable columns={subCols} rows={list} loading={admin && subs.isLoading} selectedKey={sel?.id ?? null} onRowClick={(s) => { setSel(s); setDelSel(null); }} pageSize={10}
          toolbar={<>
            <Button size="sm" variant="success" icon={<HiOutlinePlus />} disabled={!admin} onClick={() => setCreating(true)}>Novo webhook</Button>
            <Button size="sm" variant="outline" disabled={!admin || !current} loading={toggle.isPending}
              onClick={() => (current?.active ? setConfirm('deactivate') : toggle.mutate())}>{current && !current.active ? 'Activar' : 'Desactivar'}</Button>
            <Button size="sm" variant="outline" icon={<HiArrowPath />} disabled={!admin} onClick={() => subs.refetch()}>Actualizar</Button>
          </>} />
        <p className="mt-2 text-xs text-muted">Cada webhook avisa um sistema externo, com assinatura, quando há uma factura, nota de crédito, mudança de estado de encomenda ou um artigo esgota/volta.</p>
      </Card>
      <Card title="Registo de entregas">
        <DataTable columns={delCols} rows={current ? deliveries.data ?? [] : []} loading={deliveries.isLoading && !!current} selectedKey={delSel?.id ?? null} onRowClick={setDelSel} pageSize={10}
          empty={current ? 'Sem entregas.' : 'Seleccione um webhook para ver as entregas.'}
          toolbar={<>
            <Select value={status} onChange={(e) => setStatus(e.target.value as '' | WebhookDeliveryStatus)} containerClassName="w-40"
              options={[{ value: '', label: 'Todos' }, { value: 'PENDING', label: 'Pendente' }, { value: 'DELIVERED', label: 'Entregue' }, { value: 'FAILED', label: 'Falhada' }]} />
            <Button size="sm" variant="outline" disabled={!admin || delSel?.status !== 'FAILED'} onClick={() => setConfirm('resend')}>Reenviar</Button>
          </>} />
      </Card>
      {creating && <NewWebhookDialog onClose={() => setCreating(false)} onCreated={(s) => { setCreating(false); setSecret(s); }} />}
      {secret != null && <SecretDialog secret={secret} title="Webhook criado" subtitle="Copie o segredo e configure-o no sistema externo"
        warning="Este segredo não volta a ser mostrado. Guarde-o agora para validar a assinatura X-Multicore-Signature." copied="Segredo copiado para a área de transferência." onClose={() => setSecret(null)} />}
      <ConfirmDialog open={confirm === 'deactivate'} onClose={() => setConfirm(null)} title="Desactivar webhook" tone="danger" confirmLabel="Desactivar" loading={toggle.isPending}
        message={`O webhook ${current?.url} deixa de receber avisos. Desactivar?`} onConfirm={() => toggle.mutate()} />
      <ConfirmDialog open={confirm === 'resend'} onClose={() => setConfirm(null)} title="Reenviar entrega" confirmLabel="Reenviar" loading={resend.isPending}
        message={`A entrega ${delSel?.eventId} volta a ser enviada. Reenviar?`} onConfirm={() => resend.mutate()} />
    </div>
  );
}

function NewWebhookDialog({ onClose, onCreated }: { onClose: () => void; onCreated: (secret: string) => void }) {
  const [url, setUrl] = useState('');
  const [events, setEvents] = useState<WebhookEventType[]>([]);
  const create = useAction(webhooksApi.create, { invalidate: [['config', 'webhooks']], onSuccess: (r) => onCreated(r.secret ?? '') });
  const save = () => {
    if (!url.trim()) return toast.error('Indique o URL do webhook.');
    if (!events.length) return toast.error('Escolha pelo menos um evento.');
    create.mutate({ url: url.trim(), events: EVENTS.filter(([k]) => events.includes(k)).map(([, code]) => code) });
  };
  return (
    <Modal open onClose={onClose} size="sm" title={<div>Novo webhook<div className="text-xs font-normal text-muted">Aviso assinado da empresa activa para um sistema externo</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={save}>Guardar</Button></>}>
      <FormGrid>
        <Input label="URL" required placeholder="Ex.: https://loja.exemplo.co.mz/webhooks/multicore" value={url} onChange={(e) => setUrl(e.target.value)} />
        <div><div className="mb-1 text-sm font-medium">Eventos</div>
          {EVENTS.map(([k, , l]) => <Checkbox key={k} label={l} checked={events.includes(k)} onChange={(c) => setEvents((p) => (c ? [...p, k] : p.filter((x) => x !== k)))} />)}
        </div>
      </FormGrid>
    </Modal>
  );
}

/* ───────────── Loja online ───────────── */
const parseFee = (raw: string): number | null => {
  let t = raw.replace(/\s/g, '').replace('MT', '').trim();
  if (t.includes(',')) t = t.replace(/\./g, '').replace(',', '.');
  const n = Number(t);
  return t === '' || Number.isNaN(n) ? null : n;
};

function OnlineShopSettingsSection() {
  const admin = useIsAdmin();
  const settings = useApi(['config', 'online-shop-settings'], onlineShopApi.settings, { enabled: admin });
  const warehouses = useApi(['config', 'online-shop-warehouses'], onlineShopApi.salesWarehouses, { enabled: admin });
  const [form, setForm] = useState({ enabled: false, code: '', pickups: [] as number[], zones: [] as { name: string; fee: string }[], phone: '', days: 7 });
  const apply = (s?: OnlineShopSettingsDTO | null) => setForm({
    enabled: !!s?.enabled, code: s?.publicCode ?? '', pickups: s?.pickupWarehouseIds ?? [],
    zones: (s?.deliveryZones ?? []).map((z) => ({ name: z.name ?? '', fee: z.fee == null ? '' : String(z.fee) })),
    phone: s?.contactPhone ?? '', days: !s || s.autoCancelDays < 1 ? 7 : s.autoCancelDays,
  });
  useEffect(() => { apply(settings.data); }, [settings.data]);
  const save = useAction(onlineShopApi.saveSettings, { success: 'Definições da loja online gravadas.', invalidate: [['config', 'online-shop-settings']] });

  if (!admin) return <Card title="Loja online"><p className="text-sm text-muted">Só o administrador gere a loja online.</p></Card>;
  if (settings.isLoading || warehouses.isLoading) return <Loading />;
  const err = settings.error ?? warehouses.error;
  if (err) return <ErrorState error={err} onRetry={() => { settings.refetch(); warehouses.refetch(); }} />;
  const s = settings.data;
  const code = form.code.trim().toLowerCase();
  const submit = () => save.mutate({
    enabled: form.enabled, publicCode: form.code.trim(), pickupWarehouseIds: form.pickups,
    deliveryZones: form.zones.map((z): OnlineShopDeliveryZoneDTO => ({ name: z.name.trim(), fee: parseFee(z.fee) })),
    contactPhone: form.phone.trim(), autoCancelDays: form.days,
  });
  const setZone = (i: number, patch: Partial<{ name: string; fee: string }>) => setForm((f) => ({ ...f, zones: f.zones.map((z, j) => (j === i ? { ...z, ...patch } : z)) }));

  return (
    <Card title="Loja online" actions={<>
      <span className="text-xs text-muted">{s ? (s.enabled ? `Activa em /loja/${s.publicCode}` : 'Desactivada') : ''}</span>
      <Button size="sm" variant="success" loading={save.isPending} onClick={submit}>Guardar</Button>
      <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => { settings.refetch(); warehouses.refetch(); }}>Actualizar</Button>
    </>}>
      <div className="max-w-3xl space-y-4">
        <Checkbox label="Loja activa" checked={form.enabled} onChange={(c) => setForm({ ...form, enabled: c })} />
        <div className="flex flex-wrap items-end gap-3">
          <Input label="Código público" value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} containerClassName="w-64" />
          <span className="pb-2 text-sm text-muted">Endereço: /loja/{code || '{código}'}</span>
        </div>
        <div><div className="mb-1 text-sm font-medium">Lojas de levantamento</div>
          <div className="flex flex-wrap gap-x-4">
            {(warehouses.data ?? []).length === 0 && <span className="text-sm text-muted">Sem armazéns de venda.</span>}
            {(warehouses.data ?? []).map((w) => (
              <Checkbox key={w.id} label={w.name?.trim() ? w.name : `Armazém #${w.id}`} checked={form.pickups.includes(w.id!)}
                onChange={(c) => setForm((f) => ({ ...f, pickups: c ? [...f.pickups, w.id!] : f.pickups.filter((x) => x !== w.id) }))} />
            ))}
          </div>
        </div>
        <div><div className="mb-1 text-sm font-medium">Zonas de entrega</div>
          <div className="space-y-2">
            {form.zones.map((z, i) => (
              <div key={i} className="flex items-center gap-2">
                <Input placeholder="Nome" value={z.name} onChange={(e) => setZone(i, { name: e.target.value })} containerClassName="flex-1" />
                <Input placeholder="Taxa (MT)" value={z.fee} onChange={(e) => setZone(i, { fee: e.target.value })} containerClassName="w-36" inputMode="decimal" />
                <Button size="sm" variant="ghost" icon={<HiOutlineTrash />} aria-label="Remover zona" onClick={() => setForm((f) => ({ ...f, zones: f.zones.filter((_, j) => j !== i) }))} />
              </div>
            ))}
            <Button size="sm" variant="outline" icon={<HiOutlinePlus />} onClick={() => setForm((f) => ({ ...f, zones: [...f.zones, { name: '', fee: '' }] }))}>Adicionar zona</Button>
          </div>
        </div>
        <FormGrid>
          <Input label="Telefone de contacto" value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} />
          <Input label="Prazo de cancelamento (dias)" type="number" min={1} max={365} value={form.days}
            onChange={(e) => setForm({ ...form, days: Math.min(365, Math.max(1, Number(e.target.value) || 1)) })} />
        </FormGrid>
        <p className="text-xs text-muted">Os clientes encomendam em /loja/{'{código}'}, levantam numa loja ou recebem em casa e pagam ao receber.</p>
      </div>
    </Card>
  );
}
