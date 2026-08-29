package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<CategoryEntity, String> {
}
