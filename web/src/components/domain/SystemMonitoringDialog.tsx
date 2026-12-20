/**
 * Observabilidade & Diagnóstico do Sistema — SystemMonitoringDialog + gui/monitoring/** do desktop.
 * Usado em Configurações e na consola da Plataforma.
 * (O "alarme sonoro" do posto desktop não tem equivalente web e não é portado.)
 */
import { useState } from 'react';
import toast from 'react-hot-toast';
import { HiArrowPath, HiOutlineClipboardDocument, HiOutlineDocumentArrowDown, HiOutlineEnvelope } from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, Input, Loading, Modal, Tabs, type Column, type Tone, toastWarning } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { downloadBlob } from '@/api/http';
import { monitoringApi } from '@/api/modules/monitoring';
import { useSession } from '@/auth/session';
import type { SubsystemStatusDTO, SystemAlertIncidentDTO, SystemHealthDTO, TenantHealthDTO } from '@/contracts/generated';
import { fmtDateTime } from '@/lib/format';

const MB = 1024 * 1024, GB = MB * 1024;

function overall(status?: string | null): [string, Tone] {
  if (status?.toUpperCase() === 'HEALTHY') return ['SISTEMA SAUDÁVEL', 'green'];
  if (status?.toUpperCase() === 'WARNING') return ['ATENÇÃO REQUERIDA', 'amber'];
  return ['ESTADO CRÍTICO', 'red'];
}
function subsystemTone(st?: string | null): [string, Tone] {
  const s = (st ?? '').toUpperCase();
  if (s === 'HEALTHY' || s === 'UP') return ['SAUDÁVEL', 'green'];
  if (s === 'WARNING' || s === 'DEGRADED') return ['ATENÇÃO', 'amber'];
  return ['CRÍTICO', 'red'];
}

function Bar({ pct }: { pct: number }) {
  const p = Math.max(0, Math.min(100, Math.round(pct)));
  return (
    <div className="h-3 rounded bg-slate-100 dark:bg-slate-800">
      <div className={`h-3 rounded ${p >= 90 ? 'bg-red-500' : p >= 75 ? 'bg-amber-500' : 'bg-emerald-500'}`} style={{ width: `${p}%` }} />
    </div>
  );
}

export function SystemMonitoringDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  if (!open) return null;
  return <MonitoringBody onClose={onClose} />;
}

function MonitoringBody({ onClose }: { onClose: () => void }) {
  const superAdmin = useSession((s) => s.superAdmin);
  const [tab, setTab] = useState('general');
  const [emailOpen, setEmailOpen] = useState(false);
  const health = useApi(['monitoring', 'health'], monitoringApi.getSystemHealth, { retry: false });
  const diag = useApi(['monitoring', 'diagnostics'], monitoringApi.getDiagnosticsExport, { retry: false });
  const tenants = useApi(['monitoring', 'tenants'], monitoringApi.getTenantsHealth, { retry: false });
  const incidents = useApi(['monitoring', 'incidents'], monitoringApi.getIncidents, { enabled: superAdmin, retry: false });
  const refreshing = health.isFetching || diag.isFetching || tenants.isFetching || incidents.isFetching;
  const refresh = () => { health.refetch(); diag.refetch(); tenants.refetch(); if (superAdmin) incidents.refetch(); };

  const report = diag.data?.reportFormattedText;
  const copy = async () => {
    if (!report) return toastWarning('Nenhum relatório de diagnóstico carregado ainda.');
    try { await navigator.clipboard.writeText(report); toast.success('Relatório de diagnóstico copiado para a área de transferência.'); }
    catch { toast.error('Não foi possível copiar.'); }
  };
  const exportTxt = () => {
    if (!report) return toastWarning('Nenhum relatório de diagnóstico carregado ainda.');
    void downloadBlob(Promise.resolve(new Blob([report], { type: 'text/plain;charset=utf-8' })), `diagnostico-multicore-${Date.now()}.txt`);
  };

  const tabs = [
    { id: 'general', label: 'Diagnóstico Geral' },
    { id: 'tenants', label: 'Saúde Multi-Tenant' },
    ...(superAdmin ? [{ id: 'alerts', label: 'Central de Alarmes' }] : []),
  ];

  return (
    <Modal open onClose={onClose} size="xl"
      title={<div>Diagnóstico & Saúde Operacional<div className="text-xs font-normal text-muted">Memória, disco, base de dados e serviços do servidor.</div></div>}
      footer={<>
        <Button variant="outline" icon={<HiArrowPath />} loading={refreshing} onClick={refresh}>Actualizar</Button>
        <Button variant="outline" icon={<HiOutlineClipboardDocument />} onClick={copy}>Copiar Diagnóstico</Button>
        <Button variant="outline" icon={<HiOutlineDocumentArrowDown />} onClick={exportTxt}>Exportar Relatório (.txt)</Button>
        <Button variant="danger" onClick={onClose}>Fechar</Button>
      </>}>
      <Overview h={health.data} loading={health.isLoading} failed={!!health.error} />
      <Tabs tabs={tabs} active={tab} onChange={setTab} />
      {tab === 'general' && <Subsystems rows={health.data?.subsystems ?? []} loading={health.isLoading} />}
      {tab === 'tenants' && <Tenants rows={tenants.data ?? []} loading={tenants.isLoading} />}
      {tab === 'alerts' && superAdmin && (
        <>
          <div className="mb-3 flex justify-end">
            <Button size="sm" variant="outline" icon={<HiOutlineEnvelope />} onClick={() => setEmailOpen(true)}>Testar E-mail de Alerta</Button>
          </div>
          <Incidents rows={incidents.data ?? []} loading={incidents.isLoading} />
        </>
      )}
      <TestEmailDialog open={emailOpen} onClose={() => setEmailOpen(false)} />
    </Modal>
  );
}

function Overview({ h, loading, failed }: { h?: SystemHealthDTO; loading: boolean; failed: boolean }) {
  if (loading) return <Loading label="A carregar telemetria do sistema..." />;
  if (failed || !h) {
    return <div className="mb-4 flex items-center gap-3"><Badge tone="red">OFFLINE</Badge><span className="text-sm text-muted">Não foi possível estabelecer ligação ao serviço de monitoramento.</span></div>;
  }
  const [label, tone] = overall(h.overallStatus);
  const up = h.uptimeSeconds ?? 0;
  const d = Math.floor(up / 86400), hr = Math.floor((up % 86400) / 3600), mi = Math.floor((up % 3600) / 60);
  const mem = h.memory, st = h.storage, db = h.database, th = h.threadPool;
  return (
    <div className="mb-4 space-y-3">
      <div className="flex flex-wrap items-center gap-3">
        <Badge tone={tone}>{label}</Badge>
        <span className="text-sm text-muted">Uptime do Servidor: {d} d, {hr} h, {mi} min | Servidor: v{h.serverVersion ?? '—'} | SO: {h.osName ?? '—'}</span>
      </div>
      <div className="grid gap-3 md:grid-cols-2">
        <Card title="Memória Heap da JVM">
          <Bar pct={mem?.heapUsedPercent ?? 0} />
          <p className="mt-2 text-xs text-muted">{mem ? `${Math.round(mem.heapUsedBytes / MB)} MB usados de ${Math.round(mem.heapMaxBytes / MB)} MB alocados` : '— MB usados de — MB'}</p>
        </Card>
        <Card title="Espaço em Disco">
          <Bar pct={st?.usedPercent ?? 0} />
          <p className="mt-2 text-xs text-muted">{st ? `${Math.floor(st.freeBytes / GB)} GB livres de ${Math.floor(st.totalBytes / GB)} GB totais` : '— GB livres'}</p>
        </Card>
        <Card title="Base de Dados (HikariCP)">
          <div className="space-y-1 text-xs text-slate-600 dark:text-slate-300">
            <div>Motor: {db?.databaseEngine ?? '—'}</div>
            <div>Latência de Ping: {db ? `${db.responseTimeMs} ms (${db.status ?? '—'})` : '— ms'}</div>
            <div>Conexões no Pool: {db ? `${db.activeConnections} activas / ${db.idleConnections} ociosas (Máx: ${db.maxConnections})` : '—'}</div>
          </div>
        </Card>
        <Card title="Threads & Ambiente de Execução">
          <div className="space-y-1 text-xs text-slate-600 dark:text-slate-300">
            <div>Threads Activas: {th ? `${th.liveThreads} (Pico: ${th.peakThreads}, Daemon: ${th.daemonThreads})` : '—'}</div>
            <div>Java: {h.javaVersion ?? '—'}</div>
          </div>
        </Card>
      </div>
    </div>
  );
}

function Subsystems({ rows, loading }: { rows: SubsystemStatusDTO[]; loading: boolean }) {
  const columns: Column<SubsystemStatusDTO>[] = [
    { key: 'name', header: 'Subsistema' },
    { key: 'status', header: 'Estado', render: (s) => { const [l, t] = subsystemTone(s.status); return <Badge tone={t}>{l}</Badge>; } },
    { key: 'latencyMs', header: 'Latência', align: 'right', render: (s) => `${s.latencyMs} ms` },
    { key: 'details', header: 'Detalhes' },
  ];
  return <DataTable columns={columns} rows={rows} loading={loading} rowKey={(s, i) => `${s.name}-${i}`} search={false} dense />;
}

function Tenants({ rows, loading }: { rows: TenantHealthDTO[]; loading: boolean }) {
  const columns: Column<TenantHealthDTO>[] = [
    { key: 'companyName', header: 'Empresa' },
    { key: 'companyNuit', header: 'NUIT' },
    { key: 'status', header: 'Estado Operacional', render: (t) => { const [l, tone] = subsystemTone(t.status); return <Badge tone={tone}>{l}</Badge>; } },
    { key: 'activeUsers', header: 'Utilizadores', align: 'right' },
    { key: 'lastBackupStatus', header: 'Cópia Automática', render: (t) => {
      const s = (t.lastBackupStatus ?? '').toUpperCase();
      return s === 'UP_TO_DATE' ? <Badge tone="green">Actualizado</Badge> : s === 'FAILED' ? <Badge tone="red">Falhado</Badge> : <Badge>Não agendado</Badge>;
    } },
    { key: 'pendingAnomaliesCount', header: 'Anomalias Pendentes', align: 'right' },
  ];
  return <DataTable columns={columns} rows={rows} loading={loading} rowKey={(t, i) => t.companyId ?? i} searchPlaceholder="Pesquisar empresas…" dense />;
}

function Incidents({ rows, loading }: { rows: SystemAlertIncidentDTO[]; loading: boolean }) {
  const columns: Column<SystemAlertIncidentDTO>[] = [
    { key: 'incidentId', header: 'ID' },
    { key: 'subsystem', header: 'Subsistema' },
    { key: 'tenantName', header: 'Empresa' },
    { key: 'severity', header: 'Severidade', render: (i) => {
      const s = (i.severity ?? '').toUpperCase();
      return s === 'CRITICAL' ? <Badge tone="red">CRÍTICO</Badge> : s === 'WARNING' ? <Badge tone="amber">AVISO</Badge> : <Badge tone="blue">INFO</Badge>;
    } },
    { key: 'message', header: 'Mensagem', className: 'max-w-sm truncate' },
    { key: 'timestamp', header: 'Data / Hora', render: (i) => fmtDateTime(i.timestamp) },
    { key: 'resolved', header: 'Estado', render: (i) => <Badge tone={i.resolved ? 'green' : 'red'}>{i.resolved ? 'Resolvido' : 'Activo'}</Badge> },
  ];
  return <DataTable columns={columns} rows={rows} loading={loading} rowKey={(i, n) => i.incidentId ?? n} dense />;
}

function TestEmailDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const [email, setEmail] = useState('admin@multicore.co.mz');
  const test = useAction((e: string) => monitoringApi.testEmailAlert(e), {
    onSuccess: (r) => {
      if (r?.success) toast.success(r.message ?? 'Alerta de teste enviado.');
      else toastWarning(r?.message ?? 'Falha ao enviar alerta de teste.');
      onClose();
    },
  });
  return (
    <Modal open={open} onClose={onClose} size="sm" title="Teste de Alerta por E-mail"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={test.isPending} disabled={!email.trim()} onClick={() => test.mutate(email.trim())}>Enviar</Button></>}>
      <Input label="Endereço de e-mail para receber a prova de alerta" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
    </Modal>
  );
}
