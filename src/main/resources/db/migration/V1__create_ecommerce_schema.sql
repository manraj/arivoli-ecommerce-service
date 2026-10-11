-- Portable DDL for H2 (MODE=PostgreSQL) and PostgreSQL.
-- Catalog (categories, products, items) is owned by the tenant; origin_organization_id records the creating store for
-- edit governance (D-4). A store is an organization (D-10), so store_id is the organization id.

CREATE TABLE categories (
    id                     VARCHAR(36)  NOT NULL PRIMARY KEY,
    tenant_id              VARCHAR(36)  NOT NULL,
    name                   VARCHAR(120) NOT NULL,
    slug                   VARCHAR(120) NOT NULL,
    parent_id              VARCHAR(36),
    description            VARCHAR(500),
    image_url              VARCHAR(500),
    sort_order             INTEGER      NOT NULL DEFAULT 0,
    status                 VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    origin_organization_id VARCHAR(36),
    created_by             VARCHAR(100) NOT NULL,
    created_date           TIMESTAMP    NOT NULL,
    updated_by             VARCHAR(100),
    updated_date           TIMESTAMP,
    version                BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_categories_tenant_slug UNIQUE (tenant_id, slug),
    CONSTRAINT fk_categories_parent FOREIGN KEY (parent_id) REFERENCES categories (id)
);

CREATE INDEX idx_categories_parent_id ON categories (parent_id);
CREATE INDEX idx_categories_tenant_id ON categories (tenant_id);
CREATE INDEX idx_categories_tenant_status ON categories (tenant_id, status);
CREATE INDEX idx_categories_tenant_parent ON categories (tenant_id, parent_id);

CREATE TABLE products (
    id                     VARCHAR(36)  NOT NULL PRIMARY KEY,
    tenant_id              VARCHAR(36)  NOT NULL,
    name                   VARCHAR(200) NOT NULL,
    slug                   VARCHAR(200),
    short_description      VARCHAR(500),
    description            TEXT,
    category_id            VARCHAR(36),
    status                 VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    primary_image_url      VARCHAR(500),
    brand                  VARCHAR(120),
    origin_organization_id VARCHAR(36),
    created_by             VARCHAR(100) NOT NULL,
    created_date           TIMESTAMP    NOT NULL,
    updated_by             VARCHAR(100),
    updated_date           TIMESTAMP,
    version                BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_products_tenant_slug UNIQUE (tenant_id, slug),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id)
);

CREATE INDEX idx_products_status ON products (status);
CREATE INDEX idx_products_category_id ON products (category_id);
CREATE INDEX idx_products_updated_date ON products (updated_date);
CREATE INDEX idx_products_name ON products (name);
CREATE INDEX idx_products_tenant_id ON products (tenant_id);
CREATE INDEX idx_products_tenant_status ON products (tenant_id, status);

CREATE TABLE product_images (
    id           VARCHAR(36)  NOT NULL PRIMARY KEY,
    product_id   VARCHAR(36)  NOT NULL,
    url          VARCHAR(500) NOT NULL,
    sort_order   INTEGER      NOT NULL DEFAULT 0,
    is_primary   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_by   VARCHAR(100) NOT NULL,
    created_date TIMESTAMP    NOT NULL,
    updated_by   VARCHAR(100),
    updated_date TIMESTAMP,
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT fk_product_images_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
);

CREATE INDEX idx_product_images_product_id ON product_images (product_id);

CREATE TABLE items (
    id                     VARCHAR(36)    NOT NULL PRIMARY KEY,
    tenant_id              VARCHAR(36)    NOT NULL,
    product_id             VARCHAR(36)    NOT NULL,
    sku                    VARCHAR(80)    NOT NULL,
    barcode                VARCHAR(64),
    variant_label          VARCHAR(80),
    unit_of_measure        VARCHAR(20)    NOT NULL,
    net_quantity           DECIMAL(12, 3) NOT NULL,
    image_url              VARCHAR(500),
    hsn_code               VARCHAR(16),
    status                 VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    origin_organization_id VARCHAR(36),
    created_by             VARCHAR(100)   NOT NULL,
    created_date           TIMESTAMP      NOT NULL,
    updated_by             VARCHAR(100),
    updated_date           TIMESTAMP,
    version                BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_items_tenant_sku UNIQUE (tenant_id, sku),
    CONSTRAINT uq_items_tenant_barcode UNIQUE (tenant_id, barcode),
    CONSTRAINT ck_items_net_quantity CHECK (net_quantity > 0),
    CONSTRAINT fk_items_product FOREIGN KEY (product_id) REFERENCES products (id)
);

CREATE INDEX idx_items_product_id ON items (product_id);
CREATE INDEX idx_items_tenant_status ON items (tenant_id, status);

CREATE TABLE ecommerce_stores (
    store_id         VARCHAR(36)    NOT NULL PRIMARY KEY,
    tenant_id        VARCHAR(36)    NOT NULL,
    slug             VARCHAR(80)    NOT NULL,
    display_name     VARCHAR(150)   NOT NULL,
    phone            VARCHAR(20),
    email            VARCHAR(150),
    status           VARCHAR(20)    NOT NULL DEFAULT 'CLOSED',
    min_order_amount DECIMAL(12, 2) NOT NULL DEFAULT 0,
    delivery_fee     DECIMAL(12, 2) NOT NULL DEFAULT 0,
    cod_enabled      BOOLEAN        NOT NULL DEFAULT TRUE,
    created_by       VARCHAR(100)   NOT NULL,
    created_date     TIMESTAMP      NOT NULL,
    updated_by       VARCHAR(100),
    updated_date     TIMESTAMP,
    version          BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_ecommerce_stores_slug UNIQUE (slug)
);

CREATE INDEX idx_ecommerce_stores_tenant_id ON ecommerce_stores (tenant_id);
CREATE INDEX idx_ecommerce_stores_status ON ecommerce_stores (status);

-- Store assortment and pricing (D-7). Prices are tax-inclusive INR; a row may exist unpriced and unlisted, but
-- listing requires both prices.
CREATE TABLE store_items (
    id            VARCHAR(36)    NOT NULL PRIMARY KEY,
    tenant_id     VARCHAR(36)    NOT NULL,
    store_id      VARCHAR(36)    NOT NULL,
    item_id       VARCHAR(36)    NOT NULL,
    listed        BOOLEAN        NOT NULL DEFAULT FALSE,
    mrp           DECIMAL(12, 2),
    selling_price DECIMAL(12, 2),
    created_by    VARCHAR(100)   NOT NULL,
    created_date  TIMESTAMP      NOT NULL,
    updated_by    VARCHAR(100),
    updated_date  TIMESTAMP,
    version       BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_store_items_store_item UNIQUE (store_id, item_id),
    CONSTRAINT ck_store_items_mrp CHECK (mrp IS NULL OR mrp > 0),
    CONSTRAINT ck_store_items_selling_price CHECK (selling_price IS NULL OR selling_price > 0),
    CONSTRAINT ck_store_items_price_order CHECK (mrp IS NULL OR selling_price IS NULL OR selling_price <= mrp),
    CONSTRAINT ck_store_items_listed_priced CHECK (listed = FALSE OR (mrp IS NOT NULL AND selling_price IS NOT NULL)),
    CONSTRAINT fk_store_items_store FOREIGN KEY (store_id) REFERENCES ecommerce_stores (store_id),
    CONSTRAINT fk_store_items_item FOREIGN KEY (item_id) REFERENCES items (id)
);

CREATE INDEX idx_store_items_store_listed ON store_items (store_id, listed);
CREATE INDEX idx_store_items_item_id ON store_items (item_id);
