/**
 * Painel Inicial — o desktop (MainFrame) mostra o SellerDashboardPanel ao perfil SELLER e o DashboardPanel aos gestores.
 * Os restantes perfis só têm a "Área pessoal" (Painel Inicial + Notificações): na web mostra-se um painel pessoal
 * sem indicadores de gestão, que esses perfis não podem consultar.
 */
import { useNavigate } from 'react-router-dom';
import { HiOutlineBell, HiOutlineSquares2X2, HiOutlineUserCircle } from 'react-icons/hi2';
import { Button, Card, PageHeader } from '@/components/ui';
import { isManagerRole, useActiveCompany, useActiveRole, useSession } from '@/auth/session';
import { ROLE_LABELS } from '@/lib/labels';
import ManagerDashboard from './ManagerDashboard';
import SellerDashboard from './SellerDashboard';

export default function DashboardPage() {
  const role = useActiveRole();
  if (role === 'SELLER') return <SellerDashboard />;
  if (isManagerRole(role)) return <ManagerDashboard />;
  return <PersonalDashboard role={role} />;
}

function PersonalDashboard({ role }: { role: string | null }) {
  const navigate = useNavigate();
  const name = useSession((s) => s.displayName ?? s.username ?? '');
  const company = useActiveCompany();
  return (
    <>
      <PageHeader title={`Olá, ${name}`} subtitle={`${company?.name ?? ''}${role ? ` · ${ROLE_LABELS[role] ?? role}` : ''}`} icon={<HiOutlineSquares2X2 />} />
      <Card title="Área pessoal">
        <p className="mb-4 text-sm text-slate-600 dark:text-slate-300">
          O seu perfil dá acesso à área pessoal. Consulte as notificações e avisos ou os seus recibos e férias.
        </p>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Button size="lg" variant="outline" icon={<HiOutlineBell className="text-orange-600" />} onClick={() => navigate('/notifications')}>Notificações & Avisos</Button>
          <Button size="lg" variant="outline" icon={<HiOutlineUserCircle className="text-blue-600" />} onClick={() => navigate('/meu-perfil')}>Os meus recibos e férias</Button>
        </div>
      </Card>
    </>
  );
}
