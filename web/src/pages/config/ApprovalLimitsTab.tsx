/**
 * The company's approval limits (decision 2027-01-01), the desktop's ApprovalLimitsPanel. A manager reads them; only
 * the administrator changes them, so nobody raises the limit of what they approve (PERMISSOES_PROFISSIONAIS_SPEC §6).
 */
import { useEffect, useState } from 'react';
import { HiOutlineArrowUturnLeft, HiOutlineCheck } from 'react-icons/hi2';
import { Button, Card, ErrorState, FormGrid, Input, Loading } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useIsAdmin } from '@/hooks/useAccess';
import { approvalsApi } from '@/api/modules/approvals';
import { fmtDateTime, fmtMoney } from '@/lib/format';

/** Why the pair cannot be saved, or null when it can. */
function limitsError(automatic: number, manager: number): string | null {
  if (!Number.isFinite(automatic) || automatic < 0) return 'O limite de aprovação automática não pode ser negativo.';
  if (!Number.isFinite(manager) || manager < 0) return 'O limite do Gestor não pode ser negativo.';
  if (manager < automatic) return 'O limite do Gestor não pode ser inferior ao limite de aprovação automática.';
  return null;
}

export function ApprovalLimitsTab() {
  const admin = useIsAdmin();
  const q = useApi(['approvals', 'limits'], () => approvalsApi.getLimits());
  const [automatic, setAutomatic] = useState('');
  const [manager, setManager] = useState('');
  useEffect(() => {
    if (q.data) { setAutomatic(String(q.data.autoApproveLimit ?? '')); setManager(String(q.data.managerLimit ?? '')); }
  }, [q.data]);
  const save = useAction((vars: { autoApproveLimit: number; managerLimit: number }) => approvalsApi.updateLimits(vars),
    { success: 'Limites de aprovação guardados.', invalidate: [['approvals'], ['config', 'audit']] });

  if (q.isLoading) return <Loading />;
  if (q.error || !q.data) return <ErrorState error={q.error} onRetry={() => q.refetch()} />;
  const l = q.data;
  const error = limitsError(Number(automatic), Number(manager));
  return (
    <Card title="Limites de Aprovação">
      <div className="space-y-4">
        <p className="text-sm text-slate-600 dark:text-slate-300">
          Valores totais com IVA. Uma encomenda, ou uma fatura de quem não pode aprovar faturas (o Vendedor), é aprovada
          automaticamente até ao <b>limite automático</b>; acima dele aprova um <b>Gestor</b> até ao limite do Gestor, e
          acima deste o <b>Administrador</b>. Os descontos acima de 10% pedem sempre um Gestor.
        </p>
        <FormGrid>
          <Input label="Aprovação automática até (MT)" type="number" min={0} step="0.01" value={automatic} disabled={!admin}
            onChange={(e) => setAutomatic(e.target.value)} />
          <Input label="Gestor aprova até (MT)" type="number" min={0} step="0.01" value={manager} disabled={!admin}
            onChange={(e) => setManager(e.target.value)} error={admin ? error ?? undefined : undefined} />
        </FormGrid>
        <p className="text-xs text-muted">
          {l.companyDefined
            ? <>Definidos por {l.updatedBy ?? '—'}{l.updatedAt ? ` em ${fmtDateTime(l.updatedAt)}` : ''}.</>
            : <>A empresa usa os limites de base: {fmtMoney(l.baseAutoApproveLimit)} e {fmtMoney(l.baseManagerLimit)}.</>}
          {!admin && ' Só o Administrador altera estes limites.'}
        </p>
        {admin && (
          <div className="flex justify-end gap-2">
            <Button variant="outline" icon={<HiOutlineArrowUturnLeft />}
              onClick={() => { setAutomatic(String(l.baseAutoApproveLimit)); setManager(String(l.baseManagerLimit)); }}>Repor limites de base</Button>
            <Button variant="success" icon={<HiOutlineCheck />} loading={save.isPending} disabledReason={error}
              onClick={() => save.mutate({ autoApproveLimit: Number(automatic), managerLimit: Number(manager) })}>Guardar</Button>
          </div>
        )}
      </div>
    </Card>
  );
}
