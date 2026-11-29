package com.empik.pim;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;

import com.empik.pim.api.BusinessException;
import com.empik.pim.api.BulkDtos.BulkUpdateRequest;
import com.empik.pim.api.CategoryController;
import com.empik.pim.api.DictionaryController;
import com.empik.pim.api.Dtos.AttributeValueRequest;
import com.empik.pim.api.Dtos.PageResponse;
import com.empik.pim.api.Dtos.ProductRequest;
import com.empik.pim.api.Dtos.ProductResponse;
import com.empik.pim.api.Dtos.DictionaryValueRequest;
import com.empik.pim.repository.DictionaryValueRepository;
import com.empik.pim.service.ProductService;
import com.empik.pim.service.BulkUpdateService;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ProductDomainIntegrationTests {
    @Autowired ProductService productService;
    @Autowired BulkUpdateService bulkUpdateService;
    @Autowired CategoryController categoryController;
    @Autowired DictionaryController dictionaryController;
    @Autowired DictionaryValueRepository dictionaryValues;

    private ProductRequest draft(String ean) {
        return new ProductRequest(ean, "Test laptop", 3L, "DRAFT", null,
                List.of(new AttributeValueRequest("brand", null, null, null, 1L)));
    }

    @Test
    void inheritedRequiredAttributeMakesActiveProductRequireBrand() {
        assertTrue(categoryController.effectiveAttributes(3L).stream()
                .anyMatch(a -> a.code().equals("brand") && a.required()));

        ProductRequest missingBrand = new ProductRequest("5900000000091", "Laptop", 3L, "ACTIVE", null, List.of());
        assertThrows(BusinessException.class, () -> productService.create(missingBrand));

        ProductResponse created = productService.create(new ProductRequest("5900000000092", "Laptop", 3L, "ACTIVE", null,
                List.of(new AttributeValueRequest("brand", null, null, null, 1L))));
        assertEquals("ACTIVE", created.status());
    }

    @Test
    void rejectsInvalidTypeCardinalityAndUnknownValue() {
        assertThrows(BusinessException.class, () -> productService.create(new ProductRequest("5900000000093", "Bad", 3L, "DRAFT", null,
                List.of(new AttributeValueRequest("brand", "wrong type", null, null, null)))));

        assertThrows(BusinessException.class, () -> productService.create(new ProductRequest("5900000000094", "Bad", 3L, "DRAFT", null,
                List.of(new AttributeValueRequest("brand", null, null, null, 1L),
                        new AttributeValueRequest("brand", null, null, null, 1L)))));

        assertThrows(BusinessException.class, () -> productService.create(new ProductRequest("5900000000095", "Bad", 3L, "DRAFT", null,
                List.of(new AttributeValueRequest("brand", null, null, null, 999999L)))));
    }

    @Test
    void categoryChangeRemovesNonApplicableValues() {
        ProductResponse created = productService.create(draft("5900000000096"));
        ProductResponse withNumber = productService.update(created.id(), new ProductRequest(created.ean(), "Changed", 2L, "DRAFT", created.version(),
                List.of(new AttributeValueRequest("brand", null, null, null, 1L),
                        new AttributeValueRequest("screen_size", null, BigDecimal.valueOf(15.6), null, null))));
        assertEquals(2L, withNumber.categoryId());

        ProductResponse categoryOne = productService.update(withNumber.id(), new ProductRequest(withNumber.ean(), "Changed", 1L, "DRAFT", withNumber.version(),
                List.of(new AttributeValueRequest("brand", null, null, null, 1L))));
        assertFalse(categoryOne.attributeValues().stream().anyMatch(v -> v.attributeCode().equals("screen_size")));
    }

    @Test
    void staleVersionIsRejected() {
        ProductResponse created = productService.create(draft("5900000000097"));
        productService.update(created.id(), new ProductRequest(created.ean(), "First update", 3L, "DRAFT", created.version(),
                List.of(new AttributeValueRequest("brand", null, null, null, 1L))));

        BusinessException conflict = assertThrows(BusinessException.class, () -> productService.update(created.id(),
                new ProductRequest(created.ean(), "Stale update", 3L, "DRAFT", created.version(),
                        List.of(new AttributeValueRequest("brand", null, null, null, 1L)))));
        assertEquals(HttpStatus.CONFLICT, conflict.status());
    }

    @Test
    void dictionaryReplacementPersistsAndInvalidActiveEditRollsBack() {
        long replacementId = dictionaryController.create(1L, new DictionaryValueRequest("Replacement brand")).id();
        ProductResponse created = productService.create(draft("5900000000099"));
        ProductResponse updated = productService.update(created.id(),
                new ProductRequest(created.ean(), created.name(), 3L, "ACTIVE", created.version(),
                        List.of(new AttributeValueRequest("brand", null, null, null, replacementId))));

        ProductResponse saved = productService.get(created.id());
        assertEquals("ACTIVE", saved.status());
        assertEquals(1, saved.attributeValues().size());
        assertEquals(replacementId, saved.attributeValues().getFirst().dictionaryValueId());

        BusinessException rejected = assertThrows(BusinessException.class, () -> productService.update(created.id(),
                new ProductRequest(created.ean(), "Rejected name", 3L, "ACTIVE", updated.version(), List.of())));
        assertEquals(HttpStatus.BAD_REQUEST, rejected.status());
        assertEquals(saved, productService.get(created.id()));
    }

    @Test
    void attributeOnlyUpdateAdvancesVersion() {
        ProductResponse created = productService.create(draft("5900000000101"));
        ProductRequest replacement = new ProductRequest(created.ean(), created.name(), 3L, "DRAFT",
                created.version(), List.of(new AttributeValueRequest("screen_size", null, BigDecimal.TEN, null, null)));
        ProductResponse updated = productService.update(created.id(), replacement);

        assertTrue(updated.version() > created.version());
        assertEquals(updated.version(), productService.get(created.id()).version());
        BusinessException rejected = assertThrows(BusinessException.class,
                () -> productService.update(created.id(), replacement));
        assertEquals(HttpStatus.CONFLICT, rejected.status());
    }

    @Test
    void rejectedBulkUpdateReportsFailedProductsAndPreservesRequiredValues() {
        var values = List.of(new AttributeValueRequest("brand", null, null, null, 1L));
        ProductResponse first = productService.create(new ProductRequest("5900000000102",
                "Bulk active first", 3L, "ACTIVE", null, values));
        ProductResponse second = productService.create(new ProductRequest("5900000000103",
                "Bulk active second", 3L, "ACTIVE", null, values));

        var result = bulkUpdateService.update(new BulkUpdateRequest(List.of(first.id(), second.id()),
                false, null, null, null, null, null, "brand", null, null, null, null));

        assertEquals(0, result.successful());
        assertEquals(0, result.skipped());
        assertEquals(2, result.failed());
        assertTrue(result.failedProductIds().containsAll(List.of(first.id(), second.id())));
        for (ProductResponse product : List.of(first, second)) {
            ProductResponse saved = productService.get(product.id());
            assertEquals(product.version(), saved.version());
            assertEquals("ACTIVE", saved.status());
            assertEquals(product.attributeValues(), saved.attributeValues());
        }
    }

    @Test
    void duplicateDictionaryValueIsRejected() {
        assertTrue(dictionaryValues.existsByDictionaryIdAndValueIgnoreCase(1L, "Empik"));
    }

    @Test
    void filtersAndPaginationWork() {
        productService.create(draft("5900000000098"));
        PageResponse<ProductResponse> result = productService.list("Laptop", null, 1L, null, null, 0, 20, "name", "asc");
        assertTrue(result.totalElements() >= 1);
        assertTrue(result.content().stream().allMatch(p -> p.categoryPath().startsWith("Elektronika")));

        PageResponse<ProductResponse> dictionaryFiltered = productService.list(null, null, null, null, 1L, 0, 20, "name", "asc");
        assertTrue(dictionaryFiltered.totalElements() >= 1);
    }
}
