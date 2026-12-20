/** Espelha desktop/client/ProductionApiClient.java (+ leituras auxiliares usadas pelo ManufacturingPanel). */
import { http } from '@/api/http';
import type {
  BillOfMaterialsDTO, CreateBomRequest, CreateProductionOrderRequest, ProductDTO, ProductionOrderDTO, WarehouseDTO,
} from '@/contracts/generated';

export const manufacturingApi = {
  listBoms: () => http.get<BillOfMaterialsDTO[]>('/api/manufacturing/boms'),
  getBom: (id: number) => http.get<BillOfMaterialsDTO>(`/api/manufacturing/boms/${id}`),
  createBom: (req: CreateBomRequest) => http.post<BillOfMaterialsDTO>('/api/manufacturing/boms', req),
  listOrders: () => http.get<ProductionOrderDTO[]>('/api/manufacturing/orders'),
  getOrder: (id: number) => http.get<ProductionOrderDTO>(`/api/manufacturing/orders/${id}`),
  createOrder: (req: CreateProductionOrderRequest) => http.post<ProductionOrderDTO>('/api/manufacturing/orders', req),
  startOrder: (id: number) => http.post<ProductionOrderDTO>(`/api/manufacturing/orders/${id}/start`),
  completeOrder: (id: number, producedQuantity?: number | null) =>
    http.post<ProductionOrderDTO>(`/api/manufacturing/orders/${id}/complete`, undefined, { query: { producedQuantity: producedQuantity ?? undefined } }),
  cancelOrder: (id: number) => http.post<ProductionOrderDTO>(`/api/manufacturing/orders/${id}/cancel`),

  /** CommercialProductApiClient.getAllProducts */
  getAllProducts: () => http.get<ProductDTO[]>('/api/comercial/products'),
  /** InventoryApiClient.getWarehousesByCompany */
  getWarehousesByCompany: (companyId: number) => http.get<WarehouseDTO[]>('/api/inventory/warehouses', { query: { companyId } }),
};
