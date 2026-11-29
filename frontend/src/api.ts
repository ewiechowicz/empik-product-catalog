export type ProductStatus = "DRAFT" | "ACTIVE";

export interface Completeness {
  populatedRequired: number;
  totalRequired: number;
}
export interface AttributeValue {
  attributeCode: string;
  textValue?: string;
  numberValue?: number;
  booleanValue?: boolean;
  dictionaryValueId?: number;
  dictionaryValue?: string;
}
export interface Product {
  id: number;
  ean: string;
  name: string;
  categoryId: number;
  categoryPath: string;
  status: ProductStatus;
  version: number;
  updatedAt: string;
  completeness: Completeness;
  attributeValues: AttributeValue[];
}
export interface PageResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
export interface Category {
  id: number;
  parentId?: number;
  name: string;
  children: Category[];
}
export interface Attribute {
  id: number;
  code: string;
  name: string;
  type: "TEXT" | "NUMBER" | "BOOLEAN" | "DICTIONARY";
  required: boolean;
  multiValued: boolean;
  dictionaryId?: number;
}
export interface AttributeValueRequest {
  attributeCode: string;
  textValue?: string;
  numberValue?: number;
  booleanValue?: boolean;
  dictionaryValueId?: number;
}
export interface ProductRequest {
  ean: string;
  name: string;
  categoryId: number;
  status: ProductStatus;
  version?: number;
  attributeValues: AttributeValueRequest[];
}
export interface DictionaryValue {
  id: number;
  value: string;
}

class HttpError extends Error {
  readonly status: number;

  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    headers: { "Content-Type": "application/json", ...init?.headers },
    ...init,
  });
  if (!response.ok) {
    let message = `HTTP ${response.status}`;
    try {
      const body = await response.json();
      message = body.message || body.error || message;
    } catch {}
    throw new HttpError(message, response.status);
  }
  if (response.status === 204) return undefined as T;
  return response.json();
}

export function getProducts(params: URLSearchParams) {
  return request<PageResult<Product>>(`/api/products?${params}`);
}
export function getProduct(id: number) {
  return request<Product>(`/api/products/${id}`);
}
export function createProduct(body: ProductRequest) {
  return request<Product>(`/api/products`, {
    method: "POST",
    body: JSON.stringify(body),
  });
}
export function updateProduct(id: number, body: ProductRequest) {
  return request<Product>(`/api/products/${id}`, {
    method: "PUT",
    body: JSON.stringify(body),
  });
}
export function getCategories() {
  return request<Category[]>(`/api/categories`);
}
export function getEffectiveAttributes(categoryId: number) {
  return request<Attribute[]>(`/api/categories/${categoryId}/attributes`);
}
export function getDictionaryAttributes() {
  return request<Attribute[]>("/api/dictionaries/attributes");
}

export function getDictionaryValue(id: number) {
  return request<DictionaryValue & { dictionaryId: number }>(`/api/dictionaries/values/${id}`);
}

export function searchDictionary(
  dictionaryId: number,
  search: string,
  page = 0,
  signal?: AbortSignal,
) {
  return request<PageResult<DictionaryValue>>(
    `/api/dictionaries/${dictionaryId}/values?search=${encodeURIComponent(search)}&page=${page}&size=20`,
    { signal },
  );
}
export function createDictionaryValue(dictionaryId: number, value: string) {
  return request<DictionaryValue>(`/api/dictionaries/${dictionaryId}/values`, {
    method: "POST",
    body: JSON.stringify({ value }),
  });
}

export interface BulkUpdateRequest {
  productIds: number[];
  allMatching: boolean;
  name?: string;
  ean?: string;
  categoryId?: number;
  status?: "DRAFT" | "ACTIVE";
  dictionaryValueId?: number;
  attributeCode: string;
  textValue?: string;
  numberValue?: number;
  booleanValue?: boolean;
  dictionaryValueIdToSet?: number;
}
export interface BulkUpdateResult {
  successful: number;
  skipped: number;
  failed: number;
  failedProductIds: number[];
}
export async function bulkUpdate(body: BulkUpdateRequest) {
  // Allow Nginx to return its timeout response before aborting the browser request.
  const signal = AbortSignal.timeout(620_000);
  try {
    return await request<BulkUpdateResult>("/api/products/bulk/attribute", {
      method: "POST",
      body: JSON.stringify(body),
      signal,
    });
  } catch (reason) {
    if (signal.aborted || reason instanceof TypeError
      || (reason instanceof HttpError && reason.status >= 500)) {
      throw new Error("Nie udało się potwierdzić wyniku aktualizacji. Część zmian mogła zostać zapisana. Sprawdź produkty przed ponowieniem.");
    }
    throw reason;
  }
}
