package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ItemRepository extends JpaRepository<ItemEntity, String> {

    /** Rows of {@code [productId, itemCount]} counting items of any status. */
    @Query("select i.productId, count(i) from ItemEntity i where i.productId in :productIds group by i.productId")
    List<Object[]> countByProductIds(@Param("productIds") Collection<String> productIds);

    List<ItemEntity> findByProductIdOrderByCreatedDateAsc(String productId);

    long countByProductId(String productId);

    long countByProductIdAndStatus(String productId, ItemStatus status);

    boolean existsByProductIdAndVariantLabelIsNull(String productId);

    boolean existsByTenantIdAndSkuIgnoreCase(String tenantId, String sku);

    boolean existsByTenantIdAndSkuIgnoreCaseAndIdNot(String tenantId, String sku, String id);

    boolean existsByTenantIdAndBarcode(String tenantId, String barcode);

    boolean existsByTenantIdAndBarcodeAndIdNot(String tenantId, String barcode, String id);
}
