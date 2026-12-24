import { Navigate, Route, Routes, useParams } from 'react-router-dom';
import { useSession } from '@/auth/session';
import LoginPage from '@/auth/LoginPage';
import AppLayout from '@/layout/AppLayout';
import CompanyPicker from '@/layout/CompanyPicker';
import LicenseGate from '@/layout/LicenseGate';
import { MODULES, pageFor } from '@/layout/modules';
import { EmptyState } from '@/components/ui';

function ModuleRoute() {
  const { card = 'dashboard' } = useParams();
  if (!MODULES[card]) return <EmptyState title="Página não encontrada" />;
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
