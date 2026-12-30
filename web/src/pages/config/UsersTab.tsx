/** Utilizadores & Permissões — gui/users/** do desktop (UserManagementPanel, UserEditorDialog, UserOperationsCoordinator). */
import { useMemo, useState } from 'react';
import {
  HiArrowPath, HiOutlineCheckCircle, HiOutlineKey, HiOutlineLockClosed, HiOutlinePencil, HiOutlinePower, HiOutlineUserPlus, HiOutlineUsers, HiOutlineBriefcase,
} from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, FormGrid, Input, KpiCard, KpiGrid, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { usersApi } from '@/api/modules/users';
import { companyRolesApi } from '@/api/modules/companyRoles';
import type { AppUserDTO, AuthorizationCompanyRoleDTO } from '@/contracts/generated';
import { ROLE_LABELS } from '@/lib/labels';

const ROLES = ['SELLER', 'EMPLOYEE', 'MANAGER', 'ADMIN'];
const roleLabel = (r?: string | null) => (r ? ROLE_LABELS[r.toUpperCase()] ?? r : '—');

/** Options of the role select: the code of a base role, or the id of a company role behind this prefix. */
const COMPANY_ROLE_PREFIX = 'company:';
const companyRoleOption = (id?: number | null) => `${COMPANY_ROLE_PREFIX}${id}`;
const roleOptionOf = (user: AppUserDTO | null) => (user?.companyRoleId ? companyRoleOption(user.companyRoleId) : (user?.role ?? 'SELLER').toUpperCase());
const changeRole = (username: string, option: string) => (option.startsWith(COMPANY_ROLE_PREFIX)
  ? usersApi.assignCompanyRole(username, Number(option.slice(COMPANY_ROLE_PREFIX.length)))
  : usersApi.updateCompanyRole(username, option));

export function UsersTab() {
  const q = useApi(['config', 'users'], usersApi.getAllUsers);
  const rolesQuery = useApi(['config', 'roles'], companyRolesApi.list);
  const companyRoles = (rolesQuery.data ?? []).filter((r) => !r.builtIn);
  const userRoleLabel = (u: AppUserDTO) => (u.companyRoleId ? companyRoles.find((r) => r.id === u.companyRoleId)?.name ?? 'Perfil da empresa' : roleLabel(u.role));
  const [estado, setEstado] = useState('');
  const [dialog, setDialog] = useState<{ kind: 'new' | 'edit' | 'pin' | 'password' | 'toggle'; user: AppUserDTO | null } | null>(null);

  const users = useMemo(() => q.data ?? [], [q.data]);
  const rows = useMemo(() => users.filter((u) => !estado || (estado === 'ACTIVE') === u.active), [users, estado]);
  const managers = users.filter((u) => !u.companyRoleId && ['ADMIN', 'MANAGER'].includes((u.role ?? '').toUpperCase())).length;

  const columns: Column<AppUserDTO>[] = [
    { key: 'username', header: 'Nome de Utilizador' },
    { key: 'name', header: 'Nome Completo' },
    { key: 'role', header: 'Perfil / Role', value: userRoleLabel },
    { key: 'active', header: 'Estado', render: (u) => <Badge tone={u.active ? 'green' : 'red'}>{u.active ? 'Activo' : 'Suspenso'}</Badge> },
    { key: 'hasManagerPin', header: 'PIN Gestor', value: (u) => (u.hasManagerPin ? 'Configurado' : '—') },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (u) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setDialog({ kind: 'edit', user: u })}>Editar</Button>
          <Button size="xs" variant="ghost" icon={<HiOutlineKey />} title="PIN Gestor" onClick={() => setDialog({ kind: 'pin', user: u })} />
          <Button size="xs" variant="ghost" icon={<HiOutlineLockClosed />} title="Redefinir Senha" onClick={() => setDialog({ kind: 'password', user: u })} />
          <Button size="xs" variant="ghost" icon={<HiOutlinePower />} title="Activar / Desactivar" onClick={() => setDialog({ kind: 'toggle', user: u })} />
        </div>
      ),
    },
  ];

  const close = () => setDialog(null);
  return (
    <>
      <KpiGrid>
        <KpiCard label="Total Utilizadores" value={users.length} hint="Operadores registados" icon={<HiOutlineUsers />} tone="blue" />
        <KpiCard label="Gestores / Admin" value={managers} hint="Com alçadas elevadas" icon={<HiOutlineBriefcase />} tone="blue" />
        <KpiCard label="Utilizadores Activos" value={users.filter((u) => u.active).length} hint="Contas em operação" icon={<HiOutlineCheckCircle />} tone="green" />
        <KpiCard label="PINs de Gestor" value={users.filter((u) => u.hasManagerPin).length} hint="Para autorização rápida" icon={<HiOutlineKey />} tone="amber" />
      </KpiGrid>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} rowKey={(u) => u.username ?? u.id ?? ''} searchPlaceholder="Pesquisar utilizador, nome ou perfil…"
        toolbar={<>
          <Select value={estado} onChange={(e) => setEstado(e.target.value)} placeholder="Todos os estados" options={[{ value: 'ACTIVE', label: 'Activo' }, { value: 'SUSPENDED', label: 'Suspenso' }]} />
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={() => q.refetch()}>Actualizar</Button>
          <Button size="sm" variant="success" icon={<HiOutlineUserPlus />} onClick={() => setDialog({ kind: 'new', user: null })}>Novo Utilizador</Button>
        </>} />
      {(dialog?.kind === 'new' || dialog?.kind === 'edit') && <UserEditorDialog user={dialog.user} companyRoles={companyRoles} onClose={close} />}
      {dialog?.kind === 'pin' && dialog.user && <SecretDialog user={dialog.user} kind="pin" onClose={close} />}
      {dialog?.kind === 'password' && dialog.user && <SecretDialog user={dialog.user} kind="password" onClose={close} />}
      {dialog?.kind === 'toggle' && dialog.user && <ToggleDialog user={dialog.user} onClose={close} />}
    </>
  );
}

function UserEditorDialog({ user, companyRoles, onClose }: { user: AppUserDTO | null; companyRoles: AuthorizationCompanyRoleDTO[]; onClose: () => void }) {
  const isEdit = !!user;
  const currentRole = roleOptionOf(user);
  const roleOptions = [
    ...ROLES.map((r) => ({ value: r, label: roleLabel(r) })),
    ...(isEdit ? companyRoles.map((r) => ({ value: companyRoleOption(r.id), label: r.name ?? '' })) : []),
  ];
  const [f, setF] = useState({ username: user?.username ?? '', name: user?.name ?? '', password: '', role: currentRole });
  const [error, setError] = useState('');
  const save = useAction(async () => {
    if (!isEdit) await usersApi.createUser(f.username.trim(), f.name.trim(), f.password.trim(), f.role);
    else {
      await usersApi.updateUserName(f.username, f.name.trim());
      // Only a real change: a role change ends the user's sessions, and saving the name must not touch the role.
      if (f.role !== currentRole) await changeRole(f.username, f.role);
    }
  }, { success: isEdit ? 'Utilizador actualizado.' : 'Utilizador criado.', invalidate: [['config', 'users']], onSuccess: onClose });
  const submit = () => {
    if (!f.username.trim()) return setError('O username é obrigatório.');
    if (!f.name.trim()) return setError('O nome completo é obrigatório.');
    if (!isEdit && f.password.trim().length < 4) return setError('A senha inicial deve conter pelo menos 4 caracteres.');
    setError('');
    save.mutate();
  };
  return (
    <Modal open onClose={onClose} size="sm" title={isEdit ? `Editar Utilizador — ${user?.username}` : 'Novo Utilizador da Empresa'}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <FormGrid>
        <Input label="Nome de Utilizador (Username)" value={f.username} disabled={isEdit} onChange={(e) => setF({ ...f, username: e.target.value })} autoComplete="off" />
        <Input label="Nome Completo / Operador" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} />
        {!isEdit && <Input label="Senha Inicial" type="password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} autoComplete="new-password" />}
        <Select label="Perfil de Acesso (Role)" value={f.role} onChange={(e) => setF({ ...f, role: e.target.value })} options={roleOptions}
          hint={!isEdit && companyRoles.length > 0 ? 'Um perfil da empresa escolhe-se ao editar o utilizador, depois de criado.' : undefined} />
      </FormGrid>
      {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
    </Modal>
  );
}

function SecretDialog({ user, kind, onClose }: { user: AppUserDTO; kind: 'pin' | 'password'; onClose: () => void }) {
  const [v, setV] = useState('');
  const u = user.username ?? '';
  const save = useAction(() => (kind === 'pin' ? usersApi.setManagerPin(u, v.trim()) : usersApi.resetPassword(u, v.trim())), {
    success: kind === 'pin' ? `PIN de gestor atribuído a «${u}».` : `Senha de «${u}» redefinida.`, invalidate: [['config', 'users']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} size="sm" title={kind === 'pin' ? 'Definir PIN de Gestor' : 'Redefinir Senha'}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} disabled={!v.trim()} onClick={() => save.mutate()}>Confirmar</Button></>}>
      <Input label={kind === 'pin' ? `Novo PIN de gestor de 4 dígitos para '${u}':` : `Nova senha para '${u}':`} type="password" value={v}
        maxLength={kind === 'pin' ? 4 : undefined} inputMode={kind === 'pin' ? 'numeric' : undefined} onChange={(e) => setV(e.target.value)} autoComplete="new-password" autoFocus />
    </Modal>
  );
}

function ToggleDialog({ user, onClose }: { user: AppUserDTO; onClose: () => void }) {
  const next = !user.active;
  const m = useAction(() => usersApi.toggleStatus(user.username ?? '', next), {
    success: `Utilizador «${user.username}» ${next ? 'activado.' : 'desactivado.'}`, invalidate: [['config', 'users']], onSuccess: onClose,
  });
  return (
    <ConfirmDialog open onClose={onClose} title="Confirmar Alteração de Estado" tone={next ? 'success' : 'danger'} loading={m.isPending}
      message={`Deseja realmente ${next ? 'activar' : 'desactivar'} o utilizador '${user.username}'?`} onConfirm={() => m.mutate()} />
  );
}

/**
 * Autorização de gestor por PIN — ManagerPinDialog (UserApiClient.verifyManagerPin).
 * Exportado para os módulos que pedem alçada gerencial.
 */
export function ManagerPinDialog({ open, operationName, onClose, onAuthorized }: {
  open: boolean; operationName?: string; onClose: () => void; onAuthorized: (managerName: string | null) => void;
}) {
  const [pin, setPin] = useState('');
  const [msg, setMsg] = useState('');
  const verify = useAction((p: string) => usersApi.verifyManagerPin(p), {
    silentError: true,
    onSuccess: (r) => {
      const res = r;
      if (res?.approved) { setPin(''); setMsg(''); onAuthorized(res.managerName ?? null); }
      else setMsg(res?.message ?? 'PIN incorrecto ou sem autorização.');
    },
  });
  const submit = () => {
    if (pin.trim().length !== 4) return setMsg('O PIN deve conter exactamente 4 dígitos.');
    verify.mutate(pin.trim(), { onError: (e) => setMsg(`Erro ao validar PIN: ${e.message}`) });
  };
  return (
    <Modal open={open} onClose={onClose} size="sm" title={<div>Autorização Gerencial<div className="text-xs font-normal text-muted">{operationName ?? 'Autorização Gerencial'}</div></div>}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" loading={verify.isPending} onClick={submit}>Autorizar</Button></>}>
      <Input label="Introduza o PIN de 4 dígitos do Gerente:" type="password" maxLength={4} inputMode="numeric" className="text-center"
        value={pin} onChange={(e) => setPin(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && submit()} autoFocus />
      {msg && <p className="mt-2 text-center text-sm text-red-600">{msg}</p>}
    </Modal>
  );
}
