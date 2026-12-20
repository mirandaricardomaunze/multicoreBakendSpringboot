/** Metas Comerciais — performance/GoalsTab + GoalCreateDialog. */
import { useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArrowPath, HiOutlinePlus, HiOutlineXCircle } from 'react-icons/hi2';
import { Badge, Button, Checkbox, ConfirmDialog, DataTable, ErrorState, FormGrid, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSession } from '@/auth/session';
import { performanceApi } from '@/api/modules/performance';
import { BonusTypeValues, GoalPeriodValues, GoalScopeValues } from '@/contracts/generated';
import type { BonusType, CreateSalesGoalRequest, GoalPeriod, GoalScope, GoalStatus, SalesGoalDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney, firstDayOfMonth } from '@/lib/format';
import { BONUS_TYPE_LABELS, GOAL_STATUS, PERIOD_LABELS, SCOPE_LABELS, formatBonus } from './labels';

export function GoalsTab() {
  const companyId = useSession((s) => s.activeCompanyId);
  const [status, setStatus] = useState<GoalStatus | ''>('');
  const [period, setPeriod] = useState<GoalPeriod | ''>('');
  const [creating, setCreating] = useState(false);
  const [toCancel, setToCancel] = useState<SalesGoalDTO | null>(null);

  const goals = useApi(['performance', 'goals', status, period], () => performanceApi.getGoals(companyId, status || null, period || null), { enabled: companyId != null });
  const cancel = useAction((g: SalesGoalDTO) => performanceApi.cancelGoal(g.id!), {
    success: () => `Meta «${toCancel?.name}» cancelada.`, invalidate: [['performance']], onSuccess: () => setToCancel(null),
  });

  const columns: Column<SalesGoalDTO>[] = [
    { key: 'id', header: 'ID' },
    { key: 'name', header: 'Nome da Meta', render: (g) => <span className="font-medium">{g.name}</span> },
    { key: 'period', header: 'Período', render: (g) => (g.period ? PERIOD_LABELS[g.period] : 'Todos') },
    { key: 'periodStart', header: 'Início', render: (g) => fmtDate(g.periodStart) },
    { key: 'periodEnd', header: 'Fim', render: (g) => fmtDate(g.periodEnd) },
    { key: 'scope', header: 'Escopo', render: (g) => g.scopeLabel ?? g.scope ?? '—' },
    { key: 'targetRevenue', header: 'Alvo Receita (MT)', align: 'right', render: (g) => (g.targetRevenue != null ? fmtMoney(g.targetRevenue) : '-') },
    { key: 'targetMargin', header: 'Alvo Margem (MT)', align: 'right', render: (g) => (g.targetMargin != null ? fmtMoney(g.targetMargin) : '-') },
    { key: 'bonus', header: 'Prémio', render: (g) => formatBonus(g.bonusType, g.bonusValue, g.bonusCap) },
    { key: 'status', header: 'Estado', render: (g) => (g.status ? <Badge tone={GOAL_STATUS[g.status].tone}>{GOAL_STATUS[g.status].label}</Badge> : '-') },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (g) => g.status !== 'CANCELLED' && <Button size="xs" variant="ghost" icon={<HiOutlineXCircle className="text-red-600" />} onClick={() => setToCancel(g)}>Cancelar</Button>,
    },
  ];

  if (goals.error) return <ErrorState error={goals.error} onRetry={() => goals.refetch()} />;
  return (
    <>
      <DataTable columns={columns} rows={goals.data} loading={goals.isLoading} searchPlaceholder="Pesquisar metas…"
        toolbar={
          <>
            <Select value={status} onChange={(e) => setStatus(e.target.value as GoalStatus | '')} className="w-40"
              options={[{ value: '', label: 'Todas' }, ...(['ACTIVE', 'ACHIEVED', 'MISSED', 'CANCELLED'] as GoalStatus[]).map((s) => ({ value: s, label: GOAL_STATUS[s].label }))]} />
            <Select value={period} onChange={(e) => setPeriod(e.target.value as GoalPeriod | '')} className="w-36"
              options={[{ value: '', label: 'Todos' }, ...GoalPeriodValues.map((p) => ({ value: p, label: PERIOD_LABELS[p] }))]} />
            <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={() => goals.refetch()}>Actualizar</Button>
            <Button variant="success" size="sm" icon={<HiOutlinePlus />} onClick={() => setCreating(true)}>Nova Meta</Button>
          </>
        } />
      {creating && <GoalCreateDialog onClose={() => setCreating(false)} />}
      <ConfirmDialog open={!!toCancel} onClose={() => setToCancel(null)} loading={cancel.isPending}
        title="Cancelar Meta Comercial" confirmLabel="Cancelar Meta"
        message={`Tem certeza que deseja cancelar a meta '${toCancel?.name}'?`}
        onConfirm={() => toCancel && cancel.mutate(toCancel)} />
    </>
  );
}

function lastDayOfMonth(): string {
  const d = new Date();
  const last = new Date(d.getFullYear(), d.getMonth() + 1, 0);
  return `${last.getFullYear()}-${String(last.getMonth() + 1).padStart(2, '0')}-${String(last.getDate()).padStart(2, '0')}`;
}
const num = (v: string): number | null => {
  const t = v.trim().replace(/\s/g, '').replace(',', '.');
  if (!t) return null;
  const n = Number(t);
  return Number.isFinite(n) ? n : NaN;
};

function GoalCreateDialog({ onClose }: { onClose: () => void }) {
  const companyId = useSession((s) => s.activeCompanyId);
  const units = useApi(['performance', 'business-units'], () => performanceApi.getActiveBusinessUnits(companyId));
  const [name, setName] = useState('');
  const [period, setPeriod] = useState<GoalPeriod>('MONTHLY');
  const [start, setStart] = useState(firstDayOfMonth());
  const [end, setEnd] = useState(lastDayOfMonth());
  const [scope, setScope] = useState<GoalScope>('COMPANY');
  const [buId, setBuId] = useState('');
  const [seller, setSeller] = useState('');
  const [supervisor, setSupervisor] = useState('');
  const [revenue, setRevenue] = useState('');
  const [margin, setMargin] = useState('');
  const [withBonus, setWithBonus] = useState(false);
  const [bonusType, setBonusType] = useState<BonusType>('FIXED');
  const [bonusValue, setBonusValue] = useState('');
  const [bonusCap, setBonusCap] = useState('');
  const [auto, setAuto] = useState(true);

  const create = useAction((req: CreateSalesGoalRequest) => performanceApi.createGoal(req), {
    success: 'Meta criada com sucesso!', invalidate: [['performance']], onSuccess: onClose,
  });

  const showBu = scope === 'BUSINESS_UNIT' || scope === 'EMPLOYEE';
  const submit = () => {
    const values = [num(revenue), num(margin), withBonus ? num(bonusValue) : null, withBonus ? num(bonusCap) : null];
    if (values.some((v) => v !== null && Number.isNaN(v))) { toast.error('Verifique os campos inseridos: valor monetário inválido.'); return; }
    if (!start || !end) { toast.error('Verifique os campos inseridos: datas obrigatórias.'); return; }
    const bu = (units.data ?? []).find((u) => String(u.id) === buId);
    let scopeRefId: number | null = null;
    let scopeLabel: string | null = null;
    if (scope === 'BUSINESS_UNIT') {
      if (!bu) { toast.error('Por favor seleccione uma Unidade de Negócio para este escopo.'); return; }
      scopeRefId = bu.id ?? null;
      scopeLabel = `Negócio: ${bu.name}`;
    } else if (scope === 'EMPLOYEE') {
      scopeLabel = seller.trim() || 'Vendedor';
      if (bu) { scopeRefId = bu.id ?? null; scopeLabel += ` • ${bu.name}`; }
      if (supervisor.trim()) scopeLabel += ` (Resp: ${supervisor.trim()})`;
    }
    create.mutate({
      companyId, name: name.trim(), period, periodStart: start, periodEnd: end, scope, scopeRefId, scopeLabel,
      targetRevenue: values[0], targetMargin: values[1], targetMarginPct: null,
      bonusType: withBonus ? bonusType : 'FIXED', bonusValue: withBonus ? (values[2] ?? 0) : 0,
      bonusCap: withBonus ? values[3] : null, autoApplyBonus: withBonus && auto,
    });
  };

  return (
    <Modal open onClose={onClose} title="Nova Meta Comercial"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" loading={create.isPending} onClick={submit}>Criar Meta</Button></>}>
      <div className="form-flow">
        <p className="text-sm text-muted">Objectivos de venda e margem, com prémio opcional.</p>
        <Input label="Nome da Meta" required placeholder="Ex: Meta Vendas Supermercado" value={name} onChange={(e) => setName(e.target.value)} />
        <Select label="Periodicidade" required value={period} onChange={(e) => setPeriod(e.target.value as GoalPeriod)}
          options={GoalPeriodValues.map((p) => ({ value: p, label: PERIOD_LABELS[p] }))} />
        <FormGrid>
          <Input label="Data Início" type="date" required value={start} onChange={(e) => setStart(e.target.value)} />
          <Input label="Data Fim" type="date" required value={end} onChange={(e) => setEnd(e.target.value)} />
        </FormGrid>
        <Select label="Escopo da Meta" required value={scope} onChange={(e) => setScope(e.target.value as GoalScope)}
          options={GoalScopeValues.map((s) => ({ value: s, label: SCOPE_LABELS[s] }))} />
        {showBu && (
          <Select label="Unidade de Negócio / Módulo" hint="Seleccione o negócio associado" value={buId} onChange={(e) => setBuId(e.target.value)}
            options={[{ value: '', label: 'Todas as Unidades (Geral)' }, ...(units.data ?? []).map((u) => ({ value: u.id!, label: u.name ?? '' }))]} />
        )}
        {scope === 'EMPLOYEE' && (
          <FormGrid>
            <Input label="Vendedor / Colaborador" hint="Ex: Carlos Silva ou username" value={seller} onChange={(e) => setSeller(e.target.value)} />
            <Input label="Responsável de Vendas (Supervisor)" hint="Ex: Chefe de Vendas" value={supervisor} onChange={(e) => setSupervisor(e.target.value)} />
          </FormGrid>
        )}
        <FormGrid>
          <Input label="Alvo Receita (MT)" inputMode="decimal" value={revenue} onChange={(e) => setRevenue(e.target.value)} />
          <Input label="Alvo Margem Bruta (MT)" inputMode="decimal" value={margin} onChange={(e) => setMargin(e.target.value)} />
        </FormGrid>
        <Checkbox label="Atribuir Bonificação / Compensação de Vendas (Opcional)" checked={withBonus} onChange={setWithBonus} />
        <Select label="Tipo de Bónus / Comissão" disabled={!withBonus} value={bonusType} onChange={(e) => setBonusType(e.target.value as BonusType)}
          options={BonusTypeValues.map((b) => ({ value: b, label: BONUS_TYPE_LABELS[b] }))} />
        <FormGrid>
          <Input label="Valor do Bónus (MT ou %)" inputMode="decimal" disabled={!withBonus} value={bonusValue} onChange={(e) => setBonusValue(e.target.value)} />
          <Input label="Tecto Máximo Bónus (MT)" inputMode="decimal" disabled={!withBonus} value={bonusCap} onChange={(e) => setBonusCap(e.target.value)} />
        </FormGrid>
        <Checkbox label="Gerar bónus automaticamente ao atingir a meta" checked={auto} disabled={!withBonus} onChange={setAuto} />
      </div>
    </Modal>
  );
}
