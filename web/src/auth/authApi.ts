/** Fluxo de login — espelha `AuthApiClient` do desktop (2FA, troca de password, configuração 2FA). */
import { http } from '@/api/http';
import type { LoginResponse, TwoFactorSetup } from '@/contracts/generated';

/** Canal vazio = mesmo comportamento do desktop (o canal PORTAL é o portal do gestor, mais restrito). */
export function login(username: string, password: string, totpCode?: string | null) {
  return http.post<LoginResponse>('/api/auth/login', { username, password, totpCode: totpCode || null, channel: null }, { anonymous: true });
}
export function changePassword(restrictedToken: string, currentPassword: string, newPassword: string) {
  return http.post('/api/auth/change-password', { currentPassword, newPassword }, { token: restrictedToken });
}
export function beginTwoFactorSetup(restrictedToken: string) {
  return http.post<TwoFactorSetup>('/api/auth/2fa/setup', undefined, { token: restrictedToken });
}
export function confirmTwoFactorSetup(restrictedToken: string, code: string) {
  return http.post('/api/auth/2fa/confirm', { code }, { token: restrictedToken });
}
export function logout() {
  return http.post('/api/auth/logout').catch(() => undefined);
}
