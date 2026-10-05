package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.CategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;

public interface CategoryRepository extends JpaRepository<CategoryEntity, String>, JpaSpecificationExecutor<CategoryEntity> {

    List<CategoryEntity> findByTenantIdIn(Collection<String> tenantIds);

    boolean existsByTenantIdAndSlug(String tenantId, String slug);

    boolean existsByTenantIdAndSlugAndIdNot(String tenantId, String slug, String id);
}
