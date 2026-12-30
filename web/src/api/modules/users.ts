/** Espelha desktop/client/UserApiClient.java */
import { http } from '@/api/http';
import type { AppUserDTO, VerifyManagerPinResponse } from '@/contracts/generated';

const u = (username: string) => `/api/users/${encodeURIComponent(username)}`;

export const usersApi = {
  getAllUsers: () => http.get<AppUserDTO[]>('/api/users'),
  createUser: (username: string, name: string, password: string, role: string) =>
    http.post<AppUserDTO>('/api/users', { username, name, password, role }),
  updateUserName: (username: string, name: string) => http.put<AppUserDTO>(`${u(username)}/name`, { name }),
  updateCompanyRole: (username: string, role: string) => http.patch<AppUserDTO>(`${u(username)}/role`, { role }),
  assignCompanyRole: (username: string, companyRoleId: number) => http.patch<AppUserDTO>(`${u(username)}/company-role`, { companyRoleId }),
  setManagerPin: (username: string, pin: string) => http.post(`${u(username)}/pin`, { pin }),
  verifyManagerPin: (pin: string) => http.post<VerifyManagerPinResponse>('/api/users/verify-pin', { pin }),
  resetPassword: (username: string, newPassword: string) => http.post(`${u(username)}/reset-password`, { newPassword }),
  toggleStatus: (username: string, active: boolean) => http.patch<AppUserDTO>(`${u(username)}/status`, { active }),
};
