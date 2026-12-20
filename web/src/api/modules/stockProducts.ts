/** Espelha desktop/client/CommercialProductApiClient.java (artigos usados no stock e nas compras). */
import { http } from '@/api/http';
import type { CreateProductRequest, PageResponse, ProductCategoryDTO, ProductDTO, TaxRateDTO } from '@/contracts/generated';

export const stockProductsApi = {
  getAllProducts: () => http.get<ProductDTO[]>('/api/comercial/products'),
  getProductsPage: (query: string | null, categoryId: number | null, page: number, size: number) =>
    http.get<PageResponse<ProductDTO>>('/api/comercial/products/page', { query: { page, size, query: query?.trim() || undefined, categoryId } }),
  findProductByBarcode: (barcode: string) => http.get<ProductDTO>('/api/comercial/products/by-barcode', { query: { barcode } }),
  getActiveCategories: () => http.get<ProductCategoryDTO[]>('/api/product-categories', { query: { onlyActive: true } }),
  getActiveVatRates: () => http.get<TaxRateDTO[]>('/api/comercial/vat-rates'),
  createProduct: (req: CreateProductRequest) => http.post<ProductDTO>('/api/comercial/products', req),
  updateProduct: (id: number, req: CreateProductRequest) => http.put<ProductDTO>(`/api/comercial/products/${id}`, req),
  updateProductImage: (productId: number, image: Blob | ArrayBuffer | Uint8Array) =>
    http.postBytes(`/api/comercial/products/${productId}/image`, image),
};
