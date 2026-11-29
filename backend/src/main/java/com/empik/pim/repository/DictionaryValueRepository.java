package com.empik.pim.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.empik.pim.domain.DictionaryValue;

public interface DictionaryValueRepository extends JpaRepository<DictionaryValue, Long> {
    @Query("select dv from DictionaryValue dv where dv.dictionary.id = :dictionaryId and (:search is null or lower(dv.value) like lower(concat('%', cast(:search as string), '%')))")
    Page<DictionaryValue> search(@Param("dictionaryId") Long dictionaryId, @Param("search") String search, Pageable pageable);

    boolean existsByDictionaryIdAndValueIgnoreCase(Long dictionaryId, String value);
}
