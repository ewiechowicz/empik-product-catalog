package com.empik.pim.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.empik.pim.api.BusinessException;
import com.empik.pim.api.Dtos.AttributeValueRequest;
import com.empik.pim.api.Dtos.CompletenessResponse;
import com.empik.pim.api.Dtos.PageResponse;
import com.empik.pim.api.Dtos.ProductRequest;
import com.empik.pim.api.Dtos.ProductResponse;
import com.empik.pim.api.Dtos.AttributeValueResponse;
import com.empik.pim.domain.AttributeDefinition;
import com.empik.pim.domain.Category;
import com.empik.pim.domain.DictionaryValue;
import com.empik.pim.domain.Product;
import com.empik.pim.domain.ProductAttributeValue;
import com.empik.pim.repository.AttributeDefinitionRepository;
import com.empik.pim.repository.CategoryRepository;
import com.empik.pim.repository.DictionaryValueRepository;
import com.empik.pim.repository.ProductAttributeValueRepository;
import com.empik.pim.repository.ProductRepository;

@Service
public class ProductService {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final AttributeDefinitionRepository attributes;
    private final DictionaryValueRepository dictionaryValues;
    private final ProductAttributeValueRepository attributeValues;
    private final JdbcTemplate jdbcTemplate;

    public ProductService(ProductRepository products, CategoryRepository categories,
                          AttributeDefinitionRepository attributes, DictionaryValueRepository dictionaryValues,
                          ProductAttributeValueRepository attributeValues, JdbcTemplate jdbcTemplate) {
        this.products=products; this.categories=categories; this.attributes=attributes;
        this.dictionaryValues=dictionaryValues; this.attributeValues=attributeValues;
        this.jdbcTemplate=jdbcTemplate;
    }

    public List<AttributeDefinition> effectiveAttributes(Category category) {
        Map<Long, AttributeDefinition> result=new LinkedHashMap<>();
        Category current=category;
        while (current != null) {
            List<AttributeDefinition> values=jdbcTemplate.query("""
                SELECT ad.id, ad.code, ad.name, ad.attribute_type, ad.required_flag, ad.multi_valued,
                       ad.dictionary_id
                FROM category_attributes ca JOIN attribute_definitions ad ON ad.id=ca.attribute_id
                WHERE ca.category_id=?
                """, (rs,rowNum) -> {
                    AttributeDefinition attribute=attributes.findById(rs.getLong("id")).orElseThrow();
                    return attribute;
                }, current.getId());
            for (AttributeDefinition attribute:values) result.putIfAbsent(attribute.getId(), attribute);
            current=current.getParent();
        }
        return new ArrayList<>(result.values());
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        if (request.ean()==null || request.ean().isBlank()) throw new BusinessException(HttpStatus.BAD_REQUEST,"EAN is required");
        if (products.existsByEan(request.ean())) throw new BusinessException(HttpStatus.CONFLICT,"EAN already exists");
        Category category=categories.findById(request.categoryId()).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,"Category not found"));
        Product product=new Product();
        product.setEan(request.ean().trim()); product.setName(request.name().trim()); product.setCategory(category);
        try { product.setStatus(Product.Status.valueOf(request.status())); } catch (Exception ex) { throw new BusinessException(HttpStatus.BAD_REQUEST,"Invalid product status"); }
        applyValues(product, request.attributeValues()==null ? List.of() : request.attributeValues());
        validateActiveInvariant(product);
        products.saveAndFlush(product);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product=products.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,"Product not found"));
        if (request.version()!=null && request.version()!=product.getVersion()) throw new BusinessException(HttpStatus.CONFLICT,"Product was modified by another request");
        if (!request.ean().equals(product.getEan()) && products.existsByEan(request.ean())) throw new BusinessException(HttpStatus.CONFLICT,"EAN already exists");
        Category category=categories.findById(request.categoryId()).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,"Category not found"));
        product.setEan(request.ean().trim()); product.setName(request.name().trim()); product.setCategory(category);
        try { product.setStatus(Product.Status.valueOf(request.status())); } catch (Exception ex) { throw new BusinessException(HttpStatus.BAD_REQUEST,"Invalid product status"); }
        // Updating the inverse attribute collection alone does not advance the product version.
        product.markUpdated();
        if (!product.getAttributeValues().isEmpty()) {
            product.getAttributeValues().clear();
            // Delete orphaned rows before inserting replacements that may reuse their unique keys.
            products.flush();
        }
        applyValues(product, request.attributeValues()==null ? List.of() : request.attributeValues());
        validateActiveInvariant(product);
        products.saveAndFlush(product);
        return toResponse(product);
    }

    @Transactional(readOnly=true)
    public ProductResponse get(Long id) {
        Product product=products.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,"Product not found"));
        return toResponse(product);
    }

    @Transactional(readOnly=true)
    public PageResponse<ProductResponse> list(String name, String ean, Long categoryId, String status,
                                               Long dictionaryValueId, int page, int size,
                                               String sort, String direction) {
        Sort sortSpec=Sort.by("desc".equalsIgnoreCase(direction)?Sort.Direction.DESC:Sort.Direction.ASC,
                "modified".equalsIgnoreCase(sort)?"updatedAt":"name");
        Pageable pageable=PageRequest.of(Math.max(page,0),Math.min(Math.max(size,1),100),sortSpec);
        jakarta.persistence.criteria.Predicate[] nothing=new jakarta.persistence.criteria.Predicate[0];
        org.springframework.data.jpa.domain.Specification<Product> specification=(root,query,cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates=new ArrayList<>();
            if (name!=null&&!name.isBlank()) predicates.add(cb.like(cb.lower(root.get("name")),"%"+name.toLowerCase()+"%"));
            if (ean!=null&&!ean.isBlank()) predicates.add(cb.like(cb.lower(root.get("ean")),"%"+ean.toLowerCase()+"%"));
            if (categoryId!=null) {
                predicates.add(root.get("category").get("id").in(descendantCategoryIds(categoryId)));
            }
            if (status!=null&&!status.isBlank()) predicates.add(cb.equal(root.get("status"),Product.Status.valueOf(status.toUpperCase())));
            if (dictionaryValueId!=null) {
                jakarta.persistence.criteria.Subquery<Long> valueSubquery=query.subquery(Long.class);
                jakarta.persistence.criteria.Root<com.empik.pim.domain.ProductAttributeValue> pav=valueSubquery.from(com.empik.pim.domain.ProductAttributeValue.class);
                valueSubquery.select(pav.get("id"));
                valueSubquery.where(cb.and(
                    cb.equal(pav.get("product").get("id"),root.get("id")),
                    cb.equal(pav.get("dictionaryValue").get("id"),dictionaryValueId)));
                predicates.add(cb.exists(valueSubquery));
            }
            return cb.and(predicates.toArray(nothing));
        };
        Page<Product> result=products.findAll(specification,pageable);
        return new PageResponse<>(result.getContent().stream().map(this::toResponse).toList(), result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    private void applyValues(Product product, List<AttributeValueRequest> requests) {
        Map<Long, AttributeDefinition> effective=effectiveAttributes(product.getCategory()).stream().collect(java.util.stream.Collectors.toMap(AttributeDefinition::getId,a->a,(a,b)->a,LinkedHashMap::new));
        Map<Long,Integer> counts=new LinkedHashMap<>();
        for (AttributeValueRequest request:requests) {
            AttributeDefinition attribute=attributes.findByCode(request.attributeCode()).orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST,"Unknown attribute: "+request.attributeCode()));
            if (!effective.containsKey(attribute.getId())) throw new BusinessException(HttpStatus.BAD_REQUEST,"Attribute not applicable: "+request.attributeCode());
            int count=counts.merge(attribute.getId(),1,Integer::sum);
            if (!attribute.isMultiValued() && count>1) throw new BusinessException(HttpStatus.BAD_REQUEST,"Attribute is single-valued: "+request.attributeCode());
            ProductAttributeValue value=new ProductAttributeValue(); value.setProduct(product); value.setAttribute(attribute);
            switch (attribute.getType()) {
                case TEXT -> { if(request.textValue()==null||request.textValue().isBlank()) throw new BusinessException(HttpStatus.BAD_REQUEST,"Text value required: "+request.attributeCode()); value.setTextValue(request.textValue().trim()); }
                case NUMBER -> { if(request.numberValue()==null) throw new BusinessException(HttpStatus.BAD_REQUEST,"Number value required: "+request.attributeCode()); value.setNumberValue(request.numberValue()); }
                case BOOLEAN -> { if(request.booleanValue()==null) throw new BusinessException(HttpStatus.BAD_REQUEST,"Boolean value required: "+request.attributeCode()); value.setBooleanValue(request.booleanValue()); }
                case DICTIONARY -> { if(request.dictionaryValueId()==null) throw new BusinessException(HttpStatus.BAD_REQUEST,"Dictionary value required: "+request.attributeCode()); DictionaryValue dv=dictionaryValues.findById(request.dictionaryValueId()).orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST,"Dictionary value not found")); if(!dv.getDictionary().getId().equals(attribute.getDictionary().getId())) throw new BusinessException(HttpStatus.BAD_REQUEST,"Dictionary value does not belong to attribute: "+request.attributeCode()); value.setDictionaryValue(dv); }
            }
            product.getAttributeValues().add(value);
        }
    }

    private void validateActiveInvariant(Product product) {
        if (product.getStatus()!=Product.Status.ACTIVE) return;
        Map<Long,AttributeDefinition> effective=effectiveAttributes(product.getCategory()).stream().collect(java.util.stream.Collectors.toMap(AttributeDefinition::getId,a->a,(a,b)->a,LinkedHashMap::new));
        for (AttributeDefinition attribute:effective.values()) {
            if (attribute.isRequired()) {
                boolean populated=product.getAttributeValues().stream().anyMatch(v -> v.getAttribute().getId().equals(attribute.getId()) && (v.getTextValue()!=null || v.getNumberValue()!=null || v.getBooleanValue()!=null || v.getDictionaryValue()!=null));
                if(!populated) throw new BusinessException(HttpStatus.BAD_REQUEST,"Missing required attribute: "+attribute.getCode());
            }
        }
    }

    private CompletenessResponse completeness(Product product) {
        Map<Long,AttributeDefinition> effective=effectiveAttributes(product.getCategory()).stream().collect(java.util.stream.Collectors.toMap(AttributeDefinition::getId,a->a,(a,b)->a,LinkedHashMap::new));
        int total= (int) effective.values().stream().filter(AttributeDefinition::isRequired).count();
        int populated=(int) effective.values().stream().filter(a->a.isRequired() && product.getAttributeValues().stream().anyMatch(v->v.getAttribute().getId().equals(a.getId()) && (v.getTextValue()!=null||v.getNumberValue()!=null||v.getBooleanValue()!=null||v.getDictionaryValue()!=null))).count();
        return new CompletenessResponse(populated,total);
    }

    private String categoryPath(Category category) {
        List<String> parts=new ArrayList<>(); Category current=category;
        while(current!=null){parts.add(0,current.getName());current=current.getParent();}
        return String.join(" > ",parts);
    }

    private ProductResponse toResponse(Product product) {
        List<AttributeValueResponse> values=product.getAttributeValues().stream().map(v->new AttributeValueResponse(v.getAttribute().getCode(),v.getTextValue(),v.getNumberValue(),v.getBooleanValue(),v.getDictionaryValue()==null?null:v.getDictionaryValue().getId(),v.getDictionaryValue()==null?null:v.getDictionaryValue().getValue())).toList();
        return new ProductResponse(product.getId(),product.getEan(),product.getName(),product.getCategory().getId(),categoryPath(product.getCategory()),product.getStatus().name(),product.getVersion(),product.getUpdatedAt(),completeness(product),values);
    }

    private List<Long> descendantCategoryIds(Long categoryId) {
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        queue.add(categoryId);
        while (!queue.isEmpty()) {
            Long current = queue.removeFirst();
            if (!ids.add(current)) continue;
            for (Category category : categories.findAll()) {
                if (category.getParent()!=null && category.getParent().getId().equals(current)) {
                    queue.add(category.getId());
                }
            }
        }
        return new ArrayList<>(ids);
    }
}
