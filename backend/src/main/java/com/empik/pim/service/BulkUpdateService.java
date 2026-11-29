package com.empik.pim.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.empik.pim.api.BusinessException;
import com.empik.pim.api.BulkDtos.BulkUpdateRequest;
import com.empik.pim.api.BulkDtos.BulkUpdateResult;
import com.empik.pim.api.Dtos.AttributeValueRequest;
import com.empik.pim.api.Dtos.ProductRequest;
import com.empik.pim.domain.Category;
import com.empik.pim.domain.Product;
import com.empik.pim.repository.CategoryRepository;
import com.empik.pim.repository.ProductRepository;
import com.empik.pim.repository.AttributeDefinitionRepository;

@Service
public class BulkUpdateService {
    private static final int BATCH_SIZE = 500;

    private final ProductRepository products;
    private final AttributeDefinitionRepository attributes;
    private final CategoryRepository categories;
    private final ProductService productService;
    private final TransactionTemplate productTransaction;

    public BulkUpdateService(ProductRepository products, AttributeDefinitionRepository attributes,
                             CategoryRepository categories, ProductService productService,
                             PlatformTransactionManager transactionManager) {
        this.products = products;
        this.attributes = attributes;
        this.categories = categories;
        this.productService = productService;
        this.productTransaction = new TransactionTemplate(transactionManager);
        this.productTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public BulkUpdateResult update(BulkUpdateRequest request) {
        Long attributeId = attributes.findByCode(request.attributeCode())
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "Unknown attribute: " + request.attributeCode())).getId();

        List<Long> selectedIds;
        if (request.allMatching()) {
            selectedIds = matchingIds(request);
        } else {
            if (request.productIds() == null || request.productIds().isEmpty()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "No products selected");
            }
            selectedIds = new ArrayList<>(new HashSet<>(request.productIds()));
        }

        int successful = 0;
        int skipped = 0;
        int failed = 0;
        List<Long> failedIds = new ArrayList<>();

        for (int start = 0; start < selectedIds.size(); start += BATCH_SIZE) {
            int end = Math.min(start + BATCH_SIZE, selectedIds.size());
            List<Long> batch = selectedIds.subList(start, end);

            for (Long id : batch) {
                try {
                    if (Boolean.TRUE.equals(productTransaction.execute(status -> updateProduct(id, attributeId, request)))) {
                        successful++;
                    } else {
                        skipped++;
                    }
                } catch (RuntimeException ex) {
                    failed++;
                    failedIds.add(id);
                }
            }
        }

        return new BulkUpdateResult(successful, skipped, failed, failedIds);
    }

    private boolean updateProduct(Long id, Long attributeId, BulkUpdateRequest request) {
        Product product = products.findById(id).orElse(null);
        if (product == null || productService.effectiveAttributes(product.getCategory()).stream()
                .noneMatch(attribute -> attribute.getId().equals(attributeId))) {
            return false;
        }

        List<AttributeValueRequest> values = new ArrayList<>();
        for (var existing : product.getAttributeValues()) {
            if (!existing.getAttribute().getId().equals(attributeId)) {
                values.add(new AttributeValueRequest(existing.getAttribute().getCode(),
                        existing.getTextValue(), existing.getNumberValue(), existing.getBooleanValue(),
                        existing.getDictionaryValue() == null ? null : existing.getDictionaryValue().getId()));
            }
        }
        values.add(new AttributeValueRequest(request.attributeCode(), request.textValue(),
                request.numberValue(), request.booleanValue(), request.dictionaryValueIdToSet()));
        productService.update(id, new ProductRequest(product.getEan(), product.getName(),
                product.getCategory().getId(), product.getStatus().name(), product.getVersion(), values));
        return true;
    }

    private List<Long> matchingIds(BulkUpdateRequest request) {
        Specification<Product> specification = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (request.name() != null && !request.name().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + request.name().toLowerCase() + "%"));
            }
            if (request.ean() != null && !request.ean().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("ean")), "%" + request.ean().toLowerCase() + "%"));
            }
            if (request.categoryId() != null) {
                Set<Long> categoryIds = descendantCategoryIds(request.categoryId());
                predicates.add(root.get("category").get("id").in(categoryIds));
            }
            if (request.status() != null && !request.status().isBlank()) {
                predicates.add(cb.equal(root.get("status"), Product.Status.valueOf(request.status().toUpperCase())));
            }
            if (request.dictionaryValueId() != null) {
                var subquery = query.subquery(Long.class);
                var pav = subquery.from(com.empik.pim.domain.ProductAttributeValue.class);
                subquery.select(pav.get("id"));
                subquery.where(cb.and(
                        cb.equal(pav.get("product").get("id"), root.get("id")),
                        cb.equal(pav.get("dictionaryValue").get("id"), request.dictionaryValueId())));
                predicates.add(cb.exists(subquery));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };

        List<Long> ids = new ArrayList<>();
        int page = 0;
        while (true) {
            var result = products.findAll(specification, PageRequest.of(page, BATCH_SIZE, Sort.by("id").ascending()));
            result.getContent().forEach(product -> ids.add(product.getId()));
            if (!result.hasNext()) break;
            page++;
        }
        return ids;
    }

    private Set<Long> descendantCategoryIds(Long categoryId) {
        Set<Long> ids = new HashSet<>();
        List<Long> queue = new ArrayList<>();
        queue.add(categoryId);
        while (!queue.isEmpty()) {
            Long current = queue.remove(0);
            if (!ids.add(current)) continue;
            for (Category category : categories.findAll()) {
                if (category.getParent() != null && category.getParent().getId().equals(current)) {
                    queue.add(category.getId());
                }
            }
        }
        return ids;
    }
}
