/**
 * Módulos do menu para quem está a usar o sistema (perfil + perfil de actividade da empresa). Fonte única para o
 * menu lateral, a pesquisa e o Guia rápido.
 */
import { useMemo } from 'react';
import { useActiveRole, useSession } from '@/auth/session';
import { http } from '@/api/http';
import { useApi } from '@/hooks/api';
import type { CompanyActivityDTO } from '@/contracts/generated';
import { MODULES, moduleEnabled, sidebarFor } from './modules';

const NONE: string[] = [];

function useCompanyActivity() {
  const companyId = useSession((s) => s.activeCompanyId);
  const superAdmin = useSession((s) => s.superAdmin);
  const role = useActiveRole();
  // O backend só deixa ler o perfil de actividade a partir de vendedor (ApiRolePolicy); os outros perfis não têm módulos sectoriais.
  const canRead = role === 'SELLER' || role === 'MANAGER' || role === 'ADMIN';
  const q = useApi(['activity', 'company'], () => http.get<CompanyActivityDTO>('/api/activity/company', { query: { companyId } }), {
    enabled: !!companyId && !superAdmin && canRead, staleTime: 5 * 60_000, retry: false,
  });
  return q.data;
}

function capabilitiesOf(activity: CompanyActivityDTO | undefined) {
  return activity?.configured ? (activity.capabilities ?? NONE) : null;
}

/** Capacidades do perfil de actividade da empresa (mostra/esconde módulos sectoriais). */
export function useCapabilities() {
  return capabilitiesOf(useCompanyActivity());
}

export function useMenuModules() {
  const role = useActiveRole();
  const superAdmin = useSession((s) => s.superAdmin);
  const activity = useCompanyActivity();
  const caps = capabilitiesOf(activity);
  const hidden = activity?.hiddenModules ?? NONE;
  const sections = useMemo(() => sidebarFor(role, superAdmin)
    .map((s) => ({ ...s, cards: s.cards.filter((c) => MODULES[c] && moduleEnabled(c, caps, hidden)) }))
    .filter((s) => s.cards.length), [role, superAdmin, caps, hidden]);
  const allowed = useMemo(() => new Set(sections.flatMap((s) => s.cards)), [sections]);
  return { sections, allowed, caps, hidden };
}
