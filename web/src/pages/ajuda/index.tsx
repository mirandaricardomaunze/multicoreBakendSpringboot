/**
 * Guia rápido — ajuda integrada de uma página (/ajuda). Mostra as regras comuns e só os módulos do perfil de quem
 * está a ver (a mesma regra do menu: useMenuModules). Pode ser impresso numa folha.
 */
import { useNavigate } from 'react-router-dom';
import { HiOutlineArrowRight, HiOutlinePrinter, HiOutlineQuestionMarkCircle } from 'react-icons/hi2';
import { Button, Card, PageHeader } from '@/components/ui';
import { MODULES } from '@/layout/modules';
import { useMenuModules } from '@/layout/useMenuModules';
import { BASICS, TOPICS } from './content';

export default function GuidePage() {
  const navigate = useNavigate();
  const { allowed } = useMenuModules();
  const topics = TOPICS.filter((t) => allowed.has(t.card) && MODULES[t.card]);
  const covered = new Set(topics.map((t) => t.card));
  const others = [...allowed].filter((c) => !covered.has(c) && c !== 'ajuda' && MODULES[c]);

  return (
    <>
      <PageHeader title="Guia rápido" subtitle="Como trabalhar no sistema — os passos principais de cada área do seu perfil"
        icon={<HiOutlineQuestionMarkCircle />}
        actions={<Button variant="outline" icon={<HiOutlinePrinter />} onClick={() => window.print()}>Imprimir guia</Button>} />

      <Card className="mb-4">
        <h2 className="mb-3 text-sm font-bold uppercase tracking-wider text-muted">Como trabalhar no sistema</h2>
        <dl className="grid grid-cols-1 gap-x-6 gap-y-3 sm:grid-cols-2 xl:grid-cols-3">
          {BASICS.map((b) => (
            <div key={b.title} className="min-w-0">
              <dt className="text-sm font-semibold text-fg">{b.title}</dt>
              <dd className="mt-0.5 text-sm text-muted">{b.text}</dd>
            </div>
          ))}
        </dl>
      </Card>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2 print:grid-cols-2">
        {topics.map((t) => {
          const m = MODULES[t.card]!;
          return (
            <Card key={t.card} className="[break-inside:avoid]">
              <div className="mb-2 flex items-center gap-2">
                <span className="grid h-8 w-8 shrink-0 place-items-center rounded-lg" style={{ color: m.color, background: `${m.color}1a` }}>{m.icon}</span>
                <h3 className="min-w-0 flex-1 truncate font-semibold text-fg">{m.title}</h3>
                <Button size="sm" variant="ghost" className="no-print" icon={<HiOutlineArrowRight />} onClick={() => navigate(`/${t.card}${m.search ?? ''}`)}>Abrir</Button>
              </div>
              <ol className="list-decimal space-y-1 pl-5 text-sm text-fg marker:text-muted">
                {t.steps.map((s) => <li key={s}>{s}</li>)}
              </ol>
            </Card>
          );
        })}
      </div>

      {others.length > 0 && (
        <Card className="mt-4 no-print">
          <h2 className="mb-2 text-sm font-bold uppercase tracking-wider text-muted">Outras áreas do seu perfil</h2>
          <p className="mb-3 text-sm text-muted">Funcionam da mesma forma: escolha a linha na tabela e use "Acções"; "Novo…" para criar.</p>
          <div className="flex flex-wrap gap-2">
            {others.map((c) => (
              <Button key={c} size="sm" variant="outline" icon={MODULES[c]!.icon} onClick={() => navigate(`/${c}${MODULES[c]!.search ?? ''}`)}>{MODULES[c]!.title}</Button>
            ))}
          </div>
        </Card>
      )}
    </>
  );
}
