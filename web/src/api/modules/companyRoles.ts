/** Roles of the active company (CompanyRoleController), managed only by the administrator. */
import { http } from '@/api/http';
import type {
  AuthorizationCompanyRoleDTO, CreateCompanyRoleRequest, PermissionMatrixDTO, UpdateCompanyRoleRequest,
} from '@/contracts/generated';

export const companyRolesApi = {
  list: () => http.get<AuthorizationCompanyRoleDTO[]>('/api/company-roles'),
  matrix: () => http.get<PermissionMatrixDTO>('/api/company-roles/matrix'),
  create: (req: CreateCompanyRoleRequest) => http.post<AuthorizationCompanyRoleDTO>('/api/company-roles', req),
  update: (id: number, req: UpdateCompanyRoleRequest) => http.put<AuthorizationCompanyRoleDTO>(`/api/company-roles/${id}`, req),
  delete: (id: number) => http.delete(`/api/company-roles/${id}`),
};
