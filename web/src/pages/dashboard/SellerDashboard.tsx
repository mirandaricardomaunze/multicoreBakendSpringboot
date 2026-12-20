/** Painel do Vendedor — equivalente a SellerDashboardPanel + SellerDashboardViewCoordinator do desktop. */
import { useNavigate } from 'react-router-dom';
import {
  HiArrowPath, HiOutlineBell, HiOutlineCalculator, HiOutlineClipboardDocumentList, HiOutlineCube, HiOutlineDocumentText,
  HiOutlineShoppingBag, HiOutlineUsers, HiOutlineLockClosed, HiOutlineLockOpen,
} from 'react-icons/hi2';
import type { ReactNode } from 'react';
import { Badge, Button, Card, KpiCard, PageHeader } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { useSession } from '@/auth/session';
import { posApi } from '@/api/modules/pos';
import { dashboardApi } from '@/api/modules/dashboard';
import { fmtMoney } from '@/lib/format';

export default function SellerDashboard() {
  const navigate = useNavigate();
  const { activeCompanyId, username, displayName } = useSession();
  const companyId = activeCompanyId ?? 0;
  const snap = useApi(['dashboard', 'seller', username], async () => {
    const session = await posApi.getActiveSession(username ?? '', companyId);
    const z = session?.id ? await posApi.getZReport(session.id) : null;
    const [orders, quotations] = await Promise.all([
      dashboardApi.getPendingOrdersByCompany(companyId), dashboardApi.getOpenQuotationsByCompany(companyId),
    ]);
    return { cashOpen: !!session, sales: Number(z?.totalSales ?? 0), saleCount: z?.saleCount ?? 0, pendingOrders: orders?.length ?? 0, openQuotations: quotations?.length ?? 0 };
  });
  const s = snap.data;
  const name = displayName?.trim() || 'Vendedor';
  const go = (to: string) => navigate(`/${to}`);

  const status = snap.error ? <Badge tone="red">Não foi possível actualizar agora. Use Actualizar para tentar novamente.</Badge>
    : !s ? <Badge>A verificar sessão de caixa...</Badge>
      : s.cashOpen ? <Badge tone="green"><HiOutlineLockOpen className="mr-1" />Caixa aberto no seu nome</Badge>
        : <Badge tone="amber"><HiOutlineLockClosed className="mr-1" />Caixa fechado - abra-o antes de vender</Badge>;

  const kpi = (to: string, title: string, props: { label: string; value: ReactNode; hint: string; icon: ReactNode; tone: 'green' | 'blue' | 'amber' }) => (
    <button type="button" title={title} onClick={() => go(to)} className="text-left transition-transform hover:-translate-y-0.5"><KpiCard {...props} /></button>
  );

  return (
    <>
      <PageHeader title={`Olá, ${name}. Pronto para vender?`} subtitle="Venda rapidamente e acompanhe apenas a sua operação comercial."
        icon={<HiOutlineCalculator />}
        actions={<>{status}<Button size="sm" variant="ghost" icon={<HiArrowPath />} loading={snap.isFetching} onClick={() => snap.refetch()}>Actualizar</Button></>} />
      <div className="mb-5 grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4">
        {kpi('pos', 'Abrir o POS', { label: 'Vendas na sessão', value: fmtMoney(s?.sales ?? 0), hint: 'Apenas o seu caixa actual', icon: <HiOutlineCalculator />, tone: 'green' })}
        {kpi('pos', 'Abrir o POS', { label: 'Atendimentos', value: String(s?.saleCount ?? 0), hint: 'Vendas concluídas na sessão', icon: <HiOutlineShoppingBag />, tone: 'blue' })}
        {kpi('comercial', 'Consultar encomendas', { label: 'Encomendas pendentes', value: String(s?.pendingOrders ?? 0), hint: 'Operação comercial da empresa', icon: <HiOutlineClipboardDocumentList />, tone: 'blue' })}
        {kpi('comercial', 'Consultar cotações', { label: 'Cotações abertas', value: String(s?.openQuotations ?? 0), hint: 'Propostas que exigem seguimento', icon: <HiOutlineDocumentText />, tone: 'amber' })}
      </div>
      <Card title="Acções rápidas do vendedor">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
          <Button size="lg" variant="outline" icon={<HiOutlineCalculator className="text-emerald-600" />} onClick={() => go('pos')}>Nova venda POS</Button>
          <Button size="lg" variant="outline" icon={<HiOutlineClipboardDocumentList className="text-blue-600" />} onClick={() => go('comercial')}>Nova encomenda</Button>
          <Button size="lg" variant="outline" icon={<HiOutlineDocumentText className="text-amber-600" />} onClick={() => go('comercial')}>Nova cotação</Button>
          <Button size="lg" variant="outline" icon={<HiOutlineUsers className="text-violet-600" />} onClick={() => go('clientes')}>Pesquisar clientes</Button>
          <Button size="lg" variant="outline" icon={<HiOutlineCube className="text-cyan-600" />} onClick={() => go('pos')}>Consultar produtos</Button>
          <Button size="lg" variant="outline" icon={<HiOutlineBell className="text-orange-600" />} onClick={() => go('notifications')}>Notificações</Button>
        </div>
      </Card>
    </>
  );
}
