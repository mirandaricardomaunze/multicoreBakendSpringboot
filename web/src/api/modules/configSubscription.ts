/**
 * Espelha MySubscriptionApiClient e os métodos de pagamento móvel de POSApiClient usados pelo
 * SubscriptionRenewalDialog / MobilePaymentWorkflowCoordinator.
 */
import { http } from '@/api/http';
import type {
  InitiateMobilePaymentRequest, MobilePaymentAvailabilityDTO, MobilePaymentResponse, MobilePaymentStatusResponse,
  MySubscriptionDTO, SelfServiceSubscriptionPaymentRequest, SubscriptionPaymentResultDTO, SubscriptionPlanDetailDTO,
} from '@/contracts/generated';

export const subscriptionApi = {
  getMySubscription: () => http.get<MySubscriptionDTO>('/api/subscription/me'),
  listPlans: () => http.get<SubscriptionPlanDetailDTO[]>('/api/subscription/plans'),
  renewSubscription: (req: SelfServiceSubscriptionPaymentRequest) =>
    http.post<SubscriptionPaymentResultDTO>('/api/subscription/renew', req),
  confirmPayment: (transactionId: string) =>
    http.post<SubscriptionPaymentResultDTO>(`/api/subscription/confirm-payment/${encodeURIComponent(transactionId)}`),
};

export const configMobilePaymentApi = {
  initiateMobilePayment: (req: InitiateMobilePaymentRequest) =>
    http.post<MobilePaymentResponse>('/api/pos/mobile-payment/initiate', req),
  getMobilePaymentStatus: (transactionId: string, companyId?: number | null) =>
    http.get<MobilePaymentStatusResponse>(`/api/pos/mobile-payment/${encodeURIComponent(transactionId)}/status`, {
      query: { companyId: companyId ?? undefined },
    }),
  getMobilePaymentAvailability: () => http.get<MobilePaymentAvailabilityDTO>('/api/pos/mobile-payment/availability'),
  simulateCompleteMobilePayment: (transactionId: string, companyId: number | null | undefined, approve: boolean) =>
    http.post<MobilePaymentStatusResponse>(`/api/pos/mobile-payment/${encodeURIComponent(transactionId)}/simulate-complete`, undefined, {
      query: { approve, companyId: companyId ?? undefined },
    }),
};
