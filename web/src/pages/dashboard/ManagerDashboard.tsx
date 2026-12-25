/** Painel executivo e operacional — equivalente a DashboardPanel (Visão Geral, Operações, Rentabilidade). */
import { useState, type ReactNode } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  HiArrowPath, HiOutlineBanknotes, HiOutlineBuildingLibrary, HiOutlineCalculator, HiOutlineCalendarDays, HiOutlineChartBar,
  HiOutlineChartPie, HiOutlineCheckCircle, HiOutlineChevronRight, HiOutlineClipboardDocumentCheck, HiOutlineCog6Tooth,
  HiOutlineCube, HiOutlineCurrencyDollar, HiOutlineDocumentText, HiOutlineExclamationTriangle, HiOutlineLifebuoy,
  HiOutlineReceiptPercent, HiOutlineShieldCheck, HiOutlineShoppingCart, HiOutlineTruck, HiOutlineUserGroup, HiOutlineWrenchScrewdriver,
  HiOutlineArrowTrendingUp, HiOutlineArrowTrendingDown, HiOutlineFlag,
} from 'react-icons/hi2';
import { Badge, Button, Card, ErrorState, KpiCard, Loading, PageHeader, Tabs, useTab, type Tone } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { useSession } from '@/auth/session';
import { dashboardApi } from '@/api/modules/dashboard';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import { cn } from '@/lib/cn';
import { fetchDashboardData, EXPIRY_ALERT_DAYS, type DashboardData } from './data';
import { activityHint, formatPercentage, hasComparison, PERIODS, plural, type PeriodFilter } from './period';
import { hasData, ShareBarChart, SimpleBarChart } from './charts';

const BLUE = '#2563eb', GREEN = '#059669', AMBER = '#d97706', MUTED = '#94a3b8', PURPLE = '#8b5cf6';

export default function ManagerDashboard() {
  const companyId = useSession((s) => s.activeCompanyId) ?? 0;
  const displayName = useSession((s) => s.displayName ?? s.username ?? '');
  /** Abre no mês para o painel ter significado antes da primeira venda do dia (DASHBOARD_APRESENTACAO_SPEC). */
  const [period, setPeriod] = useState<PeriodFilter>('ESTE_MES');
  const [tab, setTab] = useTab('overview');
  const data = useApi(['dashboard', 'data', period], () => fetchDashboardData(period, companyId));

  return (
    <>
      <PageHeader title={`Olá, ${displayName}`} subtitle="Visão geral das operações, vendas e fluxo financeiro." icon={<HiOutlineChartPie />}
        actions={(
          <>
            <Button variant="ghost" size="sm" icon={<HiArrowPath />} onClick={() => data.refetch()} loading={data.isFetching}>Actualizar</Button>
            <div className="inline-flex max-w-full overflow-x-auto rounded-lg border border-hairline bg-surface [scrollbar-width:none]">
              {PERIODS.map((p) => (
                <button key={p.id} type="button" onClick={() => setPeriod(p.id)}
                  className={cn('shrink-0 whitespace-nowrap px-3 py-1.5 text-sm font-medium transition-colors',
                    period === p.id ? 'bg-brand-50 text-brand-700 dark:bg-brand-900/40 dark:text-brand-100' : 'text-slate-600 hover:bg-slate-50 dark:text-slate-300 dark:hover:bg-slate-800')}>
                  {p.label}
                </button>
              ))}
            </div>
          </>
        )} />
      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'overview', label: 'Visão Geral & Gráficos', icon: <HiOutlineChartPie /> },
        { id: 'operations', label: 'Operações', icon: <HiOutlineCog6Tooth /> },
        { id: 'profit', label: 'Rentabilidade & Resultados', icon: <HiOutlineCurrencyDollar /> },
      ]} />
      {data.isLoading ? <Loading /> : data.error ? <ErrorState error={data.error} onRetry={() => data.refetch()} /> : data.data && (
        tab === 'operations' ? <OperationsTab data={data.data} companyId={companyId} />
          : tab === 'profit' ? <ProfitTab data={data.data} />
            : <OverviewTab data={data.data} />
      )}
    </>
  );
}

/* ───────────────────────── Elementos ───────────────────────── */

function NavKpi({ to, title, ...kpi }: { to: string; title: string; label: ReactNode; value: ReactNode; hint?: ReactNode; icon: ReactNode; tone?: Tone }) {
  const navigate = useNavigate();
  return (
    <button type="button" title={title} onClick={() => navigate(`/${to}`)} className="text-left transition-transform hover:-translate-y-0.5">
      <KpiCard {...kpi} />
    </button>
  );
}

function TrendBadge({ value, label }: { value: number | null; label: string }) {
  if (!hasComparison(label)) return null;
  if (value == null) return <span className="ml-1 text-xs font-normal text-muted">sem dados para comparar</span>;
  if (value === 0) return <span className="ml-1 text-xs font-semibold text-muted">{formatPercentage(0)} {label}</span>;
  const up = value > 0;
  return (
    <span className={cn('ml-1 inline-flex items-center gap-0.5 text-xs font-semibold', up ? 'text-emerald-600' : 'text-red-600')}>
      {up ? <HiOutlineArrowTrendingUp /> : <HiOutlineArrowTrendingDown />}{formatPercentage(value)} {label}
    </span>
  );
}

function Grid({ children, cols = 2 }: { children: ReactNode; cols?: 2 | 4 }) {
  return <div className={cn('mb-4 grid grid-cols-1 gap-4', cols === 2 ? 'lg:grid-cols-2' : 'sm:grid-cols-2 xl:grid-cols-4')}>{children}</div>;
}

/* ───────────────────────── Visão geral ───────────────────────── */

function OverviewTab({ data: d }: { data: DashboardData }) {
  const navigate = useNavigate();
  const direct = Math.max(0, d.totalSales - d.posSalesAmount);
  const vatDirection = d.netVat >= 0 ? 'A pagar' : 'A recuperar';
  const pending = [
    { label: 'Aprovações', hint: 'À espera da sua decisão', icon: <HiOutlineClipboardDocumentCheck />, count: d.approvalCount, to: 'approvals', tone: 'text-amber-600 bg-amber-50 dark:bg-amber-900/30' },
    { label: 'Tickets abertos', hint: 'Pedidos de clientes por responder', icon: <HiOutlineLifebuoy />, count: d.ticketCount, to: 'crm', tone: 'text-blue-600 bg-blue-50 dark:bg-blue-900/30' },
    { label: 'Stock baixo', hint: 'Artigos abaixo do mínimo', icon: <HiOutlineCube />, count: d.lowStockCount, to: 'stock', tone: 'text-red-600 bg-red-50 dark:bg-red-900/30' },
  ];
  return (
    <>
      <Grid cols={4}>
        <NavKpi to="financeiro" title="Abrir Tesouraria" label="Saldo de Tesouraria" value={fmtMoney(d.totalBalance)} hint="Saldo actual de caixa e bancos" icon={<HiOutlineBuildingLibrary />} tone="blue" />
        <NavKpi to="comercial" title="Abrir Vendas & Faturação" label="Faturação Total" icon={<HiOutlineDocumentText />} tone="blue"
          value={<>{fmtMoney(d.totalSales)}<TrendBadge value={d.salesTrendPercent} label={d.compLabel} /></>}
          hint={activityHint(d.totalSales, d.previousSales, d.compLabel, `Valor médio: ${fmtMoney(d.salesAvgTicket)}/venda`)} />
        <NavKpi to="pos" title="Abrir Ponto de Venda" label="Vendas POS" icon={<HiOutlineCalculator />} tone="green"
          value={<>{fmtMoney(d.posSalesAmount)}<TrendBadge value={d.posTrendPercent} label={d.compLabel} /></>}
          hint={activityHint(d.posSalesAmount, d.previousPosSales, d.compLabel, `${plural(d.posSalesCount, 'venda', 'vendas')} · média: ${fmtMoney(d.posAvgTicket)}`)} />
        <NavKpi to="fiscal" title="Abrir Área Fiscal" label="IVA do Período" value={fmtMoney(Math.abs(d.netVat))} icon={<HiOutlineReceiptPercent />} tone="green"
          hint={`${vatDirection} · Liquidado: ${fmtMoney(d.outputVat)} | Dedutível: ${fmtMoney(d.inputVat)}`} />
      </Grid>
      <Grid>
        <Card title="Operações e Pendências">
          {pending.every((p) => p.count <= 0) ? (
            <div className="flex flex-col items-center gap-1 py-8 text-center">
              <HiOutlineCheckCircle className="h-9 w-9 text-emerald-500" />
              <div className="font-semibold">Tudo em dia</div>
              <div className="text-xs text-muted">Sem aprovações, tickets ou stock baixo por tratar.</div>
            </div>
          ) : (
            <div className="space-y-2">
              {pending.map((p) => (
                <button key={p.label} type="button" onClick={() => navigate(`/${p.to}`)} title={`Abrir ${p.label.toLowerCase()}`}
                  className="flex w-full items-center gap-3 rounded-lg bg-thead px-3 py-2.5 text-left hover:bg-slate-100 dark:hover:bg-slate-800">
                  <span className={cn('flex h-9 w-9 items-center justify-center rounded-full text-lg', p.count > 0 ? p.tone : 'bg-slate-100 text-muted dark:bg-slate-800')}>{p.icon}</span>
                  <span className="min-w-0 flex-1">
                    <span className="block text-sm font-semibold">{p.label}</span>
                    <span className="block text-xs text-muted">{p.count > 0 ? p.hint : 'Nada por tratar'}</span>
                  </span>
                  <span className="text-lg font-bold">{p.count}</span>
                  <HiOutlineChevronRight className="text-muted" />
                </button>
              ))}
            </div>
          )}
        </Card>
        <Card>
          <SimpleBarChart title="Vendas, Compras e IVA" data={[
            { label: 'Vendas', value: d.totalSales, color: BLUE },
            { label: 'Compras', value: d.totalPurchases, color: BLUE },
            { label: 'IVA', value: Math.abs(d.netVat), color: BLUE },
          ]} />
        </Card>
      </Grid>
      {hasData([d.totalSales, d.totalPurchases, d.posSalesAmount]) && (
        <Grid>
          <Card><ShareBarChart title="Vendas por Canal (POS vs Faturas)" data={[
            { label: 'Balcão POS', value: d.posSalesAmount, color: GREEN },
            { label: 'Faturas Comerciais', value: direct, color: BLUE },
          ]} /></Card>
          <Card><ShareBarChart title="Estrutura Financeira (Receita, Compras, IVA)" data={[
            { label: 'Receitas Vendas', value: d.totalSales, color: BLUE },
            { label: 'Compras Stock', value: d.totalPurchases, color: MUTED },
            { label: 'IVA Líquido', value: Math.abs(d.netVat), color: AMBER },
          ]} /></Card>
        </Grid>
      )}
      <Grid>
        <Card title="Top 5 Produtos">
          {d.topProducts.length === 0 ? <p className="py-8 text-center text-sm text-muted">Sem vendas de artigos no período.</p> : (
            <ol className="space-y-3">
              {d.topProducts.map((p, i) => (
                <li key={p.name}>
                  <div className="mb-1 flex justify-between gap-2 text-sm">
                    <span className="truncate"><span className="mr-2 font-bold text-muted">{i + 1}.</span>{p.name}</span>
                    <span className="whitespace-nowrap font-semibold">{fmtMoney(p.revenue)}</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="h-2 flex-1 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                      <div className="h-full rounded-full bg-brand-600" style={{ width: `${p.percent}%` }} />
                    </div>
                    <span className="w-28 text-right text-xs text-muted">{fmtNumber(p.quantity)} un · {p.percent.toFixed(1).replace('.', ',')}%</span>
                  </div>
                </li>
              ))}
            </ol>
          )}
        </Card>
        <Card title="Actividade Recente">
          {d.recentActivities.length === 0 ? <p className="py-8 text-center text-sm text-muted">Sem actividade recente.</p> : (
            <ul className="divide-y divide-hairline">
              {d.recentActivities.map((a) => (
                <li key={a.id} className="flex items-center gap-3 py-2">
                  <span className={cn('flex h-8 w-8 items-center justify-center rounded-full', a.kind === 'invoice' ? 'bg-blue-50 text-blue-600 dark:bg-blue-900/30' : 'bg-emerald-50 text-emerald-600 dark:bg-emerald-900/30')}>
                    {a.kind === 'invoice' ? <HiOutlineDocumentText /> : <HiOutlineShoppingCart />}
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-sm font-medium">{a.title}</span>
                    <span className="block truncate text-xs text-muted">{a.subtitle}</span>
                  </span>
                  <span className="text-xs text-muted">{a.date ? fmtDate(a.date) : 'Hoje'}</span>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </Grid>
    </>
  );
}

/* ───────────────────────── Operações ───────────────────────── */

function OperationsTab({ data: d, companyId }: { data: DashboardData; companyId: number }) {
  return (
    <>
      <Grid cols={4}>
        <NavKpi to="approvals" title="Abrir Aprovações" label="Aprovações Pendentes" value={plural(d.approvalCount, 'pedido', 'pedidos')} icon={<HiOutlineClipboardDocumentCheck />} tone="amber" />
        <NavKpi to="crm" title="Abrir CRM & Assistência" label="Suporte CRM / Assistências" value={plural(d.ticketCount, 'aberto', 'abertos')} icon={<HiOutlineLifebuoy />} tone="slate" />
        <NavKpi to="stock" title="Abrir Gestão de Stock" label="Alertas de Stock" value={plural(d.lowStockCount, 'artigo', 'artigos')} hint="Qtd < 5 un no armazém" icon={<HiOutlineExclamationTriangle />} tone="red" />
        <NavKpi to="stock" title="Abrir Gestão de Lotes / Stock" label="Alertas de Validade" value={plural(d.expiringCount, 'lote', 'lotes')} icon={<HiOutlineCalendarDays />} tone="amber"
          hint={d.expiringCount ? `${plural(d.expiredCount, 'vencido', 'vencidos')} · ${d.soonCount} a vencer` : `Vencimento até ${EXPIRY_ALERT_DAYS} dias`} />
      </Grid>
      <StrategicPulse companyId={companyId} />
      <OperationalPulse />
    </>
  );
}

function PillarCard({ title, icon, value, sub, action, to, tone }: { title: string; icon: ReactNode; value: ReactNode; sub: ReactNode; action: string; to: string; tone: string }) {
  const navigate = useNavigate();
  return (
    <div className="card flex flex-col gap-2 p-4">
      <div className={cn('flex items-center gap-2 text-xs font-semibold uppercase tracking-wide', tone)}>{icon}{title}</div>
      <div className="text-xl font-bold">{value}</div>
      <div className="min-h-[2rem] text-xs text-muted">{sub}</div>
      <Button size="sm" variant="outline" onClick={() => navigate(`/${to}`)}>{action}</Button>
    </div>
  );
}

function StrategicPulse({ companyId }: { companyId: number }) {
  const settle = <T,>(p: Promise<T>) => p.then((v) => v ?? null).catch(() => null);
  const q = useApi(['dashboard', 'strategic'], async () => {
    const [forensic, forecast, credit, goals] = await Promise.all([
      settle(dashboardApi.getForensicSummary()), settle(dashboardApi.getCashFlowForecast()),
      settle(dashboardApi.getCreditRiskSummary()), settle(dashboardApi.getActiveGoalsSummary(companyId)),
    ]);
    return { forensic, forecast, credit, goals };
  });
  const s = q.data;
  const f = s?.forensic, fc = s?.forecast, cr = s?.credit;
  const goals = s?.goals ?? [];
  const target = goals.reduce((a, g) => a + Number(g.targetRevenue ?? 0), 0);
  const achieved = goals.reduce((a, g) => a + Number(g.currentRevenue ?? 0), 0);
  const atRisk = (cr?.criticalRiskCount ?? 0) + (cr?.highRiskCount ?? 0);
  return (
    <Card className="mb-4" title="Pulso Estratégico da Empresa" actions={<Button size="xs" variant="ghost" icon={<HiArrowPath />} loading={q.isFetching} onClick={() => q.refetch()}>Actualizar</Button>}>
      {q.isLoading ? <Loading /> : (
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <PillarCard title="Compliance & Fraude" icon={<HiOutlineShieldCheck />} tone="text-red-600" to="auditoria_forense" action="Dossiê Forense"
            value={f?.complianceScore ?? '—'}
            sub={!f ? 'Auditoria forense indisponível' : f.criticalCount === 0 && f.suspiciousCount === 0 ? 'Nenhum desvio nos registos de auditoria'
              : `${f.criticalCount} ${f.criticalCount === 1 ? 'crítica' : 'críticas'} · ${f.suspiciousCount} ${f.suspiciousCount === 1 ? 'suspeita' : 'suspeitas'}`} />
          <PillarCard title="Liquidez Previsional 30D" icon={<HiOutlineChartBar />} tone="text-blue-600" to="financeiro" action="Fluxo Previsional"
            value={fmtMoney(fc?.netProjectedPosition ?? 0)}
            sub={!fc ? 'Sem projecção disponível' : fc.alert?.status?.toUpperCase() === 'CRITICAL' ? 'Alerta: Défice de tesouraria previsto' : 'Posição líquida a 30 dias estável'} />
          <PillarCard title="Risco de Crédito em Mora" icon={<HiOutlineUserGroup />} tone="text-amber-600" to="clientes" action="Matriz de Risco"
            value={fmtMoney(cr?.totalOverdue ?? 0)}
            sub={!cr ? 'Risco de crédito indisponível' : atRisk === 0 ? 'Nenhum cliente em mora' : `${atRisk} ${atRisk === 1 ? 'cliente em mora' : 'clientes em mora'}`} />
          <PillarCard title="Metas Comerciais" icon={<HiOutlineFlag />} tone="text-violet-600" to="desempenho" action="Desempenho"
            value={goals.length ? `${(target > 0 ? Math.round((achieved * 1000) / target) / 10 : 0).toFixed(1).replace('.', ',')}%` : '—'}
            sub={goals.length ? `${fmtMoney(achieved)} de ${fmtMoney(target)}` : 'Sem metas activas no ciclo'} />
        </div>
      )}
    </Card>
  );
}

function OperationalPulse() {
  const q = useApi(['dashboard', 'operational-pulse'], () => dashboardApi.getOperationalPulse().catch(() => null));
  const p = q.data;
  const m = p?.manufacturing, fl = p?.fleet, rc = p?.recurring, as = p?.assets;
  return (
    <Card title="Operações e indústria" actions={<Button size="xs" variant="ghost" icon={<HiArrowPath />} loading={q.isFetching} onClick={() => q.refetch()}>Actualizar</Button>}>
      <p className="-mt-2 mb-3 text-xs text-muted">Produção, frota, contratos recorrentes e imobilizado.</p>
      {q.isLoading ? <Loading /> : (
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <PillarCard title="Manufatura & Produção" icon={<HiOutlineWrenchScrewdriver />} tone="text-blue-600" to="manufacturing" action="Chão de Fábrica"
            value={m ? `${m.plannedOrders + m.inProgressOrders} Ordens` : '0 Ordens'}
            sub={m ? `${m.inProgressOrders} em fabrico • CIP: ${fmtMoney(m.totalCipValue ?? 0)}` : 'Sem ordens activas'} />
          <PillarCard title="Frotas & Combustíveis" icon={<HiOutlineTruck />} tone="text-orange-600" to="fleet" action="Gestão de Frotas"
            value={fl ? `${fl.activeVehicles} Viaturas Activas` : '0 Viaturas'}
            sub={fl ? `30d: ${fmtNumber(fl.monthlyFuelLiters ?? 0)} L (${fmtMoney(fl.monthlyFuelCost ?? 0)})` : 'Sem viaturas'} />
          <PillarCard title="Contratos Recorrentes" icon={<HiOutlineDocumentText />} tone="text-emerald-600" to="recurring" action="Ver Contratos"
            value={rc ? `${rc.activeContracts} Contratos` : '0 Contratos'}
            sub={rc ? `MRR: ${fmtMoney(rc.monthlyRecurringRevenue ?? 0)} • ${rc.contractsDueBilling} a faturar` : 'MRR: 0,00 MT'} />
          <PillarCard title="Património & Activos" icon={<HiOutlineBuildingLibrary />} tone="text-violet-600" to="assets" action="Activos Fixos"
            value={as ? `${as.totalAssets} Activos` : '0 Activos'}
            sub={as ? `VLC: ${fmtMoney(as.netBookValue ?? 0)} • Amort. ${fmtMoney(as.accumulatedDepreciation ?? 0)}` : 'VLC: 0,00 MT'} />
        </div>
      )}
    </Card>
  );
}

/* ───────────────────────── Rentabilidade ───────────────────────── */

function ProfitTab({ data }: { data: DashboardData }) {
  const m = data.profitMetrics;
  const healthy = m.profitMarginPercent >= 30;
  const posPct = m.totalRevenue > 0 ? Math.round((m.posRevenue * 100) / m.totalRevenue) : 0;
  const invPct = m.totalRevenue > 0 ? 100 - posPct : 0;
  return (
    <Card title="Rentabilidade & Margem Bruta" actions={<Badge tone={healthy ? 'green' : 'amber'}>{m.profitMarginPercent.toFixed(1).replace('.', ',')}% Margem</Badge>}>
      <div className="mb-5 grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <KpiCard label="Receita Líquida" value={fmtMoney(m.totalRevenue)} icon={<HiOutlineChartBar />} tone="blue" />
        <KpiCard label="Custo das mercadorias" value={fmtMoney(m.totalCogs)} icon={<HiOutlineCube />} tone="slate" />
        <KpiCard label="Lucro Bruto" value={fmtMoney(m.grossProfit)} icon={<HiOutlineBanknotes />} tone="green" />
        <KpiCard label="Valor Médio por Venda" value={fmtMoney(m.averageTicket)} icon={<HiOutlineReceiptPercent />} tone="amber" />
      </div>
      <div className="space-y-3">
        {[
          { label: `Vendas POS Balcão: ${fmtMoney(m.posRevenue)} (${posPct}%)`, pct: posPct, color: BLUE },
          { label: `Faturação Directa: ${fmtMoney(m.invoiceRevenue)} (${invPct}%)`, pct: invPct, color: PURPLE },
        ].map((r) => (
          <div key={r.label}>
            <div className="mb-1 text-sm">{r.label}</div>
            <div className="h-3 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
              <div className="h-full rounded-full" style={{ width: `${r.pct}%`, background: r.color }} />
            </div>
          </div>
        ))}
      </div>
      <p className="mt-4 text-xs text-muted">Custo estimado a 65% do preço de venda quando o artigo não tem preço de custo (como no desktop).</p>
    </Card>
  );
}
