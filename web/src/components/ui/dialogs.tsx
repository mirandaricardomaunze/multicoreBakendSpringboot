/** Diálogos (ModernFormDialog / ModernMessageDialog): Modal, ConfirmDialog, ReasonDialog. */
import { useEffect, useRef, useState, type ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { HiOutlineXMark, HiOutlineExclamationTriangle, HiOutlineTrash, HiOutlineQuestionMarkCircle, HiOutlineCheckCircle, HiOutlineDocumentText } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { useCurrentModule } from './tokens';
import { Button } from './button';
import { Textarea } from './fields';

/* ───────────────────────── Diálogos (ModernFormDialog / ModernMessageDialog) ───────────────────────── */

let openModals = 0;
export function Modal({ open, onClose, title, children, footer, size = 'md', icon, subtitle, tone }: {
  open: boolean; onClose: () => void; title: ReactNode; children: ReactNode; footer?: ReactNode;
  size?: 'sm' | 'md' | 'lg' | 'xl' | 'full'; icon?: ReactNode; subtitle?: ReactNode; tone?: string;
}) {
  const mod = useCurrentModule();
  const closeRef = useRef(onClose);
  closeRef.current = onClose;
  useEffect(() => {
    if (!open) return;
    const h = (e: KeyboardEvent) => { if (e.key === 'Escape') { e.stopPropagation(); closeRef.current(); } };
    window.addEventListener('keydown', h);
    openModals++; document.body.style.overflow = 'hidden';
    return () => { window.removeEventListener('keydown', h); openModals--; if (!openModals) document.body.style.overflow = ''; };
  }, [open]);
  if (!open) return null;
  const w = { sm: 'sm:max-w-md', md: 'sm:max-w-2xl', lg: 'sm:max-w-4xl', xl: 'sm:max-w-6xl', full: 'sm:max-w-[95vw]' }[size];
  const c = tone ?? mod?.color ?? '#3b82f6';
  return createPortal(
    // O diálogo nunca excede a altura visível: cabeçalho e rodapé (botões) ficam fixos e só o corpo desliza.
    <div className="fixed inset-0 z-50 flex animate-fade-in items-end justify-center overflow-hidden bg-slate-950/50 backdrop-blur-[2px] sm:items-center sm:p-6"
      onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div role="dialog" aria-modal="true"
        className={cn('flex max-h-[calc(100dvh-1rem)] w-full animate-slide-up flex-col overflow-hidden rounded-t-2xl bg-surface shadow-modal sm:max-h-[calc(100dvh-3rem)] sm:animate-pop sm:rounded-2xl', w)}>
        <div className="mx-auto mt-2 h-1 w-10 shrink-0 rounded-full bg-hairline sm:hidden" />
        <div className="flex shrink-0 items-center gap-3 border-b border-hairline px-4 py-3 sm:px-5 sm:py-3.5">
          <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl text-white [&>svg]:h-[18px] [&>svg]:w-[18px]" style={{ background: `linear-gradient(135deg, ${c}, ${c}cc)` }}>
            {icon ?? mod?.icon ?? <HiOutlineDocumentText />}
          </span>
          <div className="min-w-0 flex-1">
            <h2 className="line-clamp-2 break-words text-base font-semibold leading-snug text-fg" title={typeof title === 'string' ? title : undefined}>{title}</h2>
            {subtitle && <p className="truncate text-xs text-muted">{subtitle}</p>}
          </div>
          <Button variant="ghost" size="sm" onClick={onClose} icon={<HiOutlineXMark className="!h-5 !w-5" />} aria-label="Fechar" />
        </div>
        <div className="form-flow min-h-0 flex-1 overflow-y-auto overscroll-contain px-4 py-4 sm:px-5">{children}</div>
        {footer && (
          <div className="safe-bottom relative z-[1] flex shrink-0 flex-wrap items-center justify-end gap-2 border-t border-hairline bg-surface px-4 pt-4 shadow-[0_-8px_16px_-12px_rgb(0_0_0/0.25)] sm:px-5 [&>*]:min-w-[calc(50%-0.25rem)] [&>*]:flex-1 sm:[&>*]:min-w-0 sm:[&>*]:flex-none">
            {footer}
          </div>
        )}
      </div>
    </div>,
    document.body,
  );
}

export function ConfirmDialog({ open, title, message, confirmLabel = 'Confirmar', tone = 'danger', onConfirm, onClose, loading, children }: {
  open: boolean; title: ReactNode; message?: ReactNode; confirmLabel?: string; tone?: 'danger' | 'primary' | 'success';
  onConfirm: () => void; onClose: () => void; loading?: boolean; children?: ReactNode;
}) {
  const color = tone === 'danger' ? '#ef4444' : tone === 'success' ? '#10b981' : '#3b82f6';
  const icon = tone === 'danger' ? <HiOutlineTrash /> : tone === 'success' ? <HiOutlineCheckCircle /> : <HiOutlineQuestionMarkCircle />;
  return (
    <Modal open={open} onClose={onClose} title={title} size="sm" tone={color} icon={icon}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant={tone} loading={loading} onClick={onConfirm} autoFocus>{confirmLabel}</Button></>}>
      {message && <p className="text-sm leading-relaxed text-fg/80">{message}</p>}
      {children}
    </Modal>
  );
}

/** Diálogo que pede um motivo (anulação, rejeição) — substitui JOptionPane.showInputDialog. */
export function ReasonDialog({ open, title, label = 'Motivo', confirmLabel = 'Confirmar', onConfirm, onClose, loading, required = true }: {
  open: boolean; title: ReactNode; label?: string; confirmLabel?: string; onConfirm: (reason: string) => void; onClose: () => void; loading?: boolean; required?: boolean;
}) {
  const [reason, setReason] = useState('');
  useEffect(() => { if (open) setReason(''); }, [open]);
  return (
    <Modal open={open} onClose={onClose} title={title} size="sm" tone="#ef4444" icon={<HiOutlineExclamationTriangle />}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="danger" loading={loading} disabled={required && !reason.trim()} onClick={() => onConfirm(reason.trim())}>{confirmLabel}</Button></>}>
      <Textarea label={label} value={reason} onChange={(e) => setReason(e.target.value)} autoFocus required={required} placeholder="Descreva o motivo…" />
    </Modal>
  );
}
