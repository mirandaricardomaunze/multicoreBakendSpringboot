/** Espelha desktop/client/ProductCategoryApiClient.java */
import { http } from '@/api/http';
import type { CreateProductCategoryRequest, ProductCategoryDTO } from '@/contracts/generated';

export const categoriesApi = {
  list: () => http.get<ProductCategoryDTO[]>('/api/product-categories'),
  create: (req: CreateProductCategoryRequest) => http.post<ProductCategoryDTO>('/api/product-categories', req),
  update: (id: number, req: CreateProductCategoryRequest) => http.put<ProductCategoryDTO>(`/api/product-categories/${id}`, req),
  setActive: (id: number, active: boolean) => http.post(`/api/product-categories/${id}/${active ? 'activate' : 'deactivate'}`),
};
