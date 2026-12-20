/** Espelha desktop/client/ApiKeyApiClient.java e WebhookApiClient.java (Configurações › Integrações). */
import { http } from '@/api/http';
import type {
  ApiKeyDTO, CreateApiKeyRequest, CreateWebhookSubscriptionRequest, CreatedApiKeyDTO, CreatedWebhookSubscriptionDTO,
  WebhookAlertDTO, WebhookDeliveryDTO, WebhookDeliveryStatus, WebhookSubscriptionDTO,
} from '@/contracts/generated';

const KEYS = '/api/integrations/api-keys';
const HOOKS = '/api/integrations/webhooks';
export const DELIVERY_PAGE_SIZE = 50;

export const apiKeysApi = {
  list: () => http.get<ApiKeyDTO[]>(KEYS),
  create: (req: CreateApiKeyRequest) => http.post<CreatedApiKeyDTO>(KEYS, req),
  revoke: (id: number) => http.post<ApiKeyDTO>(`${KEYS}/${id}/revoke`),
};

export const webhooksApi = {
  list: () => http.get<WebhookSubscriptionDTO[]>(HOOKS),
  create: (req: CreateWebhookSubscriptionRequest) => http.post<CreatedWebhookSubscriptionDTO>(HOOKS, req),
  activate: (id: number) => http.post<WebhookSubscriptionDTO>(`${HOOKS}/${id}/activate`),
  deactivate: (id: number) => http.post<WebhookSubscriptionDTO>(`${HOOKS}/${id}/deactivate`),
  alerts: () => http.get<WebhookAlertDTO[]>(`${HOOKS}/alerts`),
  deliveries: (subscriptionId: number, status?: WebhookDeliveryStatus | null) =>
    http.get<WebhookDeliveryDTO[]>(`${HOOKS}/${subscriptionId}/deliveries`, {
      query: { page: 0, size: DELIVERY_PAGE_SIZE, status: status ?? undefined },
    }),
  resend: (deliveryId: number) => http.post<WebhookDeliveryDTO>(`${HOOKS}/deliveries/${deliveryId}/resend`),
};
