/** Cópias de Segurança e Integridade — ConfigBackupsPanel / ConfigBackupOperations do desktop (só super-admin). */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiArrowPath, HiOutlineCircleStack, HiOutlineClock, HiOutlineCodeBracket, HiOutlineShieldCheck } from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { backupApi } from '@/api/modules/backup';
import { useActiveCompany, useSession } from '@/auth/session';
import type { BackupVerificationDTO } from '@/contracts/generated';
import { fmtDateTime } from '@/lib/format';

const isPhysical = (n: string) => /\.dump(\.enc)?$/i.test(n);

function verificationSummary(v: BackupVerificationDTO) {
  if (v.companyId == null) {
    const c = v.itemCounts ?? {};
    return `Cópia física legível, criada em ${v.generatedAt}: ${c.tabelas ?? 0} tabelas, ${c.indices ?? 0} índices, ${c.sequencias ?? 0} sequências.`;
  }
  return `Cópia lógica válida da empresa ${v.companyId}, gerado em ${v.generatedAt}.`;
}

export function BackupsTab() {
  const companyId = useSession((s) => s.activeCompanyId);
  const username = useSession((s) => s.username);
  const isAdmin = useActiveCompany()?.role === 'ADMIN';
  const status = useApi(['config', 'backup', 'status'], backupApi.status);
  const files = useApi(['config', 'backup', 'files'], backupApi.files);
  const [log, setLog] = useState<string[]>([]);
  const [selected, setSelected] = useState<string | null>(null);
  const append = (m: string) => setLog((l) => [...l, m]);

  const prefix = `company_${companyId}_backup_`;
  const rows = useMemo(() => (files.data ?? []).filter((n) => n.startsWith(prefix) && /\.json(\.enc)?$/i.test(n)).map((name) => ({ name })), [files.data, prefix]);
  const refresh = () => { files.refetch(); status.refetch(); };
  const guard = (msg: string) => { if (!isAdmin) { toast.error(msg); return false; } return true; };

  const auto = useAction(() => backupApi.runAuto(), {
    invalidate: [['config', 'backup']], onSuccess: (r) => append(`${r?.success ? '[OK] ' : '[FALHA] '}${r?.message ?? ''}`),
  });
  const logical = useAction(() => backupApi.executeBackup(), {
    invalidate: [['config', 'backup'], ['config', 'audit']],
    onSuccess: (path) => { append(`>> Cópia de segurança concluída.\n>> Destino: ${path}`); toast.success(`Cópia de segurança gravada em ${path}.`); },
  });
  const physical = useAction(() => backupApi.executePhysical(), {
    invalidate: [['config', 'audit']],
    onSuccess: (r) => {
      append(`>> Cópia física concluída!\n>> Destino: ${r?.filePath}\n>> Base de dados: ${r?.database} (${Math.floor((r?.sizeBytes ?? 0) / 1024)} KB)`);
      toast.success(`Cópia física restaurável gravada em: ${r?.filePath}`);
    },
  });
  const verify = useAction((name: string) => backupApi.verify(name), {
    invalidate: [['config', 'audit']],
    onSuccess: (v) => { append(`>> ${verificationSummary(v)}`); toast.success(`Cópia de segurança ${v.fileName} verificada.`); },
  });

  const st = status.data;
  const statusText = !st ? ' ' : (() => {
    const base = st.autoEnabled ? 'Cópia automática: activa (diária)' : 'Cópia automática: desactivada';
    if (!st.lastTime) return `${base} — ainda sem execução nesta sessão.`;
    return `${base} — última: ${fmtDateTime(st.lastTime)}${st.lastSuccess ? '  [OK]' : '  [FALHOU]'}`;
  })();

  const columns: Column<{ name: string }>[] = [
    { key: 'name', header: 'Nome do Ficheiro' },
    { key: 'type', header: 'Tipo', render: (r) => <Badge tone={isPhysical(r.name) ? 'green' : 'blue'}>{isPhysical(r.name) ? 'BACKUP FÍSICO' : 'BACKUP LÓGICO'}</Badge> },
    { key: 'size', header: 'Tamanho (KB)', value: () => '—' },
  ];

  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <Card title="Gestão de Cópias de Segurança">
        <p className="text-sm text-slate-600 dark:text-slate-300">A <b>cópia lógica (.json)</b> é um retrato de verificação por empresa (auditoria). Para recuperação use a <b>cópia física (BD)</b>, restaurável.</p>
        <p className="mt-2 text-xs text-muted">{statusText}</p>
        <pre className="mt-3 h-64 overflow-auto rounded-lg bg-slate-900 p-3 text-xs text-emerald-300">{log.join('\n')}</pre>
        <div className="mt-3 flex flex-wrap justify-end gap-2">
          <Button size="sm" variant="outline" icon={<HiOutlineCodeBracket />} loading={logical.isPending} onClick={() => {
            if (!guard('Apenas administradores podem iniciar cópias manuais.')) return;
            append(`>> A iniciar cópia manual (${username})...`);
            logical.mutate(undefined, { onError: (e) => append(`>> ERRO: ${e.message}`) });
          }}>Cópia lógica (.json)</Button>
          <Button size="sm" variant="outline" icon={<HiOutlineCircleStack />} loading={physical.isPending} onClick={() => {
            if (!guard('Apenas administradores podem gerar backups físicos.')) return;
            append(`>> A iniciar cópia física da base de dados (${username})...`);
            physical.mutate(undefined, { onError: (e) => append(`>> ERRO: ${e.message}`) });
          }}>Cópia física (BD)</Button>
          <Button size="sm" icon={<HiOutlineClock />} loading={auto.isPending} onClick={() => guard('Apenas administradores podem fazer cópias de segurança.') && auto.mutate()}>Cópia automática agora</Button>
        </div>
      </Card>
      <Card title="Cópias Disponíveis" bodyClassName="p-0" actions={<>
        <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={refresh}>Actualizar</Button>
        <Button size="sm" icon={<HiOutlineShieldCheck />} loading={verify.isPending} onClick={() => {
          if (!guard('Apenas administradores podem verificar cópias.')) return;
          if (!selected) return toast.error('Seleccione uma cópia no arquivo.');
          append(`>> A verificar cópia: ${selected}`);
          verify.mutate(selected, { onError: (e) => append(`>> ERRO DE VERIFICAÇÃO: ${e.message}`) });
        }}>Verificar Cópia</Button>
      </>}>
        <DataTable columns={columns} rows={rows} loading={files.isLoading} rowKey={(r) => r.name} search={false}
          selectedKey={selected} onRowClick={(r) => setSelected(r.name)} />
      </Card>
    </div>
  );
}
