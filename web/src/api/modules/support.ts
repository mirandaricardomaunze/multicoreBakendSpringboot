/** Espelha desktop/client/SupportApiClient.java (pedidos de suporte da empresa). */
import { http } from '@/api/http';
import type { SupportCreateTicketRequest, SupportMessageDTO, SupportSupportTicketDTO } from '@/contracts/generated';

export const supportApi = {
  listCompanyTickets: () => http.get<SupportSupportTicketDTO[]>('/api/support/tickets'),
  openTicket: (req: SupportCreateTicketRequest) => http.post<SupportSupportTicketDTO>('/api/support/tickets', req),
  listCompanyMessages: (id: number) => http.get<SupportMessageDTO[]>(`/api/support/tickets/${id}/messages`),
  addCompanyMessage: (id: number, body: string) => http.post(`/api/support/tickets/${id}/messages`, { body }),
};
