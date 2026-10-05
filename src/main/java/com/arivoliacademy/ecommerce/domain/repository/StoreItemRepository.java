package com.arivoliacademy.ecommerce.domain.repository;

import com.arivoliacademy.ecommerce.domain.entity.StoreItemEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StoreItemRepository extends JpaRepository<StoreItemEntity, String> {

    String ROW_SELECT = "select new com.arivoliacademy.ecommerce.domain.repository.StoreItemRow(i, p, c, si) ";

    String ROW_FROM = """
            from ItemEntity i
            join ProductEntity p on p.id = i.productId
            left join p.category c
            left join StoreItemEntity si on si.itemId = i.id and si.storeId = :storeId
            """;

    /**
     * Empty-string / 'ALL' sentinels instead of null parameters keep the query portable to PostgreSQL, which cannot
     * infer the type of a null bind parameter in {@code :param is null}.
     */
    String ROW_FILTER = """
            where i.tenantId = :tenantId
              and (:categoryId = '' or c.id = :categoryId)
              and (:search = ''
                   or lower(p.name) like :search
                   or lower(coalesce(p.brand, '')) like :search
                   or lower(i.sku) like :search
                   or coalesce(i.barcode, '') like :search
                   or lower(coalesce(i.variantLabel, '')) like :search)
              and (:listed = 'ALL'
                   or (:listed = 'LISTED' and si.listed = true)
                   or (:listed = 'UNLISTED' and (si.id is null or si.listed = false)))
            """;

    String ROW_ORDER = " order by lower(p.name), i.createdDate";

    Optional<StoreItemEntity> findByStoreIdAndItemId(String storeId, String itemId);

    @Query(value = ROW_SELECT + ROW_FROM + ROW_FILTER + ROW_ORDER,
            countQuery = "select count(i) " + ROW_FROM + ROW_FILTER)
    Page<StoreItemRow> findStoreItemRows(
            @Param("storeId") String storeId,
            @Param("tenantId") String tenantId,
            @Param("categoryId") String categoryId,
            @Param("search") String search,
            @Param("listed") String listed,
            Pageable pageable
    );

    @Query(ROW_SELECT + ROW_FROM + "where i.tenantId = :tenantId and i.id in :itemIds" + ROW_ORDER)
    List<StoreItemRow> findStoreItemRowsByItemIds(
            @Param("storeId") String storeId,
            @Param("tenantId") String tenantId,
            @Param("itemIds") Collection<String> itemIds
    );
}
