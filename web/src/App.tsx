import { Navigate, Route, Routes, useParams } from 'react-router-dom';
import { HiOutlineLockClosed } from 'react-icons/hi2';
import { useActiveRole, useSession } from '@/auth/session';
import LoginPage from '@/auth/LoginPage';
import AppLayout from '@/layout/AppLayout';
import CompanyPicker from '@/layout/CompanyPicker';
import LicenseGate from '@/layout/LicenseGate';
import { MODULES, pageFor, sidebarFor } from '@/layout/modules';
import { useMenuModules } from '@/layout/useMenuModules';
import { EmptyState } from '@/components/ui';

function ModuleRoute() {
  const { card = 'dashboard' } = useParams();
  const role = useActiveRole();
  const superAdmin = useSession((s) => s.superAdmin);
  const { allowed } = useMenuModules();
  if (!MODULES[card]) return <EmptyState title="Página não encontrada" />;
  // A module outside the profile's menu (typed in the address bar or an old link) would open with its lists failing
  // with 403 and showing zeros and "Sem registos": say plainly that the profile has no access instead.
  if (!sidebarFor(role, superAdmin).some((s) => s.cards.includes(card))) {
    return <EmptyState icon={<HiOutlineLockClosed />} title="Sem permissão para ver esta página"
      description={`O seu perfil não dá acesso a ${MODULES[card].title}. Peça a um Gestor ou Administrador.`} />;
  }
  if (!allowed.has(card)) {
    return <EmptyState title={MODULES[card].title} description="Este módulo não está activo nesta empresa. Um Gestor ou Administrador pode ligá-lo em Configurações › Perfil de Actividade." />;
  }
  const Page = pageFor(card);
  if (!Page) return <EmptyState title={MODULES[card].title} description="Este módulo ainda não está disponível na versão web." />;
  return <Page />;
}

export default function App() {
  const token = useSession((s) => s.token);
  const superAdmin = useSession((s) => s.superAdmin);
  const activeCompanyId = useSession((s) => s.activeCompanyId);
  if (!token) return <LoginPage />;
  if (!superAdmin && activeCompanyId == null) return <CompanyPicker />;
  return (
    <LicenseGate>
    <Routes>
      <Route element={<AppLayout />}>
        <Route index element={<Navigate to={superAdmin ? '/plataforma' : '/dashboard'} replace />} />
        {/* /login (marcador ou link antigo): depois de entrar, vai para a página inicial em vez de "Página não encontrada". */}
        <Route path="login" element={<Navigate to="/" replace />} />
        <Route path=":card/*" element={<ModuleRoute />} />
      </Route>
    </Routes>
    </LicenseGate>
  );
}
