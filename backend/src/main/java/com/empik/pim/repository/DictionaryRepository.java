package com.empik.pim.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.empik.pim.domain.Dictionary;

public interface DictionaryRepository extends JpaRepository<Dictionary, Long> {
    Optional<Dictionary> findByCode(String code);
}
