package com.empik.pim.api;

import java.util.ArrayList;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.empik.pim.api.Dtos.AttributeResponse;
import com.empik.pim.api.Dtos.CategoryResponse;
import com.empik.pim.domain.AttributeDefinition;
import com.empik.pim.domain.Category;
import com.empik.pim.repository.CategoryRepository;
import com.empik.pim.service.ProductService;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryRepository categories;
    private final ProductService productService;

    public CategoryController(CategoryRepository categories, ProductService productService) {
        this.categories=categories; this.productService=productService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<CategoryResponse> tree() {
        java.util.Map<Long, java.util.List<Category>> children = new java.util.LinkedHashMap<>();
        for (Category category : categories.findAll()) {
            if (category.getParent() != null) {
                children.computeIfAbsent(category.getParent().getId(), ignored -> new java.util.ArrayList<>()).add(category);
            }
        }
        return categories.findByParentIsNull().stream()
                .map(category -> toResponse(category, children)).toList();
    }

    @GetMapping("/{id}/attributes")
    @Transactional(readOnly = true)
    public List<AttributeResponse> effectiveAttributes(@PathVariable Long id) {
        Category category=categories.findById(id).orElseThrow(() -> new BusinessException(org.springframework.http.HttpStatus.NOT_FOUND,"Category not found"));
        return productService.effectiveAttributes(category).stream().map(this::attribute).toList();
    }

    private CategoryResponse toResponse(Category category, java.util.Map<Long, java.util.List<Category>> children) {
        List<CategoryResponse> childResponses = children.getOrDefault(category.getId(), new ArrayList<>()).stream()
                .map(childCategory -> toResponse(childCategory, children))
                .toList();
        return new CategoryResponse(category.getId(),category.getParent()==null?null:category.getParent().getId(),category.getName(),childResponses,new ArrayList<>());
    }

    private AttributeResponse attribute(AttributeDefinition a) {
        return new AttributeResponse(a.getId(),a.getCode(),a.getName(),a.getType().name(),a.isRequired(),a.isMultiValued(),a.getDictionary()==null?null:a.getDictionary().getId(),a.getDictionary()==null?null:a.getDictionary().getCode());
    }
}
