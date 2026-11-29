package com.empik.pim.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.empik.pim.domain.AttributeDefinition;

public interface AttributeDefinitionRepository extends JpaRepository<AttributeDefinition, Long> {
    Optional<AttributeDefinition> findByCode(String code);
}
