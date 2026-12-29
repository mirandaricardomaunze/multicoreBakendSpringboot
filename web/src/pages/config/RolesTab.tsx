/** Roles of the company: the base roles, which are only shown, and the company's own, which the administrator manages. */
import { useState } from 'react';
import { HiArrowPath, HiOutlinePencil, HiOutlineShieldCheck, HiOutlineTrash } from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, ErrorState, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { companyRolesApi } from '@/api/modules/companyRoles';
import type { AuthorizationCompanyRoleDTO, PermissionMatrixDTO } from '@/contracts/generated';
import { RoleEditorDialog } from './RoleEditorDialog';
import { baseRoleOf, countDifferences, countGranted, permissionsOf } from './rolePermissions';

type RoleDialog = { kind: 'new' } | { kind: 'view' | 'edit' | 'delete'; role: AuthorizationCompanyRoleDTO };

const EMPTY_MATRIX: PermissionMatrixDTO = { actions: [], areas: [] };

export function RolesTab() {
  const rolesQuery = useApi(['config', 'roles'], companyRolesApi.list);
  const matrixQuery = useApi(['config', 'permission-matrix'], companyRolesApi.matrix);
  const [dialog, setDialog] = useState<RoleDialog | null>(null);
  const close = () => setDialog(null);

  const roles = rolesQuery.data ?? [];
  const matrix = matrixQuery.data ?? EMPTY_MATRIX;
  const refresh = () => { rolesQuery.refetch(); matrixQuery.refetch(); };
  const failure = rolesQuery.error ?? matrixQuery.error;
  if (failure) return <ErrorState error={failure} onRetry={refresh} />;

  const differences = (role: AuthorizationCompanyRoleDTO) => (role.builtIn ? null : countDifferences(matrix, permissionsOf(role), permissionsOf(baseRoleOf(role, roles))));
  const columns: Column<AuthorizationCompanyRoleDTO>[] = [
    { key: 'name', header: 'Perfil' },
    { key: 'builtIn', header: 'Tipo', value: (r) => (r.builtIn ? 'De base' : 'Da empresa'), render: (r) => <Badge tone={r.builtIn ? 'slate' : 'violet'}>{r.builtIn ? 'De base' : 'Da empresa'}</Badge> },
    { key: 'baseRole', header: 'Perfil de origem', value: (r) => (r.builtIn ? null : baseRoleOf(r, roles)?.name) },
    { key: 'permissions', header: 'Permissões', align: 'right', value: (r) => countGranted(matrix, permissionsOf(r)) },
    { key: 'differences', header: 'Diferenças da origem', align: 'right', value: differences },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (r) => (r.builtIn ? null : (
        <div className="flex justify-end gap-1">
          <Button size="xs" icon={<HiOutlinePencil />} onClick={() => setDialog({ kind: 'edit', role: r })}>Alterar</Button>
          <Button size="xs" variant="danger" icon={<HiOutlineTrash />} onClick={() => setDialog({ kind: 'delete', role: r })}>Apagar</Button>
        </div>
      )),
    },
  ];

  return (
    <>
      <DataTable columns={columns} rows={roles} loading={rolesQuery.isLoading || matrixQuery.isLoading} rowKey={(r) => r.id ?? r.baseRole ?? ''}
        onRowClick={(r) => setDialog({ kind: 'view', role: r })} searchPlaceholder="Pesquisar perfil…"
        toolbar={<>
          <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={refresh}>Actualizar</Button>
          <Button size="sm" variant="success" icon={<HiOutlineShieldCheck />} disabled={!matrixQuery.data || !rolesQuery.data} onClick={() => setDialog({ kind: 'new' })}>Novo Perfil</Button>
        </>} />
      <p className="mt-2 text-xs text-muted">Os perfis de base não se alteram. Para dar um perfil da empresa a alguém, edite o utilizador na aba Utilizadores.</p>
      {dialog?.kind === 'new' && <RoleEditorDialog role={null} roles={roles} matrix={matrix} onClose={close} />}
      {dialog?.kind === 'view' && <RoleEditorDialog role={dialog.role} roles={roles} matrix={matrix} readOnly onClose={close} />}
      {dialog?.kind === 'edit' && <RoleEditorDialog role={dialog.role} roles={roles} matrix={matrix} onClose={close} />}
      {dialog?.kind === 'delete' && <DeleteRoleDialog role={dialog.role} onClose={close} />}
    </>
  );
}

function DeleteRoleDialog({ role, onClose }: { role: AuthorizationCompanyRoleDTO; onClose: () => void }) {
  const remove = useAction(() => companyRolesApi.delete(role.id!), {
    success: `Perfil «${role.name}» apagado.`, invalidate: [['config', 'roles']], onSuccess: onClose,
  });
  return (
    <ConfirmDialog open onClose={onClose} title="Apagar perfil" confirmLabel="Apagar" loading={remove.isPending} onConfirm={() => remove.mutate()}
      message={`Apagar o perfil «${role.name}»? Só é possível se nenhum utilizador o tiver.`} />
  );
}
