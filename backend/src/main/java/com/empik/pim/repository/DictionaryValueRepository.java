package com.empik.pim.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.empik.pim.domain.DictionaryValue;

public interface DictionaryValueRepository extends JpaRepository<DictionaryValue, Long> {
    Page<DictionaryValue> findByDictionaryIdAndValueContainingIgnoreCase(
            Long dictionaryId, String value, Pageable pageable);

    boolean existsByDictionaryIdAndValueIgnoreCase(Long dictionaryId, String value);
}
