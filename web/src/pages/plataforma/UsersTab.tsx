/** Utilizadores de todas as empresas — equivalente a PlatformUsersView + PlatformTwoFactorAction. */
import { useEffect, useMemo, useState } from 'react';
import {
  HiOutlineUserPlus, HiOutlinePencil, HiOutlineShieldCheck, HiOutlineUserMinus, HiOutlineKey, HiOutlinePower,
  HiOutlineDevicePhoneMobile, HiArrowPath,
} from 'react-icons/hi2';
import toast from 'react-hot-toast';
import { Badge, Button, ConfirmDialog, DataTable, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { platformApi } from '@/api/modules/platform';
import type { CreatePlatformUserRequest, PlatformUserDTO } from '@/contracts/generated';
import { ROLE_OPTIONS, roleLabel } from './shared';

type Dialog =
  | { kind: 'create' }
  | { kind: 'edit'; user: PlatformUserDTO }
  | { kind: 'grant'; user: PlatformUserDTO }
  | { kind: 'revoke'; user: PlatformUserDTO }
  | { kind: 'password'; user: PlatformUserDTO }
  | { kind: 'twoFactor'; user: PlatformUserDTO }
  | { kind: 'toggle'; user: PlatformUserDTO };

const userState = (u: PlatformUserDTO) => (u.platformAdmin ? 'SUPERADMIN' : u.active ? 'ACTIVO' : 'INACTIVO');

function describeAccesses(u: PlatformUserDTO): string {
  const list = u.companies ?? [];
  if (!list.length) return u.platformAdmin ? '(plataforma)' : '—';
  return list.map((c) => `${c.companyName ?? ''}: ${roleLabel(c.role)}`).join(', ');
}

export function UsersTab() {
  const users = useApi(['platform', 'users'], platformApi.listUsers);
  const companies = useApi(['platform', 'companies'], platformApi.listCompanies);
  const [state, setState] = useState('');
  const [dialog, setDialog] = useState<Dialog | null>(null);
  const close = () => setDialog(null);

  const companyOptions = useMemo(() => (companies.data ?? []).map((c) => ({ value: c.id!, label: c.name ?? '' })), [companies.data]);
  const rows = useMemo(() => (users.data ?? []).filter((u) => !state || userState(u) === state), [users.data, state]);

  const requireCompanies = (message: string, title: string) => {
    if (!companyOptions.length) { toast.error(`${title}: ${message}`); return false; }
    return true;
  };

  const columns: Column<PlatformUserDTO>[] = [
    { key: 'username', header: 'Utilizador' },
    { key: 'name', header: 'Nome' },
    { key: 'companies', header: 'Empresas & Papéis', value: describeAccesses, className: 'max-w-md truncate' },
    { key: 'state', header: 'Estado', value: userState,
      render: (u) => u.platformAdmin ? <Badge tone="blue">SuperAdmin</Badge> : <Badge tone={u.active ? 'green' : 'slate'}>{u.active ? 'Activo' : 'Inactivo'}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (u) => (
        <div className="flex flex-wrap justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlinePencil />} title="Editar utilizador" onClick={() => setDialog({ kind: 'edit', user: u })} />
          <Button size="xs" variant="outline" icon={<HiOutlineShieldCheck />} title="Conceder/alterar acesso"
            onClick={() => requireCompanies('Crie uma empresa antes de conceder acesso.', 'Sem empresas') && setDialog({ kind: 'grant', user: u })} />
          <Button size="xs" variant="outline" icon={<HiOutlineUserMinus />} title="Revogar acesso"
            onClick={() => ((u.companies ?? []).length ? setDialog({ kind: 'revoke', user: u }) : toast('O utilizador não tem acessos a revogar.'))} />
          <Button size="xs" variant="outline" icon={<HiOutlineKey />} title="Repor senha" onClick={() => setDialog({ kind: 'password', user: u })} />
          <Button size="xs" variant="outline" icon={<HiOutlineDevicePhoneMobile />} title="Repor dupla autenticação" onClick={() => setDialog({ kind: 'twoFactor', user: u })} />
          <Button size="xs" variant={u.active ? 'ghost' : 'success'} icon={<HiOutlinePower />} title={u.active ? 'Desactivar' : 'Activar'}
            onClick={() => setDialog({ kind: 'toggle', user: u })} />
        </div>
      ),
    },
  ];

  return (
    <>
      <DataTable columns={columns} rows={rows} loading={users.isLoading} rowKey={(u) => u.username ?? u.id ?? 0}
        searchPlaceholder="Utilizador, nome ou empresa…"
        empty={users.error ? <div className="py-8 text-center text-sm text-red-600">{users.error.message}</div> : undefined}
        toolbar={<>
          <Select value={state} onChange={(e) => setState(e.target.value)} className="w-44"
            options={[{ value: '', label: 'Todos os estados' }, { value: 'ACTIVO', label: 'Activo' }, { value: 'INACTIVO', label: 'Inactivo' }, { value: 'SUPERADMIN', label: 'SuperAdmin' }]} />
          <Button variant="outline" icon={<HiArrowPath />} onClick={() => users.refetch()}>Actualizar</Button>
          <Button variant="success" icon={<HiOutlineUserPlus />}
            onClick={() => requireCompanies('Crie primeiro uma empresa.', 'Empresa necessária') && setDialog({ kind: 'create' })}>Novo Utilizador</Button>
        </>} />

      {dialog?.kind === 'create' && <CreateUserDialog companies={companyOptions} onClose={close} />}
      {dialog?.kind === 'edit' && <EditUserDialog user={dialog.user} onClose={close} />}
      {dialog?.kind === 'grant' && <GrantAccessDialog user={dialog.user} companies={companyOptions} onClose={close} />}
      {dialog?.kind === 'revoke' && <RevokeAccessDialog user={dialog.user} onClose={close} />}
      {dialog?.kind === 'password' && <ResetPasswordDialog user={dialog.user} onClose={close} />}
      {dialog?.kind === 'twoFactor' && <TwoFactorDialog user={dialog.user} onClose={close} />}
      {dialog?.kind === 'toggle' && <ToggleUserDialog user={dialog.user} onClose={close} />}
    </>
  );
}

type CompanyOption = { value: number; label: string };

function CreateUserDialog({ companies, onClose }: { companies: CompanyOption[]; onClose: () => void }) {
  const [form, setForm] = useState<CreatePlatformUserRequest>({ username: '', name: '', password: '', companyId: companies[0]?.value, companyRole: 'EMPLOYEE' });
  const [error, setError] = useState<string | null>(null);
  const save = useAction((req: CreatePlatformUserRequest) => platformApi.createUser(req), {
    success: (u) => `Utilizador «${u?.username ?? form.username}» criado.`, invalidate: [['platform', 'users']], onSuccess: onClose,
  });
  const submit = () => {
    if (!form.username?.trim() || !form.name?.trim() || !form.password) { setError('Utilizador, nome e senha são obrigatórios.'); return; }
    save.mutate({ ...form, username: form.username.trim(), name: form.name.trim() });
  };
  return (
    <Modal open onClose={onClose} title="Novo Utilizador" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Criar</Button></>}>
      <p className="mb-3 text-xs text-muted">Conta ligada a uma empresa</p>
      <div className="form-flow">
        <Input label="Utilizador" required autoFocus value={form.username ?? ''} onChange={(e) => setForm({ ...form, username: e.target.value })} autoComplete="off" />
        <Input label="Nome completo" required value={form.name ?? ''} onChange={(e) => setForm({ ...form, name: e.target.value })} />
        <Input label="Senha" required type="password" value={form.password ?? ''} onChange={(e) => setForm({ ...form, password: e.target.value })} autoComplete="new-password" />
        <Select label="Empresa" value={form.companyId ?? ''} onChange={(e) => setForm({ ...form, companyId: Number(e.target.value) })} options={companies} />
        <Select label="Papel" value={form.companyRole ?? ''} onChange={(e) => setForm({ ...form, companyRole: e.target.value })} options={ROLE_OPTIONS} />
        {error && <p className="text-sm text-red-600">{error}</p>}
      </div>
    </Modal>
  );
}

function EditUserDialog({ user, onClose }: { user: PlatformUserDTO; onClose: () => void }) {
  const [name, setName] = useState(user.name ?? '');
  const save = useAction((n: string) => platformApi.updateUser(user.username!, n), {
    success: `Utilizador «${user.username}» actualizado.`, invalidate: [['platform', 'users']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Editar Utilizador" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} disabled={!name.trim()} onClick={() => save.mutate(name.trim())}>Guardar</Button></>}>
      <p className="mb-3 text-xs text-muted">Utilizador: {user.username}</p>
      <Input label="Nome completo" required autoFocus value={name} onChange={(e) => setName(e.target.value)} error={name.trim() ? undefined : 'O nome é obrigatório.'} />
    </Modal>
  );
}

function GrantAccessDialog({ user, companies, onClose }: { user: PlatformUserDTO; companies: CompanyOption[]; onClose: () => void }) {
  const [companyId, setCompanyId] = useState<number | undefined>(companies[0]?.value);
  const [role, setRole] = useState('EMPLOYEE');
  const companyName = companies.find((c) => c.value === companyId)?.label ?? '';
  const save = useAction(() => platformApi.grantAccess(user.username!, { companyId, role }), {
    success: `Acesso de «${user.username}» a «${companyName}» actualizado.`, invalidate: [['platform', 'users']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Conceder/Alterar Acesso" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} disabled={!companyId} onClick={() => save.mutate()}>Guardar</Button></>}>
      <p className="mb-3 text-xs text-muted">Utilizador: {user.username}</p>
      <div className="form-flow">
        <Select label="Empresa" value={companyId ?? ''} onChange={(e) => setCompanyId(Number(e.target.value))} options={companies} />
        <Select label="Papel" value={role} onChange={(e) => setRole(e.target.value)} options={ROLE_OPTIONS} />
      </div>
    </Modal>
  );
}

function RevokeAccessDialog({ user, onClose }: { user: PlatformUserDTO; onClose: () => void }) {
  const options = (user.companies ?? []).map((c) => ({ value: c.companyId!, label: c.companyName ?? '' }));
  const [companyId, setCompanyId] = useState<number | undefined>(options[0]?.value);
  useEffect(() => { if (companyId === undefined && options.length) setCompanyId(options[0].value); }, [companyId, options]);
  const companyName = options.find((c) => c.value === companyId)?.label ?? '';
  const save = useAction(() => platformApi.revokeAccess(user.username!, companyId!), {
    success: `Acesso de «${user.username}» a «${companyName}» revogado.`, invalidate: [['platform', 'users']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Revogar Acesso" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="danger" loading={save.isPending} disabled={!companyId} onClick={() => save.mutate()}>Revogar</Button></>}>
      <p className="mb-3 text-xs text-muted">Utilizador: {user.username}</p>
      <Select label="Empresa" value={companyId ?? ''} onChange={(e) => setCompanyId(Number(e.target.value))} options={options} />
    </Modal>
  );
}

function ResetPasswordDialog({ user, onClose }: { user: PlatformUserDTO; onClose: () => void }) {
  const [password, setPassword] = useState('');
  const save = useAction((p: string) => platformApi.resetPassword(user.username!, p), {
    success: `Senha do utilizador «${user.username}» reposta.`, onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Repor Senha" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} disabled={!password} onClick={() => save.mutate(password)}>Repor</Button></>}>
      <p className="mb-3 text-xs text-muted">Utilizador: {user.username}</p>
      <Input label="Nova senha" type="password" autoFocus value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" />
    </Modal>
  );
}

function TwoFactorDialog({ user, onClose }: { user: PlatformUserDTO; onClose: () => void }) {
  const reset = useAction(() => platformApi.resetTwoFactor(user.username!), {
    success: `Dupla autenticação de ${user.username} reposta.`, onSuccess: onClose,
  });
  return (
    <ConfirmDialog open onClose={onClose} title="Repor Dupla Autenticação" tone="primary" confirmLabel="Repor" loading={reset.isPending}
      message={`Repor a dupla autenticação de ${user.username}? Confirme primeiro a identidade da pessoa.`} onConfirm={() => reset.mutate()} />
  );
}

function ToggleUserDialog({ user, onClose }: { user: PlatformUserDTO; onClose: () => void }) {
  const toggle = useAction(() => platformApi.setUserActive(user.username!, !user.active), {
    success: 'Utilizador actualizado.', invalidate: [['platform', 'users']], onSuccess: onClose,
  });
  return (
    <ConfirmDialog open onClose={onClose} title={user.active ? 'Desactivar utilizador' : 'Activar utilizador'}
      tone={user.active ? 'danger' : 'success'} confirmLabel={user.active ? 'Desactivar' : 'Activar'} loading={toggle.isPending}
      message={`Confirma ${user.active ? 'desactivar' : 'activar'} o utilizador «${user.username}»?`} onConfirm={() => toggle.mutate()} />
  );
}
