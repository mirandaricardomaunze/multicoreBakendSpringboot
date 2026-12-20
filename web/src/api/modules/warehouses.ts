/** Armazéns — métodos de armazém do desktop/client/InventoryApiClient.java */
import { http } from '@/api/http';
import type { CreateWarehouseRequest, UpdateWarehouseRequest, WarehouseDTO } from '@/contracts/generated';

export const warehousesApi = {
  getWarehousesByCompany: (companyId: number) => http.get<WarehouseDTO[]>('/api/inventory/warehouses', { query: { companyId } }),
  getAllWarehousesByCompany: (companyId: number) => http.get<WarehouseDTO[]>('/api/inventory/warehouses/all', { query: { companyId } }),
  getSalesWarehousesByCompany: (companyId: number) => http.get<WarehouseDTO[]>('/api/inventory/warehouses/sales', { query: { companyId } }),
  createWarehouse: (req: CreateWarehouseRequest) => http.post<WarehouseDTO>('/api/inventory/warehouses', req),
  updateWarehouse: (id: number, req: UpdateWarehouseRequest) => http.put<WarehouseDTO>(`/api/inventory/warehouses/${id}`, req),
  setWarehouseActive: (id: number, active: boolean) =>
    http.patch<WarehouseDTO>(`/api/inventory/warehouses/${id}/active`, undefined, { query: { active } }),
};
