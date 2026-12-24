import { Logo } from '@/components/ui';

/** Wordmark next to the logo, above the sign-in card. */
export function LoginWordmark() {
  return (
    <div className="flex items-center gap-3">
      <Logo size={44} className="rounded-[10px] ring-1 ring-white/15" />
      <div className="leading-tight">
        <div className="text-base font-extrabold tracking-[0.22em] text-white">MULTICORE</div>
        <div className="text-xs font-medium text-slate-400">ERP <span className="text-logo-orange">Profissional</span></div>
      </div>
    </div>
  );
}

/** Background of the sign-in screen, in the logo's navy, with the logo's orange swoosh large and faint. */
export function LoginBackdrop() {
  return (
    <div aria-hidden className="pointer-events-none fixed inset-0 overflow-hidden bg-gradient-to-br from-logo-navy to-logo-ink">
      <div className="absolute inset-0 opacity-[0.05] [background-image:radial-gradient(#ffffff_1px,transparent_1px)] [background-size:24px_24px]" />
      <div className="absolute -bottom-56 -right-40 h-[36rem] w-[36rem] rounded-full bg-logo-orange/15 blur-3xl" />
      <svg viewBox="40 100 180 60" className="absolute -right-32 bottom-10 w-[48rem] text-logo-orange opacity-[0.10]">
        <path d="M44 150 Q152 146 216 106 Q176 168 44 150 Z" fill="currentColor" />
      </svg>
    </div>
  );
}
