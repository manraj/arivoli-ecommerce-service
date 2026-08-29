package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.ProductImageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductImageRepository extends JpaRepository<ProductImageEntity, String> {

    List<ProductImageEntity> findByProductIdOrderBySortOrderAsc(String productId);

    void deleteByProductId(String productId);
}
