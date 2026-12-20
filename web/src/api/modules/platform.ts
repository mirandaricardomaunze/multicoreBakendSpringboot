/** Espelha desktop/client/PlatformApiClient.java — consola do superadmin (/api/platform/**). */
import { http } from '@/api/http';
import type {
  ClientVersionUsageDTO, CreateCompanyRequest, CreatePlatformUserRequest, GrantAccessRequest, OnboardCompanyRequest,
  PlatformCompanyDTO, PlatformUserDTO, RecordPaymentRequest, SaveSubscriptionRequest, SubscriptionDTO,
  SubscriptionNoticeDTO, SubscriptionPaymentDTO, SupportMessageDTO, SupportSupportTicketDTO, UpdateCompanyRequest,
} from '@/contracts/generated';

const u = (username: string) => encodeURIComponent(username);

export const platformApi = {
  // ─── Empresas ───
  listCompanies: () => http.get<PlatformCompanyDTO[]>('/api/platform/companies'),
  listClientVersions: () => http.get<ClientVersionUsageDTO[]>('/api/platform/client-versions'),
  createCompany: (req: CreateCompanyRequest) => http.post<PlatformCompanyDTO>('/api/platform/companies', req),
  onboardCompany: (req: OnboardCompanyRequest) => http.post<PlatformCompanyDTO>('/api/platform/companies/onboard', req),
  updateCompany: (id: number, req: UpdateCompanyRequest) => http.put<PlatformCompanyDTO>(`/api/platform/companies/${id}`, req),
  setCompanyActive: (id: number, active: boolean) =>
    http.patch<PlatformCompanyDTO>(`/api/platform/companies/${id}/active`, { active }),
  /** Logótipo (imagem já reduzida) enviado como octet-stream. */
  updateCompanyLogo: (id: number, logo: Blob | ArrayBuffer | Uint8Array) => http.postBytes(`/api/platform/companies/${id}/logo`, logo),

  // ─── Utilizadores globais ───
  listUsers: () => http.get<PlatformUserDTO[]>('/api/platform/users'),
  createUser: (req: CreatePlatformUserRequest) => http.post<PlatformUserDTO>('/api/platform/users', req),
  updateUser: (username: string, name: string) => http.put<PlatformUserDTO>(`/api/platform/users/${u(username)}`, { name }),
  setUserActive: (username: string, active: boolean) =>
    http.patch<PlatformUserDTO>(`/api/platform/users/${u(username)}/active`, { active }),
  resetTwoFactor: (username: string) => http.post(`/api/platform/users/${u(username)}/two-factor/reset`),
  resetPassword: (username: string, password: string) =>
    http.patch(`/api/platform/users/${u(username)}/password`, { password }),
  grantAccess: (username: string, req: GrantAccessRequest) =>
    http.post<PlatformUserDTO>(`/api/platform/users/${u(username)}/access`, req),
  revokeAccess: (username: string, companyId: number) => http.delete(`/api/platform/users/${u(username)}/access/${companyId}`),

  // ─── Assinaturas & pagamentos ───
  listOverview: () => http.get<SubscriptionDTO[]>('/api/platform/subscriptions'),
  saveSubscription: (companyId: number, req: SaveSubscriptionRequest) =>
    http.put<SubscriptionDTO>(`/api/platform/subscriptions/${companyId}`, req),
  sendPlanNotice: (companyId: number) =>
    http.post<SubscriptionNoticeDTO>(`/api/platform/subscriptions/${companyId}/plan-notice`, {}),
  changeSubscriptionStatus: (companyId: number, status: string) =>
    http.patch<SubscriptionDTO>(`/api/platform/subscriptions/${companyId}/status`, { status }),
  listPayments: (companyId: number) => http.get<SubscriptionPaymentDTO[]>(`/api/platform/subscriptions/${companyId}/payments`),
  recordPayment: (companyId: number, req: RecordPaymentRequest) =>
    http.post<SubscriptionPaymentDTO>(`/api/platform/subscriptions/${companyId}/payments`, req),
  planOptions: () => http.get<string[]>('/api/platform/subscriptions/plan-options'),
  methodOptions: () => http.get<string[]>('/api/platform/subscriptions/method-options'),

  // ─── Assistência (lado superadmin) ───
  listAllTickets: () => http.get<SupportSupportTicketDTO[]>('/api/platform/support/tickets'),
  listPlatformMessages: (id: number) => http.get<SupportMessageDTO[]>(`/api/platform/support/tickets/${id}/messages`),
  addSuperAdminReply: (id: number, body: string) =>
    http.post<SupportSupportTicketDTO>(`/api/platform/support/tickets/${id}/messages`, { body }),
  changeTicketStatus: (id: number, status: string) =>
    http.patch<SupportSupportTicketDTO>(`/api/platform/support/tickets/${id}/status`, { status }),
  statusOptions: () => http.get<string[]>('/api/platform/support/tickets/status-options'),
};
