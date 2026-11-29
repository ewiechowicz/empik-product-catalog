package com.empik.pim.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.empik.pim.domain.AttributeDefinition;

public interface AttributeDefinitionRepository extends JpaRepository<AttributeDefinition, Long> {
    @EntityGraph(attributePaths = "dictionary")
    List<AttributeDefinition> findByTypeOrderByNameAscIdAsc(AttributeDefinition.Type type);

    Optional<AttributeDefinition> findByCode(String code);
}
