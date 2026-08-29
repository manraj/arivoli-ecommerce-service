package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<ProductEntity, String>, JpaSpecificationExecutor<ProductEntity> {

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, String id);

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, String id);

    Optional<ProductEntity> findByIdAndStatus(String id, ProductStatus status);
}
