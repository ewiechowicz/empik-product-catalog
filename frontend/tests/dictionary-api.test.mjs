import assert from "node:assert/strict";
import test from "node:test";
import {
  bulkUpdate,
  createDictionaryValue,
  getDictionaryAttributes,
  getDictionaryValue,
  getProducts,
  searchDictionary,
  updateProduct,
} from "../src/api.ts";

function mockFetch(context, body, status = 200) {
  return context.mock.method(globalThis, "fetch", async () => Response.json(body, { status }));
}

test("dictionary search sends literal text, page, size and cancellation signal", async (context) => {
  const page = { content: [{ id: 42, value: "50% & Ł" }], page: 1, size: 20, totalElements: 21, totalPages: 2 };
  const fetch = mockFetch(context, page);
  const signal = new AbortController().signal;

  assert.deepEqual(await searchDictionary(7, "50% & Ł", 1, signal), page);
  const [url, options] = fetch.mock.calls[0].arguments;
  const parsed = new URL(url, "http://localhost");
  assert.equal(parsed.pathname, "/api/dictionaries/7/values");
  assert.deepEqual(Object.fromEntries(parsed.searchParams), { search: "50% & Ł", page: "1", size: "20" });
  assert.equal(options.signal, signal);
});

test("inline creation posts the label and exposes a duplicate conflict", async (context) => {
  const fetch = mockFetch(context, { message: "Dictionary value already exists" }, 409);
  await assert.rejects(createDictionaryValue(7, "Example"), /Dictionary value already exists/);
  const [url, options] = fetch.mock.calls[0].arguments;
  assert.equal(url, "/api/dictionaries/7/values");
  assert.equal(options.method, "POST");
  assert.deepEqual(JSON.parse(options.body), { value: "Example" });
});

test("reload resolves the saved filter value and fetches dictionary attributes", async (context) => {
  const value = { id: 42, value: "Example", dictionaryId: 7 };
  const fetch = mockFetch(context, value);
  assert.deepEqual(await getDictionaryValue(42), value);
  await getDictionaryAttributes();
  await getProducts(new URLSearchParams({ dictionaryValueId: "42" }));
  assert.deepEqual(fetch.mock.calls.map((call) => call.arguments[0]), [
    "/api/dictionaries/values/42",
    "/api/dictionaries/attributes",
    "/api/products?dictionaryValueId=42",
  ]);
});

test("product updates preserve multiple values and bulk updates distinguish filter and target", async (context) => {
  const fetch = mockFetch(context, {});
  const attributeValues = [42, 43].map((dictionaryValueId) => ({ attributeCode: "color", dictionaryValueId }));
  await updateProduct(11, { ean: "123", name: "Example", categoryId: 2, status: "ACTIVE", version: 3, attributeValues });
  await bulkUpdate({
    productIds: [],
    allMatching: true,
    dictionaryValueId: 42,
    attributeCode: "color",
    dictionaryValueIdToSet: 43,
  });

  const [productRequest, bulkRequest] = fetch.mock.calls.map((call) => JSON.parse(call.arguments[1].body));
  assert.deepEqual(productRequest.attributeValues, attributeValues);
  assert.equal(productRequest.version, 3);
  assert.equal(bulkRequest.dictionaryValueId, 42);
  assert.equal(bulkRequest.dictionaryValueIdToSet, 43);
});

test("bulk updates wait longer than the proxy and report uncertainty without retrying", async (context) => {
  const controller = new AbortController();
  const timeout = context.mock.method(AbortSignal, "timeout", () => controller.signal);
  const fetch = mockFetch(context, {}, 504);
  const request = { allMatching: true, attributeCode: "color", dictionaryValueIdToSet: 43 };

  await assert.rejects(bulkUpdate(request), /Część zmian mogła zostać zapisana/);
  assert.deepEqual(timeout.mock.calls[0].arguments, [620_000]);
  assert.equal(fetch.mock.calls[0].arguments[1].signal, controller.signal);
  assert.equal(fetch.mock.callCount(), 1);

  fetch.mock.mockImplementation(async () => {
    controller.abort(new DOMException("Timed out", "TimeoutError"));
    throw controller.signal.reason;
  });
  await assert.rejects(bulkUpdate(request), /Część zmian mogła zostać zapisana/);
  assert.equal(fetch.mock.callCount(), 2);

  timeout.mock.mockImplementation(() => new AbortController().signal);
  fetch.mock.mockImplementation(async () => Response.json({ message: "Unknown attribute" }, { status: 400 }));
  await assert.rejects(bulkUpdate(request), /Unknown attribute/);
});
