/**
 * Listas de apoio usadas pelos painéis de sector do desktop (gui/sector/**) para os seus selectores.
 * Cada função espelha um método já existente no desktop:
 *  - ComercialApiClient.getAllClients        → CommercialClientApiClient.getClients
 *  - ComercialApiClient.getAllProducts       → CommercialProductApiClient.getAllProducts
 *  - ComercialApiClient.getActiveCategories  → CommercialProductApiClient.getActiveCategories
 *  - ComercialApiClient.getPendingOrdersByCompany / getOutstandingInvoicesByCompany / renderInvoice
 *  - InventoryApiClient.getWarehousesByCompany / getSalesWarehousesByCompany
 *  - FinanceApiClient.getAllAccounts
 *  - ProductionApiClient.listBoms
 */
import { http } from '@/api/http';
import { useSession } from '@/auth/session';
import type {
  BillOfMaterialsDTO, ClientDTO, InvoiceDTO, OrderDTO, ProductCategoryDTO, ProductDTO, TreasuryAccountDTO, WarehouseDTO,
} from '@/contracts/generated';

/** Empresa activa — o equivalente a `CurrentUserContext.getCurrentCompanyId()` usado pelos clientes do desktop. */
export function companyId(): number {
  const id = useSession.getState().activeCompanyId;
  if (id == null) throw new Error('Seleccione uma empresa.');
  return id;
}

/** Chave idempotente (requestKey) como o desktop gera com UUID.randomUUID(). */
export function requestKey(): string {
  return typeof crypto !== 'undefined' && 'randomUUID' in crypto
    ? crypto.randomUUID()
    : `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

export const sectorLookups = {
  getAllClients: () => http.get<ClientDTO[]>('/api/comercial/clients'),
  getAllProducts: () => http.get<ProductDTO[]>('/api/comercial/products'),
  getActiveCategories: () => http.get<ProductCategoryDTO[]>('/api/product-categories', { query: { onlyActive: true } }),
  getPendingOrdersByCompany: () => http.get<OrderDTO[]>('/api/comercial/orders/pending', { query: { companyId: companyId() } }),
  getOutstandingInvoicesByCompany: () => http.get<InvoiceDTO[]>('/api/comercial/invoices/outstanding', { query: { companyId: companyId() } }),
  renderInvoice: (invoiceId: number) => http.getBlob(`/api/print/invoice/${invoiceId}`),
  getWarehousesByCompany: () => http.get<WarehouseDTO[]>('/api/inventory/warehouses', { query: { companyId: companyId() } }),
  getSalesWarehousesByCompany: () => http.get<WarehouseDTO[]>('/api/inventory/warehouses/sales', { query: { companyId: companyId() } }),
  getAllAccounts: () => http.get<TreasuryAccountDTO[]>('/api/finance/accounts'),
  listBoms: () => http.get<BillOfMaterialsDTO[]>('/api/manufacturing/boms'),
};
