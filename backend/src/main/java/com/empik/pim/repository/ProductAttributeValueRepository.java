package com.empik.pim.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.empik.pim.domain.ProductAttributeValue;

public interface ProductAttributeValueRepository extends JpaRepository<ProductAttributeValue, Long> {
    List<ProductAttributeValue> findByProductId(Long productId);
    void deleteByProductId(Long productId);
}
