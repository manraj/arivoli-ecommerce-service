package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.EcommerceStoreEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EcommerceStoreRepository
        extends JpaRepository<EcommerceStoreEntity, String>, JpaSpecificationExecutor<EcommerceStoreEntity> {

    boolean existsBySlug(String slug);

    boolean existsBySlugAndStoreIdNot(String slug, String storeId);
}
