/** Espelha desktop/client/OnlineShopApiClient.java */
import { http } from '@/api/http';
import { useSession } from '@/auth/session';
import type {
  OnlineShopPublicationDTO, OnlineShopSettingsDTO, OnlineShopUnbilledOrderDTO, SaveOnlineShopSettingsRequest,
  SetOnlineShopPublicationRequest, WarehouseDTO,
} from '@/contracts/generated';

const SETTINGS = '/api/online-shop/settings';
const PRODUCTS = '/api/online-shop/products/';
const publicationPath = (productId: number) => `${PRODUCTS}${productId}/published`;

export const onlineShopApi = {
  settings: () => http.get<OnlineShopSettingsDTO>(SETTINGS),
  saveSettings: (req: SaveOnlineShopSettingsRequest) => http.put<OnlineShopSettingsDTO>(SETTINGS, req),
  isPublished: (productId: number) =>
    http.get<OnlineShopPublicationDTO | null>(publicationPath(productId)).then((p) => !!p?.published),
  setPublished: (productId: number, published: boolean) =>
    http.put<OnlineShopPublicationDTO>(publicationPath(productId), { published } satisfies SetOnlineShopPublicationRequest),
  unbilledOrders: () => http.get<OnlineShopUnbilledOrderDTO[]>('/api/online-shop/orders/unbilled'),
  /** InventoryApiClient.getSalesWarehousesByCompany(empresa activa) */
  salesWarehouses: () =>
    http.get<WarehouseDTO[]>('/api/inventory/warehouses/sales', { query: { companyId: useSession.getState().activeCompanyId ?? undefined } }),
};
