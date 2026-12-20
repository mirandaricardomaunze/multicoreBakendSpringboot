/** Empresas da plataforma — equivalente a PlatformCompaniesView. */
import { useMemo, useState } from 'react';
import { HiOutlinePlus, HiOutlinePencil, HiOutlinePower, HiArrowPath } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Badge, Button, ConfirmDialog, DataTable, Select, type Column, toastWarning } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { platformApi } from '@/api/modules/platform';
import type { PlatformCompanyDTO } from '@/contracts/generated';
import { CompanyWizard, type WizardOutcome } from './CompanyWizard';
import { companyDisplayName, companyLocality } from './shared';

export function CompaniesTab() {
  const list = useApi(['platform', 'companies'], platformApi.listCompanies);
  const [state, setState] = useState('');
  const [wizard, setWizard] = useState<{ existing: PlatformCompanyDTO | null } | null>(null);
  const [toggle, setToggle] = useState<PlatformCompanyDTO | null>(null);

  const setActive = useAction(
    (c: PlatformCompanyDTO) => platformApi.setCompanyActive(c.id!, !c.active),
    { success: 'Estado da empresa actualizado.', invalidate: [['platform']], onSuccess: () => setToggle(null) },
  );

  const rows = useMemo(() => (list.data ?? []).filter((c) => !state || (state === 'ACTIVE' ? c.active : !c.active)), [list.data, state]);

  const onDone = (o: WizardOutcome) => {
    const editing = !!wizard?.existing;
    setWizard(null);
    if (o.logoFailed) {
      toastWarning(editing
        ? 'Os dados da empresa foram guardados, mas o logótipo não foi carregado. Tente de novo.'
        : 'A empresa, o administrador e a assinatura foram criados, mas o logótipo não foi carregado. Edite a empresa para tentar de novo.', 6000);
    } else {
      toast.success(editing
        ? `Empresa «${companyDisplayName(o.company)}» actualizada.`
        : `Empresa '${companyDisplayName(o.company)}' registada com administrador e assinatura.`);
    }
  };

  const columns: Column<PlatformCompanyDTO>[] = [
    { key: 'name', header: 'Empresa', value: (c) => companyDisplayName(c) },
    { key: 'taxId', header: 'NUIT' },
    { key: 'locality', header: 'Localidade', value: (c) => companyLocality(c.profile) },
    { key: 'phone', header: 'Telefone' },
    { key: 'email', header: 'Email' },
    { key: 'userCount', header: 'Utilizadores', align: 'right' },
    { key: 'active', header: 'Estado', value: (c) => (c.active ? 'Activa' : 'Suspensa'),
      render: (c) => <Badge tone={c.active ? 'green' : 'red'}>{c.active ? 'Activa' : 'Suspensa'}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (c) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={(e) => { e.stopPropagation(); setWizard({ existing: c }); }}>Editar</Button>
          <Button size="xs" variant={c.active ? 'ghost' : 'success'} icon={<HiOutlinePower />} onClick={(e) => { e.stopPropagation(); setToggle(c); }}>
            {c.active ? 'Suspender' : 'Activar'}</Button>
        </div>
      ),
    },
  ];

  return (
    <>
      <DataTable columns={columns} rows={rows} loading={list.isLoading} searchPlaceholder="Nome, NUIT, cidade ou email…"
        empty={list.error ? <div className="py-8 text-center text-sm text-red-600">{list.error.message}</div> : undefined}
        toolbar={<>
          <Select value={state} onChange={(e) => setState(e.target.value)} className="w-44"
            options={[{ value: '', label: 'Todos os estados' }, { value: 'ACTIVE', label: 'Activa' }, { value: 'SUSPENDED', label: 'Suspensa' }]} />
          <Button variant="outline" icon={<HiArrowPath />} onClick={() => list.refetch()}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setWizard({ existing: null })}>Registar Empresa</Button>
        </>} />

      <CompanyWizard open={!!wizard} existing={wizard?.existing ?? null} onClose={() => setWizard(null)} onDone={onDone} />

      <ConfirmDialog open={!!toggle} onClose={() => setToggle(null)} loading={setActive.isPending}
        title={toggle?.active ? 'Suspender empresa' : 'Activar empresa'} tone={toggle?.active ? 'danger' : 'success'}
        confirmLabel={toggle?.active ? 'Suspender' : 'Activar'}
        message={toggle ? `Deseja ${toggle.active ? 'suspender' : 'activar'} a empresa '${toggle.name}'?` : ''}
        onConfirm={() => toggle && setActive.mutate(toggle)}>
        {toggle?.active && <p className="mt-2 text-sm text-slate-600 dark:text-slate-300">Os utilizadores desta empresa deixam de poder iniciar sessão.</p>}
      </ConfirmDialog>
    </>
  );
}
