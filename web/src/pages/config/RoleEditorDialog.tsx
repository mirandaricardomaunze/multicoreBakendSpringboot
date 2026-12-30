/** Creates, changes or shows a role with its permission matrix. Base roles are only shown: the server never edits them. */
import { useState } from 'react';
import { HiOutlineShieldCheck } from 'react-icons/hi2';
import { Button, FormGrid, Input, Modal, Select } from '@/components/ui';
import { useAction } from '@/hooks/api';
import { companyRolesApi } from '@/api/modules/companyRoles';
import type { AuthorizationCompanyRoleDTO, PermissionMatrixDTO } from '@/contracts/generated';
import { PermissionMatrix } from './PermissionMatrix';
import { baseRoleOf, countDifferences, permissionsOf, type PermissionKeys } from './rolePermissions';

const MAX_NAME_LENGTH = 60;
const DEFAULT_BASE_ROLE = 'SELLER';

interface RoleEditorDialogProps {
  /** Null to create a role. */
  role: AuthorizationCompanyRoleDTO | null;
  roles: AuthorizationCompanyRoleDTO[];
  matrix: PermissionMatrixDTO;
  readOnly?: boolean;
  onClose: () => void;
}

export function RoleEditorDialog({ role, roles, matrix, readOnly = false, onClose }: RoleEditorDialogProps) {
  const baseRoles = roles.filter((r) => r.builtIn);
  const permissionsOfBase = (code: string) => permissionsOf(baseRoles.find((r) => r.baseRole === code));
  const [name, setName] = useState(role?.name ?? '');
  const [baseRole, setBaseRole] = useState(role?.baseRole ?? DEFAULT_BASE_ROLE);
  const [granted, setGranted] = useState<PermissionKeys>(() => (role ? permissionsOf(role) : permissionsOfBase(DEFAULT_BASE_ROLE)));
  const [error, setError] = useState('');
  const base = role?.builtIn ? null : permissionsOfBase(baseRole);

  const save = useAction(() => {
    const permissions = [...granted];
    return role?.id ? companyRolesApi.update(role.id, { name: name.trim(), permissions })
      : companyRolesApi.create({ name: name.trim(), baseRole, permissions });
  }, {
    success: (saved) => `Perfil «${saved.name}» ${role ? 'alterado' : 'criado'}.`,
    invalidate: [['config', 'roles']], onSuccess: onClose,
  });

  const toggle = (key: string) => setGranted((current) => {
    const next = new Set(current);
    if (!next.delete(key)) next.add(key);
    return next;
  });
  const startFrom = (code: string) => { setBaseRole(code); setGranted(permissionsOfBase(code)); };
  const submit = () => {
    if (!name.trim()) return setError('O nome do perfil é obrigatório.');
    setError('');
    save.mutate();
  };

  const title = readOnly ? `Perfil — ${role?.name}` : role ? `Alterar Perfil — ${role.name}` : 'Novo Perfil';
  return (
    <Modal open onClose={onClose} size="xl" icon={<HiOutlineShieldCheck />} title={title} subtitle={summary(role, roles, matrix, granted, base)}
      footer={readOnly ? <Button variant="outline" onClick={onClose}>Fechar</Button>
        : <><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      {!readOnly && (
        <FormGrid className="mb-3">
          <Input label="Nome do perfil" value={name} maxLength={MAX_NAME_LENGTH} error={error} onChange={(e) => setName(e.target.value)} autoFocus />
          <Select label="Perfil de base de origem" value={baseRole} disabled={!!role} onChange={(e) => startFrom(e.target.value)}
            hint={role ? 'A origem não muda depois de criado.' : 'Mudar a origem repõe as permissões dela.'}
            options={baseRoles.map((r) => ({ value: r.baseRole ?? '', label: r.name ?? '' }))} />
        </FormGrid>
      )}
      <PermissionMatrix matrix={matrix} granted={granted} base={base} onToggle={readOnly ? undefined : toggle} />
    </Modal>
  );
}

function summary(role: AuthorizationCompanyRoleDTO | null, roles: AuthorizationCompanyRoleDTO[], matrix: PermissionMatrixDTO, granted: PermissionKeys, base: PermissionKeys | null): string {
  if (!base) return 'Perfil de base: não se altera.';
  const count = countDifferences(matrix, granted, base);
  const differences = count === 0 ? 'Igual ao perfil de base' : count === 1 ? '1 diferença do perfil de base' : `${count} diferenças do perfil de base`;
  const origin = role && baseRoleOf(role, roles)?.name;
  return origin ? `${differences} ${origin}.` : `${differences}.`;
}
