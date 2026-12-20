/** Rótulos e utilitários da consola da Plataforma (equivalentes a CompanyFormFields / UIHelper.humanRole do desktop). */
import type { CompanyLegalForm, CompanyProfile, MozambiqueProvince, PlatformCompanyDTO, VatRegime } from '@/contracts/generated';
import { ROLE_LABELS } from '@/lib/labels';

export const TENANT_ROLES = ['EMPLOYEE', 'SELLER', 'MANAGER', 'ADMIN'] as const;
export const roleLabel = (r?: string | null) => (r ? ROLE_LABELS[r] ?? r : '—');
export const ROLE_OPTIONS = TENANT_ROLES.map((r) => ({ value: r, label: roleLabel(r) }));

export const DEFAULT_TRIAL_DAYS = 30;

export const PLAN_LABELS: Record<string, string> = {
  TRIAL: 'Avaliação', BASIC: 'Básico', PRO: 'Profissional', ENTERPRISE: 'Empresarial',
};
export const PLAN_CODES = ['TRIAL', 'BASIC', 'PRO', 'ENTERPRISE'] as const;

export const PAYMENT_METHODS: Array<{ value: string; label: string }> = [
  { value: 'TRANSFERENCIA', label: 'Transferência Bancária' },
  { value: 'DINHEIRO', label: 'Numerário / Dinheiro' },
  { value: 'MPESA', label: 'M-Pesa' },
  { value: 'EMOLA', label: 'e-Mola' },
  { value: 'OUTRO', label: 'Outro Meio' },
];

export const TICKET_STATUSES: Array<{ value: string; label: string }> = [
  { value: 'OPEN', label: 'Aberto' },
  { value: 'IN_PROGRESS', label: 'Em curso' },
  { value: 'RESOLVED', label: 'Resolvido' },
  { value: 'CLOSED', label: 'Fechado' },
];

export const LEGAL_FORMS: Array<{ value: CompanyLegalForm; label: string }> = [
  { value: 'SOLE_TRADER', label: 'Empresário em nome individual' },
  { value: 'SINGLE_MEMBER_LIMITED', label: 'Sociedade unipessoal por quotas' },
  { value: 'PRIVATE_LIMITED', label: 'Sociedade por quotas' },
  { value: 'PUBLIC_LIMITED', label: 'Sociedade anónima' },
  { value: 'COOPERATIVE', label: 'Cooperativa' },
  { value: 'ASSOCIATION', label: 'Associação' },
  { value: 'OTHER', label: 'Outra' },
];

export const PROVINCES: Array<{ value: MozambiqueProvince; label: string }> = [
  { value: 'MAPUTO_CITY', label: 'Maputo Cidade' },
  { value: 'MAPUTO_PROVINCE', label: 'Maputo Província' },
  { value: 'GAZA', label: 'Gaza' },
  { value: 'INHAMBANE', label: 'Inhambane' },
  { value: 'SOFALA', label: 'Sofala' },
  { value: 'MANICA', label: 'Manica' },
  { value: 'TETE', label: 'Tete' },
  { value: 'ZAMBEZIA', label: 'Zambézia' },
  { value: 'NAMPULA', label: 'Nampula' },
  { value: 'CABO_DELGADO', label: 'Cabo Delgado' },
  { value: 'NIASSA', label: 'Niassa' },
];

export const VAT_REGIMES: Array<{ value: VatRegime; label: string }> = [
  { value: 'NORMAL', label: 'Regime normal' },
  { value: 'SIMPLIFIED', label: 'Regime simplificado' },
  { value: 'EXEMPT', label: 'Isento de IVA' },
  { value: 'ISPC', label: 'ISPC (pequenos contribuintes)' },
];

export function companyDisplayName(c: PlatformCompanyDTO): string {
  const trade = c.profile?.tradeName?.trim();
  return trade ? trade : c.name ?? '';
}

export function companyLocality(p?: CompanyProfile | null): string {
  if (!p) return '';
  const city = p.city?.trim() ?? '';
  const province = PROVINCES.find((x) => x.value === p.province)?.label ?? '';
  if (!city) return province;
  if (!province || province.toLowerCase().includes(city.toLowerCase())) return city;
  return `${city}, ${province}`;
}

/** Aceita "50000", "50000.50", "50 000,50" e "50.000,50". Devolve null quando inválido, negativo ou vazio. */
export function parseAmount(raw: string | null | undefined): number | null {
  if (raw == null) return null;
  let s = raw.replace('MT', '').replace(/[\s ]/g, '').trim();
  if (!s) return null;
  if (s.includes(',')) s = s.replace(/\./g, '').replace(',', '.');
  else if (s.indexOf('.') !== s.lastIndexOf('.')) s = s.replace(/\./g, '');
  if (!/^\d+(\.\d+)?$/.test(s)) return null;
  const v = Number(s);
  return Number.isFinite(v) && v >= 0 ? v : null;
}

export const blankToNull = (v: string | null | undefined): string | null => {
  const t = v?.trim();
  return t ? t : null;
};

export function addDays(days: number): string {
  const d = new Date(Date.now() + days * 86400000);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}
export function addMonths(months: number): string {
  const d = new Date();
  d.setMonth(d.getMonth() + months);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

/** Reduz a imagem escolhida (máx. 320 px, como o LogoPicker do desktop) e devolve PNG. */
export async function readScaledImage(file: File, maxDimension = 320): Promise<Blob | null> {
  if (!/^image\/(png|jpe?g)$/i.test(file.type)) return null;
  try {
    const bitmap = await createImageBitmap(file);
    const scale = Math.min(1, maxDimension / Math.max(bitmap.width, bitmap.height));
    const w = Math.max(1, Math.round(bitmap.width * scale));
    const h = Math.max(1, Math.round(bitmap.height * scale));
    const canvas = document.createElement('canvas');
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext('2d');
    if (!ctx) return null;
    ctx.drawImage(bitmap, 0, 0, w, h);
    return await new Promise<Blob | null>((resolve) => canvas.toBlob((b) => resolve(b), 'image/png'));
  } catch {
    return null;
  }
}
