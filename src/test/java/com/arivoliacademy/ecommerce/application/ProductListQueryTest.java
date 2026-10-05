package com.arivoliacademy.ecommerce.application;

import com.arivoliacademy.ecommerce.config.EcommercePermissions;
import com.arivoliacademy.ecommerce.domain.entity.ItemEntity;
import com.arivoliacademy.ecommerce.domain.entity.ProductEntity;
import com.arivoliacademy.ecommerce.domain.enums.ItemStatus;
import com.arivoliacademy.ecommerce.domain.enums.ProductStatus;
import com.arivoliacademy.ecommerce.domain.enums.UnitOfMeasure;
import com.arivoliacademy.ecommerce.domain.repository.CategoryRepository;
import com.arivoliacademy.ecommerce.domain.repository.ItemRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductImageRepository;
import com.arivoliacademy.ecommerce.domain.repository.ProductRepository;
import com.arivoliacademy.ecommerce.dto.response.ProductListItemResponse;
import com.arivoliacademy.maan.security.access.AccessGuard;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs the admin product list queries against the real Flyway schema (H2 in PostgreSQL mode). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:product_list_query;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
})
class ProductListQueryTest {

    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ProductImageRepository productImageRepository;
    @Autowired
    private ItemRepository itemRepository;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(
                productRepository, categoryRepository, productImageRepository, itemRepository,
                new AccessGuard(), new CatalogEditPolicy());

        ProductEntity basmati = product("t1", "India Gate Basmati");
        item(basmati, "IG-BAS-1KG", "8901234567890");
        item(basmati, "IG-BAS-5KG", null);
        product("t1", "Ponni Rice");
        item(product("t2", "Other Tenant Basmati"), "IG-BAS-OTHER", null);

        CurrentUserContext.set(new AuthenticatedUser(
                "u1", "admin", "a@x.com", "Admin",
                Set.of(PlatformRoles.TENANT_ADMIN),
                Set.of(EcommercePermissions.PRODUCT_ADMIN_VIEW),
                "t1", null, Set.of(), null, Set.of()));
    }

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    @Test
    void searchMatchesItemSkuOrBarcodeWithinTheTenant() {
        assertEquals(List.of("India Gate Basmati"), names(search("bas-5kg")));
        assertEquals(List.of("India Gate Basmati"), names(search("89012345")));
        assertEquals(List.of("India Gate Basmati"), names(search("IG-BAS")));
        assertEquals(List.of("Ponni Rice"), names(search("ponni")));
    }

    @Test
    void listReportsTheItemCountPerProduct() {
        List<ProductListItemResponse> products = search(null);

        assertEquals(2, products.size());
        assertEquals(2, countFor(products, "India Gate Basmati"));
        assertEquals(0, countFor(products, "Ponni Rice"));
    }

    private List<ProductListItemResponse> search(String text) {
        return productService.listAdminProducts(null, 0, 20, "name", "asc", text, null, null).items();
    }

    private static List<String> names(List<ProductListItemResponse> products) {
        return products.stream().map(ProductListItemResponse::name).toList();
    }

    private static long countFor(List<ProductListItemResponse> products, String name) {
        return products.stream().filter(product -> product.name().equals(name)).findFirst().orElseThrow().itemCount();
    }

    private ProductEntity product(String tenantId, String name) {
        return productRepository.saveAndFlush(ProductEntity.builder()
                .tenantId(tenantId)
                .name(name)
                .slug(name.toLowerCase().replace(' ', '-'))
                .status(ProductStatus.DRAFT)
                .createdBy("test")
                .createdDate(Instant.now())
                .build());
    }

    private void item(ProductEntity product, String sku, String barcode) {
        itemRepository.saveAndFlush(ItemEntity.builder()
                .tenantId(product.getTenantId())
                .productId(product.getId())
                .sku(sku)
                .barcode(barcode)
                .unitOfMeasure(UnitOfMeasure.KG)
                .netQuantity(BigDecimal.ONE)
                .status(ItemStatus.ACTIVE)
                .createdBy("test")
                .createdDate(Instant.now())
                .build());
    }
}
