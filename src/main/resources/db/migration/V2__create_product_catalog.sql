CREATE TABLE categories (
    id          VARCHAR(36)  NOT NULL PRIMARY KEY,
    tenant_id   VARCHAR(36)  NOT NULL,
    organization_id VARCHAR(36) NOT NULL,
    name        VARCHAR(120) NOT NULL,
    slug        VARCHAR(120) NOT NULL,
    parent_id   VARCHAR(36),
    created_by  VARCHAR(100) NOT NULL,
    created_date TIMESTAMP   NOT NULL,
    updated_by  VARCHAR(100),
    updated_date TIMESTAMP,
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_categories_tenant_slug UNIQUE (tenant_id, slug)
);

CREATE INDEX idx_categories_parent_id ON categories (parent_id);
CREATE INDEX idx_categories_tenant_id ON categories (tenant_id);
CREATE INDEX idx_categories_organization_id ON categories (organization_id);
CREATE INDEX idx_categories_tenant_org ON categories (tenant_id, organization_id);

CREATE TABLE products (
    id                VARCHAR(36)    NOT NULL PRIMARY KEY,
    tenant_id         VARCHAR(36)    NOT NULL,
    organization_id   VARCHAR(36)    NOT NULL,
    name              VARCHAR(200)   NOT NULL,
    slug              VARCHAR(200),
    sku               VARCHAR(80),
    short_description VARCHAR(500),
    description       TEXT,
    category_id       VARCHAR(36),
    regular_price     DECIMAL(12, 2),
    sale_price        DECIMAL(12, 2),
    status            VARCHAR(20)    NOT NULL DEFAULT 'DRAFT',
    track_inventory   BOOLEAN        NOT NULL DEFAULT FALSE,
    stock_quantity    INTEGER        NOT NULL DEFAULT 0,
    stock_status      VARCHAR(20)    NOT NULL DEFAULT 'IN_STOCK',
    primary_image_url VARCHAR(500),
    created_by        VARCHAR(100)   NOT NULL,
    created_date      TIMESTAMP      NOT NULL,
    updated_by        VARCHAR(100),
    updated_date      TIMESTAMP,
    version           BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_products_tenant_slug UNIQUE (tenant_id, slug),
    CONSTRAINT uq_products_tenant_sku UNIQUE (tenant_id, sku),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id)
);

CREATE INDEX idx_products_status ON products (status);
CREATE INDEX idx_products_category_id ON products (category_id);
CREATE INDEX idx_products_updated_date ON products (updated_date);
CREATE INDEX idx_products_name ON products (name);
CREATE INDEX idx_products_sku ON products (sku);
CREATE INDEX idx_products_tenant_id ON products (tenant_id);
CREATE INDEX idx_products_organization_id ON products (organization_id);
CREATE INDEX idx_products_tenant_org ON products (tenant_id, organization_id);

CREATE TABLE product_images (
    id          VARCHAR(36)  NOT NULL PRIMARY KEY,
    product_id  VARCHAR(36)  NOT NULL,
    url         VARCHAR(500) NOT NULL,
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    is_primary  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_by  VARCHAR(100) NOT NULL,
    created_date TIMESTAMP   NOT NULL,
    updated_by  VARCHAR(100),
    updated_date TIMESTAMP,
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT fk_product_images_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
);

CREATE INDEX idx_product_images_product_id ON product_images (product_id);
