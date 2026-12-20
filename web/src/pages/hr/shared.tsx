/** Utilitários partilhados pelos separadores de RH (equivalentes aos helpers de HRPanel / SensitivePrintCoordinator). */
import { useState, type ReactNode } from 'react';
import toast from 'react-hot-toast';
import { HiOutlinePrinter } from 'react-icons/hi2';
import { ActionMenu, Button, Input, Modal, Select, FormGrid } from '@/components/ui';
import { errorText, openBlob } from '@/api/http';
import { useApi } from '@/hooks/api';
import { useSession } from '@/auth/session';
import { hrEmployeesApi } from '@/api/modules/hrEmployees';
import { hrSupportApi } from '@/api/modules/hrSupport';
import type { EmployeeDTO, SensitiveDocumentType } from '@/contracts/generated';

export const HR = ['hr'] as const;
export const K = {
  employees: ['hr', 'employees'],
  payslips: ['hr', 'payslips'],
  absences: ['hr', 'absences'],
  vacations: ['hr', 'vacations'],
  expenses: ['hr', 'expenses'],
  contracts: ['hr', 'contracts'],
  deductions: ['hr', 'deductions'],
  liabilities: ['hr', 'liabilities'],
  terminations: ['hr', 'terminations'],
  timesheet: ['hr', 'timesheet'],
} as const;

export function useEmployees() {
  return useApi([...K.employees], hrEmployeesApi.getAllEmployees);
}

export const MONTHS = ['Janeiro', 'Fevereiro', 'Março', 'Abril', 'Maio', 'Junho', 'Julho', 'Agosto', 'Setembro', 'Outubro', 'Novembro', 'Dezembro'];
export const period = (month: number, year: number) => `${String(month).padStart(2, '0')}/${year}`;
export const days = (n: number | null | undefined) => {
  const v = Math.abs(n ?? 0);
  return `${v} ${v === 1 ? 'dia' : 'dias'}`;
};
export const plural = (n: number, one: string, many: string) => `${n} ${n === 1 ? one : many}`;
export const blank = (v: string | null | undefined) => (v && v.trim() ? v.trim() : null);
export const num = (v: string) => {
  const n = Number(String(v).replace(/\s/g, '').replace(',', '.'));
  return Number.isFinite(n) ? n : 0;
};

export const ABSENCE_TYPE_LABELS: Record<string, string> = {
  JUSTIFIED: 'Justificada', UNJUSTIFIED: 'Injustificada', SICK: 'Baixa médica', MATERNITY: 'Maternidade',
  OTHER: 'Outra', UNPAID_LEAVE: 'Licença sem vencimento', PENDING_JUSTIFICATION: 'Por justificar',
};
export const absenceLabel = (t?: string | null) => (t ? ABSENCE_TYPE_LABELS[t] ?? t : '—');

export const FITNESS_LABELS: Record<string, string> = { FIT: 'Apto', FIT_WITH_RESTRICTIONS: 'Apto com restrições', UNFIT: 'Inapto' };
export const fitnessLabel = (v?: string | null) => (v ? FITNESS_LABELS[v] ?? v : '—');
export function healthSituation(status?: string | null, daysUntil?: number | null) {
  switch (status) {
    case 'EXPIRED': return `Expirado há ${days(daysUntil)}`;
    case 'EXPIRING': return `Renovar em ${days(daysUntil)}`;
    case 'VALID': return 'Válido';
    default: return status ? 'Válido' : 'Não registado';
  }
}

export const ROLE_OPTIONS = [
  { value: 'EMPLOYEE', label: 'Colaborador' }, { value: 'SELLER', label: 'Vendedor' },
  { value: 'MANAGER', label: 'Gestor' }, { value: 'ADMIN', label: 'Administrador' },
];
export const roleLabel = (r?: string | null) => ROLE_OPTIONS.find((o) => o.value === r?.toUpperCase())?.label ?? (r || '—');
export const EMPLOYEE_STATUS: Record<string, string> = { ACTIVE: 'Activo', SUSPENDED: 'Suspenso', TERMINATED: 'Cessado' };

export function EmployeeSelect({ employees, value, onChange, label = 'Colaborador' }: {
  employees: EmployeeDTO[]; value: number | ''; onChange: (id: number | '') => void; label?: string;
}) {
  return (
    <Select label={label} required value={value} placeholder="Seleccione…"
      onChange={(e) => onChange(e.target.value ? Number(e.target.value) : '')}
      options={employees.map((e) => ({ value: e.id!, label: `${e.name ?? ''} — ${e.department ?? ''}` }))} />
  );
}

export function YearMonthFields({ year, month, onYear, onMonth, withMonth = true }: {
  year: number; month?: number; onYear: (y: number) => void; onMonth?: (m: number) => void; withMonth?: boolean;
}) {
  return (
    <FormGrid>
      <Input label="Ano" type="number" min={2000} max={2100} value={year} onChange={(e) => onYear(Number(e.target.value))} />
      {withMonth && onMonth && (
        <Select label="Mês" value={month} onChange={(e) => onMonth(Number(e.target.value))}
          options={MONTHS.map((m, i) => ({ value: i + 1, label: m }))} />
      )}
    </FormGrid>
  );
}

/** Pede ano/mês antes de uma acção (askPeriod do desktop). */
export function PeriodDialog({ open, title, confirmLabel = 'Continuar', onClose, onConfirm, loading, children }: {
  open: boolean; title: string; confirmLabel?: string; onClose: () => void; onConfirm: (year: number, month: number) => void; loading?: boolean; children?: ReactNode;
}) {
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  return (
    <Modal open={open} onClose={onClose} title={title} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={loading} onClick={() => onConfirm(year, month)}>{confirmLabel}</Button></>}>
      <div className="space-y-3">
        {children}
        <YearMonthFields year={year} month={month} onYear={setYear} onMonth={setMonth} />
      </div>
    </Modal>
  );
}

/**
 * Impressão de documento sensível (SensitivePrintCoordinator): a primeira via sai directamente;
 * as seguintes exigem autorização de outro gerente/administrador e ficam auditadas.
 */
export function useSensitivePrint() {
  const [pending, setPending] = useState<{ type: SensitiveDocumentType; id: number; label: string; count: number } | null>(null);
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState({ user: '', password: '', reason: '' });
  const username = useSession((s) => s.username);

  async function print(type: SensitiveDocumentType, id: number, label: string, firstPrint: () => Promise<Blob>, after?: () => void) {
    try {
      setBusy(true);
      const status = await hrSupportApi.getPrintStatus(type, id);
      if (!status || !status.printCount) {
        await openBlob(firstPrint());
        after?.();
        return;
      }
      setForm({ user: '', password: '', reason: '' });
      setPending({ type, id, label, count: status.printCount });
    } catch (e) {
      toast.error(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  async function confirmReprint() {
    if (!pending) return;
    const user = form.user.trim();
    if (!user) return toast.error('Informe o utilizador autorizador.');
    if (username && user.toLowerCase() === username.toLowerCase()) {
      return toast.error('A reimpressão exige autorização presencial de outro utilizador (gerente ou administrador). Não pode autorizar a sua própria reimpressão.');
    }
    if (!form.password) return toast.error('Informe a senha do autorizador.');
    if (!form.reason.trim()) return toast.error('Indique o motivo da reimpressão.');
    try {
      setBusy(true);
      await openBlob(hrSupportApi.reprint(pending.type, pending.id, {
        approverUsername: user, approverPassword: form.password, reason: form.reason.trim(), terminalName: 'Web',
      }));
      setPending(null);
    } catch (e) {
      toast.error(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  const dialog = (
    <Modal open={!!pending} onClose={() => setPending(null)} title="Autorizar Reimpressão" size="sm"
      footer={<><Button variant="outline" onClick={() => setPending(null)}>Cancelar</Button>
        <Button icon={<HiOutlinePrinter />} loading={busy} onClick={confirmReprint}>Autorizar e Reimprimir</Button></>}>
      <div className="form-flow">
        <p className="text-sm text-slate-600 dark:text-slate-300">A nova via ficará marcada e registada na auditoria.</p>
        <p className="text-sm"><b>Documento:</b> {pending?.label} · <b>Vias já emitidas:</b> {pending?.count}</p>
        <Input label="Outro gerente/administrador" value={form.user} onChange={(e) => setForm({ ...form, user: e.target.value })} autoComplete="off" />
        <Input label="Senha" type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} autoComplete="new-password" />
        <Input label="Motivo da reimpressão" value={form.reason} onChange={(e) => setForm({ ...form, reason: e.target.value })} />
      </div>
    </Modal>
  );
  return { print, busy, dialog };
}

/** Gráfico de barras simples (SimpleBarChart do desktop). */
export function BarChart({ title, data, format }: { title: string; data: Array<{ label: string; value: number }>; format?: (v: number) => string }) {
  const max = Math.max(1, ...data.map((d) => d.value));
  return (
    <div className="card p-4">
      <h3 className="mb-3 text-sm font-semibold text-slate-700 dark:text-slate-200">{title}</h3>
      {data.length === 0 ? (
        <div className="py-8 text-center text-sm text-muted">Sem dados</div>
      ) : (
        <div className="flex h-48 items-end gap-3">
          {data.map((d) => (
            <div key={d.label} className="flex min-w-0 flex-1 flex-col items-center gap-1">
              <span className="truncate text-[11px] text-muted">{format ? format(d.value) : d.value}</span>
              <div className="w-full max-w-16 rounded-t bg-brand-500/80" style={{ height: `${Math.max(2, (d.value / max) * 130)}px` }} title={`${d.label}: ${format ? format(d.value) : d.value}`} />
              <span className="w-full truncate text-center text-[11px] text-slate-600 dark:text-slate-400">{d.label}</span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

/** Lê um ficheiro como base64 (byte[] Java ↔ string base64 no JSON). */
export function fileToBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const r = new FileReader();
    r.onload = () => resolve(String(r.result).split(',')[1] ?? '');
    r.onerror = () => reject(r.error);
    r.readAsDataURL(file);
  });
}

/** Reduz uma imagem para o lado máximo indicado (UIHelper.readScaledImage) e devolve base64 JPEG. */
export function scaleImageToBase64(file: File, maxSide = 512): Promise<string> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      const scale = Math.min(1, maxSide / Math.max(img.width, img.height));
      const c = document.createElement('canvas');
      c.width = Math.round(img.width * scale);
      c.height = Math.round(img.height * scale);
      c.getContext('2d')?.drawImage(img, 0, 0, c.width, c.height);
      URL.revokeObjectURL(url);
      resolve(c.toDataURL('image/jpeg', 0.9).split(',')[1] ?? '');
    };
    img.onerror = () => { URL.revokeObjectURL(url); reject(new Error('Não foi possível ler a fotografia seleccionada.')); };
    img.src = url;
  });
}

export function base64ToBlob(b64: string, type = 'application/octet-stream'): Blob {
  const bin = atob(b64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return new Blob([bytes], { type });
}

export function Avatar({ photo, name, size = 64 }: { photo?: string | null; name?: string | null; size?: number }) {
  const initials = (name ?? '+').split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]!.toUpperCase()).join('') || '+';
  return photo ? (
    <img src={`data:image/jpeg;base64,${photo}`} alt={name ?? ''} className="rounded-full object-cover" style={{ width: size, height: size }} />
  ) : (
    <div className="flex items-center justify-center rounded-full bg-brand-100 font-semibold text-brand-700 dark:bg-brand-900/40 dark:text-brand-100"
      style={{ width: size, height: size, fontSize: size / 3 }}>{initials}</div>
  );
}

/**
 * Menu de acções (ActionMenuButton do desktop) — adaptador da lista de itens para o ActionMenu do kit.
 * Sem `label` é o menu de uma linha ("⋮"); com `label` é um menu de barra de ferramentas e mostra o nome,
 * para dois menus lado a lado não ficarem iguais.
 */
export function RowMenu({ label, items }: { label?: string; items: Array<{ label: string; icon?: ReactNode; onClick: () => void; danger?: boolean; hidden?: boolean }> }) {
  const visible = items.filter((i) => !i.hidden);
  if (!visible.length) return null;
  return (
    <ActionMenu compact={!label} label={label ?? 'Acções'}>
      {visible.map((i) => <Button key={i.label} icon={i.icon} variant={i.danger ? 'danger' : 'outline'} onClick={i.onClick}>{i.label}</Button>)}
    </ActionMenu>
  );
}

/** SignedInUser.isManagerOrAdmin do desktop: perfil na empresa activa (ou super-administrador). */
export function useIsManagerOrAdmin() {
  return useSession((s) => {
    if (s.superAdmin) return true;
    const role = s.companies.find((c) => c.id === s.activeCompanyId)?.role?.toUpperCase();
    return role === 'ADMIN' || role === 'MANAGER';
  });
}

/** Mensagem de erro inline dos formulários. */
export function FormError({ error }: { error: string | null }) {
  return error ? <p className="mt-3 text-sm text-red-600">{error}</p> : null;
}

/** Exporta linhas para CSV (equivalente web do "Exportar Lista" das tabelas do desktop). */
export function exportCsv(filename: string, headers: string[], rows: Array<Array<string | number | null | undefined>>) {
  const esc = (v: string | number | null | undefined) => {
    const s = v == null ? '' : String(v);
    return /[";\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  };
  const csv = '﻿' + [headers, ...rows].map((r) => r.map(esc).join(';')).join('\n');
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
  const a = document.createElement('a');
  a.href = url; a.download = filename; document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
}
