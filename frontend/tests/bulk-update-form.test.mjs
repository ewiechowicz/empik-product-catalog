import assert from "node:assert/strict";
import test from "node:test";
import { ATTRIBUTE_OPTION_PAGE_SIZE, bulkAttributePage, bulkResultSummary, bulkSelection } from "../src/bulkUpdateForm.ts";

test("manual bulk scope counts unique selected IDs and ignores the current filters", () => {
  assert.deepEqual(
    bulkSelection(false, [14, 42, 14], 200, new URLSearchParams("status=ACTIVE")),
    { count: 2, request: { allMatching: false, productIds: [14, 42] } },
  );
});

test("filtered bulk scope uses every matching product and excludes pagination and sorting", () => {
  const filters = new URLSearchParams("name=Router&status=ACTIVE&categoryId=11&dictionaryValueId=42&page=4&size=5&sort=modified");
  const selection = bulkSelection(true, [14], 265, filters);
  assert.equal(selection.count, 265);
  assert.deepEqual(JSON.parse(JSON.stringify(selection.request)), {
    allMatching: true, productIds: [], name: "Router", status: "ACTIVE", categoryId: 11, dictionaryValueId: 42,
  });
  assert.equal(bulkSelection(true, [], undefined, filters).count, undefined);
  assert.equal(bulkSelection(true, [], 0, filters).count, 0);
});

test("bulk result distinguishes the targeted count from successful updates", () => {
  assert.equal(
    bulkResultSummary({ successful: 12, skipped: 3, failed: 2, failedProductIds: [1, 2] }),
    "Objęto operacją: 17. Zaktualizowano: 12. Pominięto: 3. Błędy: 2.",
  );
});

test("attribute options load incrementally and search beyond the first group", () => {
  const attributes = Array.from({ length: 48 }, (_, id) => ({ code: `attr-${id}`, name: `Atrybut ${id}` }));
  attributes[47].name = "Łączność bezprzewodowa i wyjątkowo długa nazwa atrybutu";
  const first = bulkAttributePage(attributes, "", ATTRIBUTE_OPTION_PAGE_SIZE);
  assert.equal(first.options.length, 20);
  assert.equal(first.hasMore, true);
  const next = bulkAttributePage(attributes, "", ATTRIBUTE_OPTION_PAGE_SIZE * 2);
  assert.deepEqual(next.options.slice(0, 20), first.options);
  assert.equal(next.options.length, 40);
  assert.equal(next.hasMore, true);

  const found = bulkAttributePage(attributes, "  LACZNOSC  ", ATTRIBUTE_OPTION_PAGE_SIZE);
  assert.deepEqual(found, { options: [attributes[47]], hasMore: false });
});
