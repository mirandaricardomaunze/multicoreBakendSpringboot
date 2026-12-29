/** Pure rules of the permission matrix (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.6). */
import type { AuthorizationCompanyRoleDTO, PermissionAreaDTO, PermissionMatrixDTO } from '@/contracts/generated';

export type PermissionKeys = ReadonlySet<string>;

/** Key of a cell, as the server stores it. */
export const permissionKey = (areaKey?: string | null, actionKey?: string | null) => `${areaKey}.${actionKey}`;

export const permissionsOf = (role?: AuthorizationCompanyRoleDTO | null): PermissionKeys => new Set(role?.permissions ?? []);

export const differsFromBase = (key: string, granted: PermissionKeys, base: PermissionKeys) => granted.has(key) !== base.has(key);

/** The areas a company role can open; the others belong to the administrator whatever the role says. */
const grantableAreas = (matrix: PermissionMatrixDTO): PermissionAreaDTO[] => (matrix.areas ?? []).filter((a) => !a.administratorOnly);

const grantableKeys = (matrix: PermissionMatrixDTO) => grantableAreas(matrix).flatMap((a) => (a.actions ?? []).map((action) => permissionKey(a.key, action)));

export const countGranted = (matrix: PermissionMatrixDTO, granted: PermissionKeys) => grantableKeys(matrix).filter((key) => granted.has(key)).length;

export const countDifferences = (matrix: PermissionMatrixDTO, granted: PermissionKeys, base: PermissionKeys) =>
  grantableKeys(matrix).filter((key) => differsFromBase(key, granted, base)).length;

export const baseRoleOf = (role: AuthorizationCompanyRoleDTO, roles: AuthorizationCompanyRoleDTO[]) =>
  roles.find((r) => r.builtIn && r.baseRole === role.baseRole);
