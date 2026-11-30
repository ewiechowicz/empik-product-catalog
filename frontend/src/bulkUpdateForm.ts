import type { Attribute, BulkUpdateRequest, BulkUpdateResult } from "./api";

export const ATTRIBUTE_OPTION_PAGE_SIZE = 20;

export function bulkSelection(
  allMatching: boolean,
  selectedIds: number[],
  filteredTotal: number | undefined,
  filters: URLSearchParams,
): {
  count: number | undefined;
  request: Omit<BulkUpdateRequest, "attributeCode" | "dictionaryValueIdToSet">;
} {
  if (!allMatching) {
    const productIds = [...new Set(selectedIds)];
    return { count: productIds.length, request: { allMatching, productIds } };
  }
  const status = filters.get("status");
  const categoryId = filters.get("categoryId");
  const dictionaryValueId = filters.get("dictionaryValueId");
  return {
    count: filteredTotal,
    request: {
      allMatching,
      productIds: [],
      name: filters.get("name") || undefined,
      ean: filters.get("ean") || undefined,
      status: status === "DRAFT" || status === "ACTIVE" ? status : undefined,
      categoryId: categoryId ? Number(categoryId) : undefined,
      dictionaryValueId: dictionaryValueId ? Number(dictionaryValueId) : undefined,
    },
  };
}

export function bulkResultSummary(result: BulkUpdateResult) {
  const format = (count: number) => count.toLocaleString("pl-PL");
  return `Objęto operacją: ${format(result.successful + result.skipped + result.failed)}. Zaktualizowano: ${format(result.successful)}. Pominięto: ${format(result.skipped)}. Błędy: ${format(result.failed)}.`;
}

export function bulkAttributePage(attributes: Attribute[], search: string, limit: number) {
  const normalize = (value: string) => value.toLocaleLowerCase("pl-PL")
    .normalize("NFD").replace(/\p{Diacritic}/gu, "").replace(/ł/g, "l");
  const term = normalize(search.trim());
  const matches = attributes.filter((attribute) => normalize(attribute.name).includes(term));
  return { options: matches.slice(0, limit), hasMore: matches.length > limit };
}
