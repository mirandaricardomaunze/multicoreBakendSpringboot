import { HiOutlineBuildingOffice2, HiOutlineDocumentCheck, HiOutlineLockClosed, HiOutlineShieldCheck } from 'react-icons/hi2';
import { Logo } from '@/components/ui';

const FEATURES = [
  { icon: HiOutlineBuildingOffice2, title: 'Multiempresa', text: 'Várias empresas e lojas, com troca imediata.' },
  { icon: HiOutlineShieldCheck, title: 'Seguro', text: 'Verificação em dois passos e permissões por perfil.' },
  { icon: HiOutlineDocumentCheck, title: 'Fiscal MZ', text: 'IVA, SAF-T e documentos certificados.' },
];

/** Wordmark next to the logo, shared by the brand panel and the small-screen header. */
export function LoginWordmark({ light }: { light?: boolean }) {
  return (
    <div className="flex items-center gap-3">
      <Logo size={48} className={light ? "rounded-[10px] ring-1 ring-white/15" : undefined} />
      <div className="leading-tight">
        <div className={light ? 'text-base font-extrabold tracking-[0.22em] text-white' : 'text-base font-extrabold tracking-[0.22em] text-fg'}>MULTICORE</div>
        <div className={light ? 'text-xs font-medium text-slate-400' : 'text-xs font-medium text-muted'}>ERP <span className="text-logo-orange">Profissional</span></div>
      </div>
    </div>
  );
}

/** Brand side of the sign-in screen (wide screens only), in the logo's navy and orange. */
export function LoginBrandPanel() {
  return (
    <aside className="relative hidden w-[46%] max-w-[760px] flex-col overflow-hidden bg-gradient-to-br from-logo-navy to-logo-ink p-12 text-white lg:flex xl:p-16">
      <div aria-hidden className="pointer-events-none absolute inset-0 opacity-[0.06] [background-image:radial-gradient(#ffffff_1px,transparent_1px)] [background-size:22px_22px]" />
      <div aria-hidden className="pointer-events-none absolute -bottom-48 -right-32 h-[32rem] w-[32rem] rounded-full bg-logo-orange/20 blur-3xl" />
      {/* The logo's swoosh, large and faint, ties the panel to the mark. */}
      <svg aria-hidden viewBox="40 100 180 60" className="pointer-events-none absolute -right-24 bottom-24 w-[40rem] text-logo-orange opacity-[0.14]">
        <path d="M44 150 Q152 146 216 106 Q176 168 44 150 Z" fill="currentColor" />
      </svg>

      <div className="relative"><LoginWordmark light /></div>

      <div className="relative my-auto max-w-lg py-12">
        <div className="mb-4 flex items-center gap-2 text-xs font-bold uppercase tracking-[0.2em] text-logo-orange">
          <span className="h-px w-8 bg-logo-orange" /> Gestão empresarial
        </div>
        <h2 className="text-4xl font-bold leading-[1.15] tracking-tight">
          Tudo o que o seu negócio precisa, <span className="text-logo-orange">num só sistema.</span>
        </h2>
        <p className="mt-4 text-[15px] leading-relaxed text-slate-300">
          Vendas, POS, stock, compras, tesouraria, contabilidade e recursos humanos, com os mesmos dados do programa da loja.
        </p>
        <ul className="mt-10 space-y-5">
          {FEATURES.map(({ icon: Icon, title, text }) => (
            <li key={title} className="flex items-start gap-4">
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-logo-orange/15 text-logo-orange ring-1 ring-logo-orange/30">
                <Icon className="h-5 w-5" />
              </span>
              <div><div className="font-semibold">{title}</div><div className="text-sm text-slate-400">{text}</div></div>
            </li>
          ))}
        </ul>
      </div>

      <div className="relative flex items-center justify-between border-t border-white/10 pt-6 text-xs text-slate-400">
        <span>© {new Date().getFullYear()} Multicore</span>
        <span className="flex items-center gap-1.5"><HiOutlineLockClosed className="h-3.5 w-3.5" /> Ligação cifrada</span>
      </div>
    </aside>
  );
}
