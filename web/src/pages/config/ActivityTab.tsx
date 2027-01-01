/** Perfil de Actividade — sector/ActivityProfilePanel do desktop (catálogo + PUT do perfil da empresa). */
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { HiCheckCircle, HiOutlineArrowDown, HiOutlineCheck, HiOutlineLightBulb } from 'react-icons/hi2';
import { Button, Card, Checkbox, ChoiceTile, ErrorState, Loading } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { activityApi } from '@/api/modules/activity';
import { useSession } from '@/auth/session';
import { cn } from '@/lib/cn';

export function ActivityTab() {
  const companyId = useSession((s) => s.activeCompanyId);
  const catalog = useApi(['config', 'activity-catalog'], activityApi.catalog);
  const company = useApi(['config', 'activity-company'], () => activityApi.company(companyId!), { enabled: companyId != null });
  const inUse = useApi(['config', 'activity-modules-in-use'], () => activityApi.modulesInUse(companyId!), { enabled: companyId != null });
  const [selected, setSelected] = useState<string[]>([]);
  const [hidden, setHidden] = useState<string[]>([]);
  /** A escolha feita à mão não é desfeita ao mudar de sector (docs/MODULOS_VISIVEIS_SPEC.md). */
  const [manual, setManual] = useState(false);
  const modulesRef = useRef<HTMLDivElement>(null);
  const saved = useMemo(() => company.data?.profiles ?? [], [company.data]);
  const savedHidden = useMemo(() => company.data?.hiddenModules ?? [], [company.data]);
  const chosen = company.data?.hiddenModules != null;
  const reset = useCallback(() => { setSelected(saved); setHidden(savedHidden); setManual(false); }, [saved, savedHidden]);
  useEffect(reset, [reset]);

  const modules = catalog.data?.modules ?? [];
  const suggestion = (sectors: string[]) => modules
    .filter((m) => m.optional && !inUse.data?.includes(m.code ?? '') && !m.suggestedProfiles?.some((p) => sectors.includes(p)))
    .map((m) => m.code ?? '');

  const profiles = catalog.data?.profiles ?? [];
  const caps = useMemo(() => new Map((catalog.data?.capabilities ?? []).map((c) => [c.code ?? '', c])), [catalog.data]);
  const active = useMemo(() => {
    const set = new Set<string>();
    selected.forEach((code) => profiles.find((p) => p.code === code)?.capabilities?.forEach((c) => set.add(c)));
    return [...set].sort((a, b) => (caps.get(a)?.label ?? a).localeCompare(caps.get(b)?.label ?? b, 'pt'));
  }, [selected, profiles, caps]);
  const differs = (a: string[], b: string[]) => a.length !== b.length || a.some((x) => !b.includes(x));
  const modulesChanged = differs(hidden, savedHidden);
  const changed = differs(selected, saved) || modulesChanged;

  const save = useAction((sectors: string[]) => activityApi.update(companyId!, sectors, chosen || modulesChanged ? hidden : null), {
    success: () => (selected.some((s) => !saved.includes(s))
      ? 'Perfil guardado. As categorias do sector já estão disponíveis nos produtos.' : 'Perfil de actividade guardado.'),
    invalidate: [['activity'], ['config', 'activity-company']],
  });
  const toggle = (code: string) => {
    const next = selected.includes(code) ? selected.filter((x) => x !== code) : [...selected, code];
    setSelected(next);
    if (!chosen && !manual) setHidden(suggestion(next));
  };
  const showModule = (code: string, visible: boolean) => {
    setManual(true);
    setHidden((h) => (visible ? h.filter((x) => x !== code) : [...h, code]));
  };

  if (catalog.isLoading || company.isLoading || inUse.isLoading) return <Loading />;
  const err = catalog.error ?? company.error ?? inUse.error;
  if (err) return <ErrorState error={new Error(`Não foi possível carregar o perfil de actividade. ${err.message}`)} onRetry={() => { catalog.refetch(); company.refetch(); inUse.refetch(); }} />;

  return (
    <div className="space-y-4">
      <div>
        <div className="mb-1 flex flex-wrap items-center justify-between gap-2">
          <h2 className="w-full text-lg font-semibold sm:w-auto">Perfil de Actividade da Empresa</h2>
          {modules.length > 0 && (
            <Button size="sm" variant="outline" icon={<HiOutlineArrowDown />} onClick={() => modulesRef.current?.scrollIntoView({ block: 'start' })}>
              {`Módulos do menu (${modules.length - hidden.length} de ${modules.length})`}
            </Button>
          )}
        </div>
        <p className="text-sm text-muted">Escolha o que a empresa faz. Pode combinar vários sectores, por exemplo Estaleiro e Fábrica de blocos. As capacidades de cada sector somam-se. Desligar um sector simplifica os ecrãs, mas nunca apaga dados.</p>
        {company.data && !company.data.configured && (
          <div className="mt-2 rounded-lg border border-blue-200 bg-blue-50 px-3 py-2 text-sm text-blue-700 dark:border-blue-900 dark:bg-blue-950/30 dark:text-blue-300">
            Perfil ainda não escolhido — a empresa está como Comércio geral. Escolha os sectores reais e guarde.
          </div>
        )}
      </div>
      <div className="grid gap-4 xl:grid-cols-[1fr_320px]">
        <div className="space-y-4">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2 2xl:grid-cols-3">
          {profiles.map((p) => {
            const on = selected.includes(p.code ?? '');
            return (
              <ChoiceTile key={p.code} selected={on} onClick={() => toggle(p.code ?? '')} className="flex flex-col justify-start bg-surface p-4">
                <div className="flex items-start justify-between gap-2">
                  <div className="font-semibold">{p.label}</div>
                  <HiCheckCircle className={cn('h-5 w-5 shrink-0', on ? 'text-brand-600' : 'text-slate-200 dark:text-slate-700')} />
                </div>
                <p className="mt-1 text-sm text-muted">{p.description}</p>
                <div className="mt-2 flex flex-wrap gap-1">
                  {(p.capabilities ?? []).map((c) => <span key={c} className="rounded bg-slate-100 px-1.5 py-0.5 text-[11px] text-slate-600 dark:bg-slate-800 dark:text-slate-300">{caps.get(c)?.label ?? c}</span>)}
                </div>
              </ChoiceTile>
            );
          })}
        </div>
        {modules.length > 0 && (
          <div ref={modulesRef} className="scroll-mt-4">
            <Card title="Módulos do menu">
              <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                <p className="text-sm text-muted">Desmarque o que a empresa não usa, para o menu ficar mais simples. Nada é apagado e pode voltar a marcar quando quiser.</p>
                <Button size="sm" variant="outline" icon={<HiOutlineLightBulb />} onClick={() => setHidden(suggestion(selected))}>Usar sugestão</Button>
              </div>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 2xl:grid-cols-3">
                {modules.map((m) => (
                  <Checkbox key={m.code} label={m.label} checked={!hidden.includes(m.code ?? '')} onChange={(v) => showModule(m.code ?? '', v)}
                    hint={inUse.data?.includes(m.code ?? '') ? `${m.description} Já tem registos.` : m.description} />
                ))}
              </div>
            </Card>
          </div>
        )}
        </div>
        <Card title="Capacidades activas">
          <p className="mb-3 text-xs text-muted">{selected.length} {selected.length === 1 ? 'sector' : 'sectores'} · {active.length} {active.length === 1 ? 'capacidade' : 'capacidades'}</p>
          <div className="max-h-[50vh] space-y-2 overflow-y-auto">
            {active.length === 0 ? <p className="text-sm text-muted">Nenhum sector escolhido. Escolha pelo menos um.</p> : active.map((c) => (
              <div key={c} className="flex gap-2">
                <HiCheckCircle className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
                <div><div className="text-sm font-medium">{caps.get(c)?.label ?? c}</div><div className="text-xs text-muted">{caps.get(c)?.description}</div></div>
              </div>
            ))}
          </div>
          <p className="mt-3 text-xs text-muted">{selected.length === 0 ? 'Escolha pelo menos um sector.' : changed ? 'Há alterações por guardar.' : 'Guardado.'}</p>
          <div className="mt-2 flex justify-end gap-2">
            <Button size="sm" variant="outline" disabled={!changed} onClick={reset}>Repor</Button>
            <Button size="sm" variant="success" icon={<HiOutlineCheck />} disabled={!changed || selected.length === 0} loading={save.isPending}
              onClick={() => save.mutate(selected)}>Guardar perfil</Button>
          </div>
        </Card>
      </div>
    </div>
  );
}
