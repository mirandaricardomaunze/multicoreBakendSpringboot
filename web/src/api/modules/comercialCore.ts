/**
 * Comercial — consultas de apoio usadas pelo ComercialPanel do desktop.
 * Espelha: CommercialClientApiClient (clientes/crédito), CommercialProductApiClient (artigos),
 * InventoryApiClient.getWarehousesByCompany, CommercialInvoiceApiClient.getActiveBusinessUnits/treasuryAccounts
 * e PrintApiClient (estado de impressão, reimpressão autorizada, exportação de tabela).
 */
import { http } from '@/api/http';
import { useSession } from '@/auth/session';
import type {
  DocumentScopeDTO,
  BusinessUnitDTO, ClientCreditEligibilityDTO, ClientDTO, DocumentPrintStatusDTO, PageResponse, POSCatalogItemDTO,
  ProductDTO, ReprintAuthorizationRequest, SensitiveDocumentType, TableExportRequest, TaxRateDTO, TreasuryAccountDTO, WarehouseDTO,
} from '@/contracts/generated';

/** Empresa activa (CurrentUserContext.getCurrentCompanyId do desktop). */
export const activeCompanyId = () => useSession.getState().activeCompanyId ?? undefined;

export const comercialCoreApi = {
  /** Whether the sales lists hold only the documents the user created (PERMISSOES_PROFISSIONAIS_SPEC §7.7). */
  getDocumentScope: () => http.get<DocumentScopeDTO>('/api/comercial/document-scope'),
  // CommercialClientApiClient
  getClients: () => http.get<ClientDTO[]>('/api/comercial/clients'),
  getClientCreditEligibility: (clientId: number) =>
    http.get<ClientCreditEligibilityDTO>(`/api/comercial/clients/${clientId}/credit-eligibility`),

  // CommercialProductApiClient
  getAllProducts: () => http.get<ProductDTO[]>('/api/comercial/products'),
  getProductsPage: (query: string, categoryId: number | null, page: number, size: number) =>
    http.get<PageResponse<ProductDTO>>('/api/comercial/products/page', {
      query: { page, size, query: query.trim() || undefined, categoryId: categoryId ?? undefined },
    }),
  findProductByBarcode: (barcode: string) => http.get<ProductDTO>('/api/comercial/products/by-barcode', { query: { barcode } }),
  getPOSCatalogPage: (query: string, availableOnly: boolean, warehouseId: number | null, page: number, size: number) =>
    http.get<PageResponse<POSCatalogItemDTO>>('/api/comercial/products/pos-catalog/page', {
      query: { query, availableOnly, warehouseId: warehouseId ?? undefined, page, size },
    }),
  getActiveVatRates: () => http.get<TaxRateDTO[]>('/api/comercial/vat-rates'),

  // InventoryApiClient.getWarehousesByCompany
  getWarehouses: () => http.get<WarehouseDTO[]>('/api/inventory/warehouses', { query: { companyId: activeCompanyId() } }),
  // CommercialInvoiceApiClient.getActiveBusinessUnits
  getActiveBusinessUnits: () => http.get<BusinessUnitDTO[]>('/api/business-units/active', { query: { companyId: activeCompanyId() } }),
  // CommercialInvoiceApiClient.treasuryAccounts / FinanceApiClient.getAllAccounts
  treasuryAccounts: () => http.get<TreasuryAccountDTO[]>('/api/finance/accounts'),

  // PrintApiClient
  getPrintStatus: (type: SensitiveDocumentType, documentId: number) =>
    http.get<DocumentPrintStatusDTO>(`/api/print/status/${type}/${documentId}`),
  getPrintStatuses: (type: SensitiveDocumentType, ids: number[]) =>
    ids.length === 0 ? Promise.resolve([] as DocumentPrintStatusDTO[])
      : http.get<DocumentPrintStatusDTO[]>(`/api/print/status/${type}`, { query: { ids: ids.join(',') } }),
  reprint: (type: SensitiveDocumentType, documentId: number, req: ReprintAuthorizationRequest) =>
    http.postForBlob(`/api/print/${type}/${documentId}/reprint`, req),
  renderTable: (req: TableExportRequest) => http.postForBlob('/api/print/table', req, 'application/pdf', { query: { companyId: activeCompanyId() } }),
};
