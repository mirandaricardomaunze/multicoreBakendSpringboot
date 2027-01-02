/** Campos de formulário (Input, Select, Textarea, Checkbox, Switch, SearchInput) e regras de largura responsiva. */
import { forwardRef, useId, type CSSProperties, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes, type TextareaHTMLAttributes } from 'react';
import { HiOutlineXMark, HiOutlineMagnifyingGlass, HiOutlineExclamationTriangle } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { enumLabelOrNull } from '@/lib/enumLabels';

interface FieldWrap { label?: ReactNode; hint?: ReactNode; error?: ReactNode; containerClassName?: string }
/**
 * Larguras fixas (w-40, w-64, w-[220px]…) só valem a partir de `sm`: em telemóvel o campo cresce e partilha a linha
 * (dois por linha) — os filtros deixam de ficar estreitos ou a sair do ecrã.
 */
const FIXED_W = /(^|\s)(w-(?:2[48]|3[26]|4[048]|5[26]|60|64|72|80|96))(?=\s|$)/g;
/** Classes escritas por extenso para o Tailwind as gerar (não construir nomes de classe dinamicamente). */
const SM_W: Record<string, string> = {
  'w-24': 'sm:w-24',
  'w-28': 'sm:w-28',
  'w-32': 'sm:w-32',
  'w-36': 'sm:w-36',
  'w-40': 'sm:w-40',
  'w-44': 'sm:w-44',
  'w-48': 'sm:w-48',
  'w-52': 'sm:w-52',
  'w-56': 'sm:w-56',
  'w-60': 'sm:w-60',
  'w-64': 'sm:w-64',
  'w-72': 'sm:w-72',
  'w-80': 'sm:w-80',
  'w-96': 'sm:w-96',
};
function fluidWidth(cls: string | undefined, full = false): string | undefined {
  if (!cls || !FIXED_W.test(cls)) return cls;
  FIXED_W.lastIndex = 0;
  return cls.replace(FIXED_W, (_m, sp: string, w: string) => full ? `${sp}w-full ${SM_W[w]}` : `${sp}min-w-[8.5rem] flex-1 basis-[8.5rem] sm:flex-none sm:basis-auto ${SM_W[w]}`);
}
/** Com rótulo, a largura pedida no campo passa para o contentor (é ele o item da linha). */
function splitWidth(cls: string | undefined): [string, string | undefined] {
  if (!cls) return ["", cls];
  const ws: string[] = []; const rest = cls.replace(FIXED_W, (_m, sp: string, w: string) => { ws.push(w); return sp; });
  FIXED_W.lastIndex = 0;
  return [ws.join(" "), rest.trim() || undefined];
}

function Wrap({ label, hint, error, containerClassName, children, required, id }: FieldWrap & { children: ReactNode; required?: boolean; id: string }) {
  if (!label && !hint && !error) return <>{children}</>;
  return (
    <div className={cn('min-w-0 space-y-1', fluidWidth(containerClassName))}>
      {label && <label htmlFor={id} className="block text-xs font-semibold text-muted">{label}{required && <span className="ml-0.5 text-red-500">*</span>}</label>}
      {children}
      {error ? <p className="flex items-center gap-1 text-xs font-medium text-red-600 dark:text-red-400"><HiOutlineExclamationTriangle className="h-3.5 w-3.5" />{error}</p>
        : hint ? <p className="text-xs text-muted">{hint}</p> : null}
    </div>
  );
}

export type InputProps = InputHTMLAttributes<HTMLInputElement> & FieldWrap;
export const Input = forwardRef<HTMLInputElement, InputProps>(function Input({ label, hint, error, containerClassName, className, id, ...rest }, ref) {
  const auto = useId(); const fid = id ?? auto;
  const isCheck = rest.type === 'checkbox' || rest.type === 'radio';
  const wrapped = !!(label || hint || error);
  const [w, cls] = isCheck || !wrapped ? ['', className] : splitWidth(className);
  return (
    <Wrap {...{ label, hint, error }} containerClassName={cn(w, containerClassName)} required={rest.required} id={fid}>
      <input ref={ref} id={fid}
        className={cn(isCheck ? 'h-4 w-4 rounded border-line text-brand-600 focus:ring-brand-500' : 'field', error && 'border-red-500 focus:border-red-500 focus:ring-red-500/15', rest.type === 'number' && 'tabular', isCheck ? cls : fluidWidth(cls))}
        {...rest} />
    </Wrap>
  );
});

export type SelectProps = SelectHTMLAttributes<HTMLSelectElement> & FieldWrap & {
  options?: Array<{ value: string | number; label: string }>; placeholder?: string;
};
/** Options longer than this do not fit one form cell (`.field-long` in index.css gives them two). */
const LONG_OPTION = 17;

export const Select = forwardRef<HTMLSelectElement, SelectProps>(function Select({ label, hint, error, containerClassName, className, options, placeholder, children, id, ...rest }, ref) {
  const auto = useId(); const fid = id ?? auto;
  const [w, cls] = label || hint || error ? splitWidth(className) : ['', className];
  const long = options?.some((o) => String(o.label).length > LONG_OPTION);
  return (
    <Wrap {...{ label, hint, error }} containerClassName={cn(w, long && 'field-long', containerClassName)} required={rest.required} id={fid}>
      <select ref={ref} id={fid} className={cn('field cursor-pointer pr-8', error && 'border-red-500', fluidWidth(cls))}
        // A long option is cut by the field: the full text shows as a hint.
        onMouseEnter={(e) => { if (!rest.title) e.currentTarget.title = e.currentTarget.selectedOptions[0]?.text ?? ''; }} {...rest}>
        {placeholder !== undefined && <option value="">{placeholder}</option>}
        {options?.map((o) => <option key={String(o.value)} value={o.value}>{enumLabelOrNull(o.label) ?? o.label}</option>)}
        {children}
      </select>
    </Wrap>
  );
});

export type TextareaProps = TextareaHTMLAttributes<HTMLTextAreaElement> & FieldWrap;
export const Textarea = forwardRef<HTMLTextAreaElement, TextareaProps>(function Textarea({ label, hint, error, containerClassName, className, id, ...rest }, ref) {
  const auto = useId(); const fid = id ?? auto;
  return <Wrap {...{ label, hint, error, containerClassName }} required={rest.required} id={fid}><textarea ref={ref} id={fid} className={cn('field min-h-[84px] resize-y', error && 'border-red-500', className)} {...rest} /></Wrap>;
});

export function Checkbox({ label, checked, onChange, disabled, hint }: { label: ReactNode; checked: boolean; onChange: (v: boolean) => void; disabled?: boolean; hint?: ReactNode }) {
  return (
    <label className={cn('inline-flex cursor-pointer items-start gap-2.5 text-sm', disabled && 'cursor-not-allowed opacity-60')}>
      <input type="checkbox" className="mt-0.5 h-4 w-4 shrink-0 cursor-pointer rounded border-line text-brand-600 focus:ring-2 focus:ring-brand-500/30"
        checked={checked} disabled={disabled} onChange={(e) => onChange(e.target.checked)} />
      <span><span className="text-fg">{label}</span>{hint && <span className="block text-xs text-muted">{hint}</span>}</span>
    </label>
  );
}

/** Interruptor — para opções ligar/desligar (ex.: facturação automática). */
export function Switch({ checked, onChange, label, disabled }: { checked: boolean; onChange: (v: boolean) => void; label?: ReactNode; disabled?: boolean }) {
  return (
    <label className={cn('inline-flex cursor-pointer items-center gap-2.5 text-sm', disabled && 'cursor-not-allowed opacity-60')}>
      <button type="button" role="switch" aria-checked={checked} disabled={disabled} onClick={() => onChange(!checked)}
        className={cn('relative h-5 w-9 shrink-0 rounded-full transition-colors', checked ? 'bg-brand-500' : 'bg-slate-300 dark:bg-slate-600')}>
        <span className={cn('absolute top-0.5 h-4 w-4 rounded-full bg-white shadow transition-transform', checked ? 'translate-x-[18px]' : 'translate-x-0.5')} />
      </button>
      {label}
    </label>
  );
}

export function SearchInput({ value, onChange, placeholder = 'Pesquisar…', className, autoFocus }: { value: string; onChange: (v: string) => void; placeholder?: string; className?: string; autoFocus?: boolean }) {
  return (
    // Grows into the free space of its row until its own hint fits, without pushing the buttons to another line.
    <div className={cn('search-field relative min-w-0 sm:max-w-[max(18rem,var(--hint-w))] sm:grow', fluidWidth(className, true))}
      style={{ '--hint-w': `${(placeholder.length * 0.5 + 5.75).toFixed(1)}rem` } as CSSProperties}>
      <HiOutlineMagnifyingGlass className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
      <input value={value} onChange={(e) => onChange(e.target.value)} placeholder={placeholder} title={value ? undefined : placeholder} autoFocus={autoFocus} className="field pl-9 pr-8" />
      {value && (
        <button type="button" onClick={() => onChange('')} aria-label="Limpar" className="absolute right-2 top-1/2 -translate-y-1/2 rounded p-0.5 text-muted hover:bg-chrome-fill hover:text-fg">
          <HiOutlineXMark className="h-4 w-4" />
        </button>
      )}
    </div>
  );
}
