package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<ProductEntity, String>, JpaSpecificationExecutor<ProductEntity> {

    /** Rows of {@code [categoryId, productCount]} counting products of any status. */
    @Query("select p.category.id, count(p) from ProductEntity p where p.category.id in :categoryIds group by p.category.id")
    List<Object[]> countByCategoryIds(@Param("categoryIds") Collection<String> categoryIds);

    boolean existsByCategory_Id(String categoryId);

    boolean existsByTenantIdAndSlug(String tenantId, String slug);

    boolean existsByTenantIdAndSlugAndIdNot(String tenantId, String slug, String id);

    Optional<ProductEntity> findByIdAndTenantId(String id, String tenantId);

    Optional<ProductEntity> findByIdAndStatus(String id, ProductStatus status);

    Optional<ProductEntity> findByIdAndTenantIdAndStatus(String id, String tenantId, ProductStatus status);
}
