/** Espelha desktop/client/InventoryApiClient.java (+ PrintApiClient usado no ecrã de stock). */
import { http } from '@/api/http';
import type {
  CreateStockAdjustmentRequest, PageResponse, ProductBatchDTO, RegisterMovementRequest, RegisterPackagedEntryRequest, StockAlertDTO, StockDTO,
  StockMovementDTO, StockValuationDTO, TableExportRequest,
} from '@/contracts/generated';
import { warehousesApi } from './warehouses';

function plusDays(days: number): string {
  const d = new Date(Date.now() + days * 86400000);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

export const inventoryApi = {
  ...warehousesApi,
  getStocksByCompany: (companyId: number) => http.get<StockDTO[]>('/api/inventory/stocks', { query: { companyId } }),
  /** Stock at cost, the same figure as the trial balance (manager or admin). */
  getValuation: (companyId: number) => http.get<StockValuationDTO>('/api/inventory/valuation', { query: { companyId } }),
  findOutOfStockProducts: (companyId: number) => http.get<StockAlertDTO[]>('/api/inventory/out-of-stock', { query: { companyId } }),
  getMovementsByCompany: (companyId: number) => http.get<StockMovementDTO[]>('/api/inventory/movements', { query: { companyId } }),
  getMovementsPageByCompany: (companyId: number, page: number, size: number) =>
    http.get<PageResponse<StockMovementDTO>>('/api/inventory/movements/page', { query: { companyId, page, size } }),
  registerMovement: (req: RegisterMovementRequest) => http.post<StockMovementDTO>('/api/inventory/movements', req),
  /** Stock entry by boxes (CADASTRO_POR_CAIXAS_SPEC §6): the server works out and checks the total units. */
  registerPackagedEntry: (req: RegisterPackagedEntryRequest) => http.post<StockMovementDTO>('/api/inventory/movements/packaged', req),
  adjustStock: (req: CreateStockAdjustmentRequest) => http.post<StockMovementDTO>('/api/inventory/adjustments', req),
  findBatchesByCompany: (companyId: number) => http.get<ProductBatchDTO[]>('/api/inventory/batches', { query: { companyId } }),
  findExpiringBatches: (companyId: number, daysAhead: number) =>
    http.get<ProductBatchDTO[]>('/api/inventory/batches/expiring', { query: { companyId, before: plusDays(daysAhead) } }),
  findNextFEFO: (productId: number, warehouseId: number) =>
    http.get<ProductBatchDTO | null>('/api/inventory/batches/next-fefo', { query: { productId, warehouseId } }),
  isStockCountLocked: async (companyId: number) =>
    (await http.get<boolean>('/api/inventory/stock-count-lock', { query: { companyId } })) === true,
  setStockCountLocked: (companyId: number, locked: boolean) =>
    http.post('/api/inventory/stock-count-lock', undefined, { query: { companyId, locked } }),
  renderInventoryReport: (companyId: number, warehouseId?: number | null) =>
    http.getBlob('/api/print/inventory', 'application/pdf', { query: { companyId, warehouseId } }),
  renderCountSheet: (companyId: number, warehouseId?: number | null) =>
    http.getBlob('/api/print/inventory-count-sheet', 'application/pdf', { query: { companyId, warehouseId } }),
  /** Etiquetas: productIds vão separados por vírgula, como no desktop. */
  renderProductLabels: (companyId: number, productIds: number[], copies: number, lotNumber?: string, expiryDate?: string, layout = 'A4') =>
    http.getBlob('/api/print/product-label', 'application/pdf', {
      query: { companyId, productIds: productIds.join(','), copies, lotNumber: lotNumber?.trim() || undefined, expiryDate: expiryDate?.trim() || undefined, layout },
    }),
  /** PrintApiClient.renderValuedInventoryBook */
  renderValuedInventoryBook: (companyId: number, fiscalYear?: number) =>
    http.getBlob('/api/print/valued-inventory-book', 'application/pdf', { query: { companyId, fiscalYear } }),
  /** PrintApiClient.renderTable (exportação PDF de uma tabela filtrada). */
  renderTable: (companyId: number, req: TableExportRequest) =>
    http.postForBlob('/api/print/table', req, 'application/pdf', { query: { companyId } }),
};
