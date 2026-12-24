import { useState, type FormEvent } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import { HiOutlineLockClosed, HiOutlineShieldCheck, HiOutlineKey, HiOutlineEye, HiOutlineEyeSlash } from 'react-icons/hi2';
import { Button, Input } from '@/components/ui';
import { LoginBackdrop, LoginWordmark } from './LoginBrandPanel';
import { errorText } from '@/api/http';
import { useSession } from './session';
import { beginTwoFactorSetup, changePassword, confirmTwoFactorSetup, login } from './authApi';
import type { LoginResponse, TwoFactorSetup } from '@/contracts/generated';

type Step =
  | { kind: 'credentials' }
  | { kind: 'totp'; notice?: string }
  | { kind: 'password'; restricted: LoginResponse }
  | { kind: 'setup'; restricted: LoginResponse; setup: TwoFactorSetup };

/** Ecrã de entrada — mesmas etapas que o `LoginDialog` + `AuthApiClient.login(..., SecurityPrompts)` do desktop. */
export default function LoginPage() {
  const signIn = useSession((s) => s.signIn);
  const expiredMessage = useSession((s) => s.expiredMessage);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [step, setStep] = useState<Step>({ kind: 'credentials' });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  /**
   * Advances from a login response, like the desktop. An accepted code is spent (SC-25, SC-26): after changing the
   * password or confirming the setup we log in again without one, and the server asks for the next code.
   */
  async function proceed(res: LoginResponse, notice?: string) {
    if (res.twoFactorRequired && !res.token) { setCode(''); setStep({ kind: 'totp', notice }); return; }
    if (res.passwordChangeRequired) { setStep({ kind: 'password', restricted: res }); return; }
    if (res.twoFactorSetupRequired) {
      const setup = await beginTwoFactorSetup(res.token!);
      setStep({ kind: 'setup', restricted: res, setup });
      return;
    }
    if (!res.token) throw new Error('O servidor não devolveu uma sessão válida.');
    signIn(res);
  }

  async function run(fn: () => Promise<void>) {
    setBusy(true); setError(null);
    try { await fn(); } catch (e) { setError(errorText(e)); } finally { setBusy(false); }
  }

  const submitCredentials = (e: FormEvent) => {
    e.preventDefault();
    void run(async () => proceed(await login(username.trim(), password)));
  };
  const submitTotp = (e: FormEvent) => {
    e.preventDefault();
    void run(async () => proceed(await login(username.trim(), password, code.trim())));
  };
  const submitPassword = (e: FormEvent) => {
    e.preventDefault();
    if (step.kind !== 'password') return;
    if (newPassword !== confirmPassword) { setError('As palavras-passe não coincidem.'); return; }
    void run(async () => {
      await changePassword(step.restricted.token!, password, newPassword);
      setPassword(newPassword);
      await proceed(await login(username.trim(), newPassword));
    });
  };
  const submitSetup = (e: FormEvent) => {
    e.preventDefault();
    if (step.kind !== 'setup') return;
    void run(async () => {
      await confirmTwoFactorSetup(step.restricted.token!, code.trim());
      // The restricted session ended with the confirmation: from here only a fresh login works.
      setStep({ kind: 'totp', notice: SETUP_DONE }); setCode('');
      await proceed(await login(username.trim(), password), SETUP_DONE);
    });
  };

  const demo = import.meta.env.DEV ? DEMO_ACCOUNTS : [];
  return (
    <div className="relative flex min-h-dvh flex-col items-center justify-center px-4 py-10">
      <LoginBackdrop />
      <div className="relative w-full max-w-[400px]">
        <div className="mb-8 flex justify-center"><LoginWordmark /></div>
        {/* Cartão no tema escuro (classe dark só aqui), para combinar com o fundo azul-marinho do logótipo. */}
        <div className="dark rounded-2xl bg-white/[0.04] p-7 shadow-2xl shadow-black/40 ring-1 ring-white/10 backdrop-blur-md sm:p-8">
          <h1 className="text-xl font-bold tracking-tight text-fg">{TITLES[step.kind][0]}</h1>
          <p className="mb-6 mt-1 text-sm text-muted">{TITLES[step.kind][1]}</p>

          {expiredMessage && step.kind === 'credentials' && <div className="mb-4 rounded-xl bg-amber-50 p-3 text-sm text-amber-800 ring-1 ring-amber-600/20 dark:bg-amber-500/10 dark:text-amber-300">{expiredMessage}</div>}
          {error && <div role="alert" className="mb-4 whitespace-pre-line rounded-xl bg-red-50 p-3 text-sm text-red-700 ring-1 ring-red-600/20 dark:bg-red-500/10 dark:text-red-300">{error}</div>}

          {step.kind === 'credentials' && (
            <form onSubmit={submitCredentials} className="space-y-4">
              <Input label="Utilizador" value={username} onChange={(e) => setUsername(e.target.value)} autoFocus autoComplete="username" required />
              <PasswordField label="Palavra-passe" value={password} onChange={setPassword} autoComplete="current-password" />
              <Button type="submit" variant="logo" className="w-full" size="lg" loading={busy} icon={<HiOutlineLockClosed />}>Entrar</Button>
            </form>
          )}

          {step.kind === 'totp' && (
            <form onSubmit={submitTotp} className="space-y-4">
              {step.notice && <div role="status" className="rounded-xl bg-emerald-50 p-3 text-sm text-emerald-800 ring-1 ring-emerald-600/20 dark:bg-emerald-500/10 dark:text-emerald-300">{step.notice}</div>}
              <Input label="Código de 6 dígitos" inputMode="numeric" maxLength={8} value={code} onChange={(e) => setCode(e.target.value)} autoFocus required className="text-center font-mono text-lg tracking-[0.5em]" />
              <div className="flex gap-2">
                <Button variant="outline" onClick={() => { setStep({ kind: 'credentials' }); setCode(''); }}>Voltar</Button>
                <Button type="submit" variant="logo" className="flex-1" loading={busy} icon={<HiOutlineShieldCheck />}>Confirmar</Button>
              </div>
            </form>
          )}

          {step.kind === 'password' && (
            <form onSubmit={submitPassword} className="space-y-4">
              <PasswordField label="Nova palavra-passe" value={newPassword} onChange={setNewPassword} autoComplete="new-password" autoFocus />
              <PasswordField label="Confirmar nova palavra-passe" value={confirmPassword} onChange={setConfirmPassword} autoComplete="new-password" />
              <Button type="submit" variant="logo" className="w-full" loading={busy} icon={<HiOutlineKey />}>Guardar e entrar</Button>
            </form>
          )}

          {step.kind === 'setup' && (
            <form onSubmit={submitSetup} className="space-y-4">
              {step.setup.otpauthUri && <div className="flex justify-center rounded-xl border border-hairline bg-white p-4"><QRCodeSVG value={step.setup.otpauthUri} size={176} /></div>}
              <div className="rounded-xl bg-chrome-fill p-2.5 text-center font-mono text-sm tracking-widest text-fg">{step.setup.secret}</div>
              <Input label="Código gerado" inputMode="numeric" maxLength={8} value={code} onChange={(e) => setCode(e.target.value)} autoFocus required className="text-center font-mono text-lg tracking-[0.5em]" />
              <Button type="submit" variant="logo" className="w-full" loading={busy} icon={<HiOutlineShieldCheck />}>Activar e entrar</Button>
            </form>
          )}

          {step.kind === 'credentials' && demo.length > 0 && (
            <div className="mt-6">
              <div className="mb-2 text-center text-[10px] font-bold uppercase tracking-wider text-muted">Contas de demonstração</div>
              <div className="grid grid-cols-2 gap-2">
                {demo.map((d) => (
                  <button key={d.user} type="button" onClick={() => { setUsername(d.user); setPassword(d.pass); }}
                    className="rounded-xl border border-hairline bg-surface px-3 py-2 text-left transition hover:border-brand-500 hover:shadow-card">
                    <div className="text-sm font-semibold text-fg">{d.name}</div><div className="text-xs text-muted">{d.role}</div>
                  </button>
                ))}
              </div>
            </div>
          )}

        </div>
        <div className="mt-6 flex items-center justify-center gap-1.5 text-xs text-slate-400">
          <HiOutlineLockClosed className="h-3.5 w-3.5" /> Ligação cifrada · © {new Date().getFullYear()} Multicore
        </div>
      </div>
    </div>
  );
}

const SETUP_DONE = 'Dupla autenticação activada. Aguarde que a aplicação mostre um código novo e introduza-o.';

const TITLES: Record<Step['kind'], [string, string]> = {
  credentials: ['Iniciar sessão', 'Entre com o seu utilizador e palavra-passe.'],
  totp: ['Verificação em dois passos', 'Introduza o código da aplicação autenticadora.'],
  password: ['Nova palavra-passe', 'É obrigatório definir uma nova palavra-passe antes de continuar.'],
  setup: ['Activar dois passos', 'Leia o código QR com a aplicação autenticadora (Google ou Microsoft Authenticator).'],
};

/** Contas de demonstração do LoginDemoAccountsPanel — só em desenvolvimento. */
const DEMO_ACCOUNTS = [
  { name: 'Maria', role: 'Gestão', user: 'maria', pass: 'password' },
  { name: 'João', role: 'Caixa', user: 'joao', pass: 'password' },
  { name: 'Ana', role: 'Recursos Humanos', user: 'ana', pass: 'password' },
  { name: 'Admin', role: 'Acesso total', user: 'admin', pass: 'admin' },
];

/** Palavra-passe com mostrar/ocultar e aviso de Caps Lock (LoginCredentialsCard). */
function PasswordField({ label, value, onChange, autoComplete, autoFocus }: { label: string; value: string; onChange: (v: string) => void; autoComplete: string; autoFocus?: boolean }) {
  const [show, setShow] = useState(false);
  const [caps, setCaps] = useState(false);
  return (
    <div className="space-y-1">
      <div className="relative">
        <Input label={label} type={show ? 'text' : 'password'} value={value} onChange={(e) => onChange(e.target.value)} autoComplete={autoComplete} autoFocus={autoFocus} required className="pr-10"
          onKeyUp={(e) => setCaps(e.getModifierState('CapsLock'))} onKeyDown={(e) => setCaps(e.getModifierState('CapsLock'))} />
        <button type="button" onClick={() => setShow(!show)} aria-label={show ? 'Ocultar palavra-passe' : 'Mostrar palavra-passe'}
          className="absolute bottom-0 right-0 flex h-control w-10 items-center justify-center text-muted hover:text-fg">
          {show ? <HiOutlineEyeSlash className="h-4 w-4" /> : <HiOutlineEye className="h-4 w-4" />}
        </button>
      </div>
      {caps && <p className="text-xs font-medium text-amber-600">Caps Lock está activo.</p>}
    </div>
  );
}
