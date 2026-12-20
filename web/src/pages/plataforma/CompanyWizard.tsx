/**
 * Registo / edição de empresa em passos — equivalente a CompanyWizardDialog + CompanyFormFields + CompanyAdminStep.
 * Registo: 4 passos enviados num único pedido de onboarding (empresa, administrador, assinatura, conta bancária).
 * Edição: 3 passos, qualquer um acessível, "Guardar" sempre disponível. O logótipo segue numa segunda chamada.
 */
import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { HiOutlineArrowLeft, HiOutlineArrowRight, HiOutlineCheck, HiOutlinePhoto, HiOutlineBuildingOffice2 } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Button, FormGrid, Input, Modal, Select } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { platformApi } from '@/api/modules/platform';
import { cn } from '@/lib/cn';
import type {
  CompanyLegalForm, CompanyProfile, MozambiqueProvince, OnboardCompanyRequest, PlatformCompanyDTO, VatRegime,
} from '@/contracts/generated';
import {
  DEFAULT_TRIAL_DAYS, LEGAL_FORMS, PLAN_CODES, PLAN_LABELS, PROVINCES, VAT_REGIMES, addDays, addMonths, blankToNull,
  parseAmount, readScaledImage,
} from './shared';

export interface WizardOutcome { company: PlatformCompanyDTO; logoFailed: boolean }

interface Fields {
  name: string; tradeName: string; taxId: string; legalForm: string;
  address: string; neighborhood: string; city: string; province: string; postalCode: string;
  phone: string; secondaryPhone: string; email: string; website: string; contactName: string; contactPhone: string;
  registryNumber: string; shareCapital: string; activityLicense: string; activityCode: string; vatRegime: string; taxOffice: string;
  bankName: string; bankAccountNumber: string;
  adminName: string; username: string; password: string; passwordConfirm: string;
  plan: string; monthlyPrice: string; validUntil: string;
}

function initialFields(c?: PlatformCompanyDTO | null): Fields {
  const p: CompanyProfile = c?.profile ?? {};
  return {
    name: c?.name ?? '', tradeName: p.tradeName ?? '', taxId: c?.taxId ?? '', legalForm: p.legalForm ?? '',
    address: c?.address ?? '', neighborhood: p.neighborhood ?? '', city: p.city ?? '', province: p.province ?? '',
    postalCode: p.postalCode ?? '', phone: c?.phone ?? '', secondaryPhone: p.secondaryPhone ?? '', email: c?.email ?? '',
    website: p.website ?? '', contactName: p.contactName ?? '', contactPhone: p.contactPhone ?? '',
    registryNumber: p.registryNumber ?? '', shareCapital: p.shareCapital == null ? '' : String(p.shareCapital),
    activityLicense: p.activityLicense ?? '', activityCode: p.activityCode ?? '', vatRegime: p.vatRegime ?? '', taxOffice: p.taxOffice ?? '',
    bankName: '', bankAccountNumber: '',
    adminName: '', username: '', password: '', passwordConfirm: '',
    plan: 'TRIAL', monthlyPrice: '0', validUntil: addDays(DEFAULT_TRIAL_DAYS),
  };
}

type FieldKey = keyof Fields;
interface Problem { field: FieldKey; message: string }

function validateIdentity(f: Fields, editing: boolean): Problem | null {
  if (!f.name.trim()) return { field: 'name', message: 'Indique a razão social da empresa.' };
  if (!editing && !/^\d{9}$/.test(f.taxId.trim())) return { field: 'taxId', message: 'O NUIT deve ter 9 dígitos.' };
  return null;
}
function validateLegal(f: Fields): Problem | null {
  if (f.shareCapital.trim() && parseAmount(f.shareCapital) === null)
    return { field: 'shareCapital', message: 'O capital social deve ser um valor, por exemplo 50 000,00.' };
  const hasBank = !!f.bankName.trim(), hasAccount = !!f.bankAccountNumber.trim();
  if (hasBank && !hasAccount) return { field: 'bankAccountNumber', message: 'Indique o número da conta ou o NIB.' };
  if (hasAccount && !hasBank) return { field: 'bankName', message: 'Indique o banco da conta.' };
  return null;
}
function validateAdmin(f: Fields): Problem | null {
  if (!f.adminName.trim()) return { field: 'adminName', message: 'Indique o nome do administrador.' };
  const user = f.username.trim();
  if (user.length < 3 || user.length > 50 || user.includes(' '))
    return { field: 'username', message: 'O nome de utilizador deve ter entre 3 e 50 caracteres, sem espaços.' };
  const pass = f.password;
  if (pass.length < 8 || !/\p{L}/u.test(pass) || !/\d/.test(pass))
    return { field: 'password', message: 'A senha precisa de pelo menos 8 caracteres, com letras e números.' };
  if (pass.toLowerCase().includes(user.toLowerCase())) return { field: 'password', message: 'A senha não pode conter o nome de utilizador.' };
  if (pass !== f.passwordConfirm) return { field: 'passwordConfirm', message: 'A confirmação não coincide com a senha.' };
  if (f.monthlyPrice.trim() && parseAmount(f.monthlyPrice) === null)
    return { field: 'monthlyPrice', message: 'O preço mensal deve ser um valor, por exemplo 2 500,00.' };
  if (f.validUntil.trim() && !/^\d{4}-\d{2}-\d{2}$/.test(f.validUntil.trim()))
    return { field: 'validUntil', message: 'Data inválida: use o formato AAAA-MM-DD.' };
  return null;
}

function profileOf(f: Fields): CompanyProfile {
  return {
    tradeName: blankToNull(f.tradeName), legalForm: (f.legalForm || null) as CompanyLegalForm | null,
    registryNumber: blankToNull(f.registryNumber), shareCapital: parseAmount(f.shareCapital),
    activityLicense: blankToNull(f.activityLicense), activityCode: blankToNull(f.activityCode),
    vatRegime: (f.vatRegime || null) as VatRegime | null, taxOffice: blankToNull(f.taxOffice),
    neighborhood: blankToNull(f.neighborhood), city: blankToNull(f.city),
    province: (f.province || null) as MozambiqueProvince | null, postalCode: blankToNull(f.postalCode),
    secondaryPhone: blankToNull(f.secondaryPhone), website: blankToNull(f.website),
    contactName: blankToNull(f.contactName), contactPhone: blankToNull(f.contactPhone),
  };
}

function suggestUsername(companyName: string): string | null {
  const ascii = companyName.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
  const first = ascii.replace(/[^a-z0-9 ]/g, ' ').trim().split(/\s+/)[0];
  return first ? `admin.${first}` : null;
}

function Section({ title, hint, children }: { title?: string; hint?: string; children: ReactNode }) {
  return (
    <div className="mb-4 space-y-2">
      {title && <h4 className="text-sm font-semibold text-slate-700 dark:text-slate-200">{title}</h4>}
      {children}
      {hint && <p className="text-xs text-muted">{hint}</p>}
    </div>
  );
}

export function CompanyWizard({ open, existing, onClose, onDone }: {
  open: boolean; existing: PlatformCompanyDTO | null; onClose: () => void; onDone: (o: WizardOutcome) => void;
}) {
  const editing = !!existing;
  const [f, setF] = useState<Fields>(() => initialFields(existing));
  const [current, setCurrent] = useState(0);
  const [furthest, setFurthest] = useState(0);
  const [problem, setProblem] = useState<Problem | null>(null);
  const [logo, setLogo] = useState<Blob | null>(null);
  const [logoPreview, setLogoPreview] = useState<string | null>(null);
  const fileRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!open) return;
    setF(initialFields(existing));
    setCurrent(0); setFurthest(0); setProblem(null); setLogo(null); setLogoPreview(null);
  }, [open, existing]);
  useEffect(() => () => { if (logoPreview) URL.revokeObjectURL(logoPreview); }, [logoPreview]);

  const steps = useMemo(() => {
    const s: Array<{ label: string; validate: (x: Fields) => Problem | null }> = [
      { label: 'Identificação', validate: (x) => validateIdentity(x, editing) },
      { label: 'Morada e contactos', validate: () => null },
      { label: editing ? 'Dados legais e fiscais' : 'Dados legais e banco', validate: validateLegal },
    ];
    if (!editing) s.push({ label: 'Administrador e plano', validate: validateAdmin });
    return s;
  }, [editing]);

  const set = (k: FieldKey) => (e: { target: { value: string } }) => {
    setF((prev) => ({ ...prev, [k]: e.target.value }));
    if (problem?.field === k) setProblem(null);
  };
  const err = (k: FieldKey) => (problem?.field === k ? problem.message : undefined);
  const displayName = blankToNull(f.tradeName) ?? blankToNull(f.name) ?? '';

  const show = (index: number) => {
    setCurrent(index);
    setFurthest((x) => Math.max(x, index));
    if (!editing && index === steps.length - 1 && !f.username.trim()) {
      const s = suggestUsername(displayName);
      if (s) setF((prev) => ({ ...prev, username: s }));
    }
  };

  const goTo = (target: number) => {
    if (target < 0 || target >= steps.length) return;
    if (!editing && target > current) {
      for (let i = current; i < target; i++) {
        const p = steps[i].validate(f);
        if (p) { setProblem(p); show(i); return; }
      }
    }
    setProblem(null);
    show(target);
  };

  const onPlanChanged = (plan: string) => {
    setF((prev) => {
      if (plan === 'TRIAL') return { ...prev, plan, monthlyPrice: '0', validUntil: addDays(DEFAULT_TRIAL_DAYS) };
      if (prev.monthlyPrice.trim() === '0') return { ...prev, plan, monthlyPrice: '', validUntil: addMonths(1) };
      return { ...prev, plan };
    });
  };

  const pickLogo = async (file: File | undefined) => {
    if (!file) return;
    const blob = await readScaledImage(file);
    if (!blob) { toast.error('Seleccione uma imagem PNG ou JPG válida para o logótipo.'); return; }
    setLogo(blob);
    if (logoPreview) URL.revokeObjectURL(logoPreview);
    setLogoPreview(URL.createObjectURL(blob));
  };

  /** O logótipo vai numa segunda chamada: se falhar, a empresa já está gravada e o diálogo fecha na mesma. */
  const finish = async (saved: PlatformCompanyDTO): Promise<WizardOutcome> => {
    let logoFailed = false;
    if (logo && saved.id != null) {
      try { await platformApi.updateCompanyLogo(saved.id, logo); } catch { logoFailed = true; }
    }
    return { company: saved, logoFailed };
  };

  const save = useAction(async (fields: Fields): Promise<WizardOutcome> => {
    if (existing) {
      const saved = await platformApi.updateCompany(existing.id!, {
        name: blankToNull(fields.name), email: blankToNull(fields.email), address: blankToNull(fields.address),
        phone: blankToNull(fields.phone), profile: profileOf(fields),
      });
      return finish(saved);
    }
    const bank = fields.bankName.trim() && fields.bankAccountNumber.trim()
      ? { bankName: fields.bankName.trim(), accountNumber: fields.bankAccountNumber.trim() } : null;
    const req: OnboardCompanyRequest = {
      company: {
        name: blankToNull(fields.name), taxId: blankToNull(fields.taxId), email: blankToNull(fields.email),
        address: blankToNull(fields.address), phone: blankToNull(fields.phone), profile: profileOf(fields),
      },
      administrator: { username: fields.username.trim(), name: fields.adminName.trim(), password: fields.password },
      subscription: {
        plan: fields.plan || 'TRIAL', monthlyPrice: parseAmount(fields.monthlyPrice) ?? 0,
        validUntil: blankToNull(fields.validUntil),
      },
      bankAccount: bank,
    };
    return finish(await platformApi.onboardCompany(req));
  }, { invalidate: [['platform']], onSuccess: (o) => onDone(o) });

  const submit = () => {
    for (let i = 0; i < steps.length; i++) {
      const p = steps[i].validate(f);
      if (p) { setProblem(p); show(i); return; }
    }
    setProblem(null);
    save.mutate(f);
  };

  const last = current === steps.length - 1;
  const navigable = (i: number) => editing || i <= furthest;

  return (
    <Modal open={open} onClose={onClose} size="lg"
      title={editing ? `Editar Empresa — NUIT ${existing?.taxId ?? ''}` : 'Registar Empresa'}
      footer={<>
        <Button variant="outline" onClick={onClose}>Cancelar</Button>
        {current > 0 && <Button variant="outline" icon={<HiOutlineArrowLeft />} onClick={() => goTo(current - 1)}>Anterior</Button>}
        {!last && <Button variant="secondary" onClick={() => goTo(current + 1)}>Seguinte <HiOutlineArrowRight /></Button>}
        {(editing || last) && <Button variant="success" icon={<HiOutlineCheck />} loading={save.isPending} onClick={submit}>
          {editing ? 'Guardar' : 'Registar empresa'}</Button>}
      </>}>
      <p className="mb-3 text-xs text-muted">
        {editing ? 'O NUIT não pode ser alterado.' : 'Registo completo: empresa, administrador e assinatura.'}
      </p>
      <ol className="mb-4 flex flex-wrap gap-2">
        {steps.map((s, i) => (
          <li key={s.label}>
            <button type="button" disabled={!navigable(i)} onClick={() => goTo(i)}
              className={cn('flex items-center gap-2 rounded-full border px-3 py-1 text-xs font-medium transition-colors disabled:cursor-not-allowed disabled:opacity-50',
                i === current ? 'border-brand-600 bg-brand-600 text-white'
                  : i <= furthest ? 'border-brand-300 text-brand-700 dark:text-brand-100' : 'border-slate-300 text-muted dark:border-slate-600')}>
              <span className="flex h-5 w-5 items-center justify-center rounded-full bg-white/20">{i + 1}</span>{s.label}
            </button>
          </li>
        ))}
      </ol>
      {problem && (
        <div className="mb-3 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
          <strong>Falta completar este passo.</strong> {problem.message}
        </div>
      )}

      {current === 0 && (
        <Section hint="A razão social e o NUIT aparecem em todas as facturas. O nome comercial, quando indicado, é o título dos documentos.">
          <FormGrid>
            <Input label="Razão social" required value={f.name} onChange={set('name')} error={err('name')} autoFocus />
            <Input label="Nome comercial" value={f.tradeName} onChange={set('tradeName')} />
            <Input label="NUIT" required={!editing} disabled={editing} inputMode="numeric" maxLength={9} value={f.taxId}
              onChange={(e) => set('taxId')({ target: { value: e.target.value.replace(/\D/g, '').slice(0, 9) } })} error={err('taxId')}
              hint={editing ? 'O NUIT não pode ser alterado depois do registo.' : undefined} />
            <Select label="Forma jurídica" value={f.legalForm} onChange={set('legalForm')} placeholder="Não indicada" options={LEGAL_FORMS} />
          </FormGrid>
          <div className="mt-3 flex items-center gap-3">
            <input ref={fileRef} type="file" accept="image/png,image/jpeg" className="hidden"
              onChange={(e) => { void pickLogo(e.target.files?.[0]); e.target.value = ''; }} />
            <Button variant="outline" size="sm" icon={<HiOutlinePhoto />} onClick={() => fileRef.current?.click()}>Escolher imagem</Button>
            {logoPreview
              ? <img src={logoPreview} alt="Logótipo" className="h-10 max-w-[64px] object-contain" />
              : <span className="text-xs text-muted">{existing?.hasLogo ? 'Logótipo actual definido' : 'Sem logótipo'}</span>}
          </div>
        </Section>
      )}

      {current === 1 && (
        <>
          <Section title="Morada">
            <FormGrid>
              <Input label="Endereço (rua, n.º)" value={f.address} onChange={set('address')} />
              <Input label="Bairro" value={f.neighborhood} onChange={set('neighborhood')} />
              <Input label="Cidade / localidade" value={f.city} onChange={set('city')} />
              <Select label="Província" value={f.province} onChange={set('province')} placeholder="Não indicada" options={PROVINCES} />
              <Input label="Código postal" value={f.postalCode} onChange={set('postalCode')} />
            </FormGrid>
          </Section>
          <Section title="Contactos" hint="A pessoa de contacto é quem a plataforma contacta sobre a assinatura e o suporte.">
            <FormGrid>
              <Input label="Telefone principal" value={f.phone} onChange={set('phone')} />
              <Input label="Telefone alternativo" value={f.secondaryPhone} onChange={set('secondaryPhone')} />
              <Input label="Email" type="email" value={f.email} onChange={set('email')} />
              <Input label="Website" value={f.website} onChange={set('website')} />
              <Input label="Pessoa de contacto" value={f.contactName} onChange={set('contactName')} />
              <Input label="Telefone do contacto" value={f.contactPhone} onChange={set('contactPhone')} />
            </FormGrid>
          </Section>
        </>
      )}

      {current === 2 && (
        <>
          <Section title="Registo e fiscalidade" hint="Estes dados saem no cabeçalho das facturas. Um regime de IVA diferente do normal é indicado no documento.">
            <FormGrid>
              <Input label="Matrícula na Conservatória" value={f.registryNumber} onChange={set('registryNumber')} />
              <Input label="Capital social (MT)" value={f.shareCapital} onChange={set('shareCapital')} error={err('shareCapital')} />
              <Input label="Alvará" value={f.activityLicense} onChange={set('activityLicense')} />
              <Input label="CAE (código da actividade)" inputMode="numeric" maxLength={5} value={f.activityCode}
                onChange={(e) => set('activityCode')({ target: { value: e.target.value.replace(/\D/g, '').slice(0, 5) } })} />
              <Select label="Regime de IVA" value={f.vatRegime} onChange={set('vatRegime')} placeholder="Não indicado" options={VAT_REGIMES} />
              <Input label="Repartição de finanças" value={f.taxOffice} onChange={set('taxOffice')} />
            </FormGrid>
          </Section>
          {!editing && (
            <Section title="Conta bancária para as facturas (opcional)"
              hint="Aparece nas facturas como dados para pagamento por transferência. Pode juntar outras contas mais tarde na tesouraria da empresa.">
              <FormGrid>
                <Input label="Banco" value={f.bankName} onChange={set('bankName')} error={err('bankName')} />
                <Input label="N.º de conta ou NIB" value={f.bankAccountNumber} onChange={set('bankAccountNumber')} error={err('bankAccountNumber')} />
              </FormGrid>
            </Section>
          )}
        </>
      )}

      {current === 3 && !editing && (
        <>
          <div className="mb-3 flex items-center gap-2 text-sm font-medium">
            <HiOutlineBuildingOffice2 className="text-brand-600" />
            <span>A registar <b>{displayName}</b>{f.taxId.trim() && <> · NUIT {f.taxId.trim()}</>}{f.city.trim() && <> · {f.city.trim()}</>}
              {f.bankName.trim() && f.bankAccountNumber.trim() && ' · com conta bancária'}</span>
          </div>
          <Section title="Administrador da empresa"
            hint="É o primeiro utilizador da empresa, com perfil de Administrador. A senha precisa de pelo menos 8 caracteres, com letras e números, e não pode conter o nome de utilizador.">
            <FormGrid>
              <Input label="Nome completo" required value={f.adminName} onChange={set('adminName')} error={err('adminName')} />
              <Input label="Nome de utilizador" required value={f.username} onChange={set('username')} error={err('username')} autoComplete="off" />
              <Input label="Senha" required type="password" value={f.password} onChange={set('password')} error={err('password')} autoComplete="new-password" />
              <Input label="Confirmar senha" required type="password" value={f.passwordConfirm} onChange={set('passwordConfirm')} error={err('passwordConfirm')} autoComplete="new-password" />
            </FormGrid>
          </Section>
          <Section title="Assinatura" hint="Pode alterar o plano mais tarde no separador Assinaturas.">
            <FormGrid>
              <Select label="Plano" value={f.plan} onChange={(e) => onPlanChanged(e.target.value)}
                options={PLAN_CODES.map((c) => ({ value: c, label: c === 'TRIAL' ? `Avaliação (${DEFAULT_TRIAL_DAYS} dias grátis)` : PLAN_LABELS[c] }))} />
              <Input label="Preço mensal (MT)" value={f.monthlyPrice} onChange={set('monthlyPrice')} error={err('monthlyPrice')} />
              <Input label="Válida até" type="date" value={f.validUntil} onChange={set('validUntil')} error={err('validUntil')} />
            </FormGrid>
          </Section>
        </>
      )}
    </Modal>
  );
}
