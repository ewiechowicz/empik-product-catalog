package com.empik.pim.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.empik.pim.domain.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByParentIsNull();

    @Query("select c from Category c left join fetch c.children order by c.id")
    List<Category> findAllWithChildren();
}
