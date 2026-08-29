CREATE TABLE categories (
    id          VARCHAR(36)  NOT NULL PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    slug        VARCHAR(120) NOT NULL,
    parent_id   VARCHAR(36),
    created_by  VARCHAR(100) NOT NULL,
    created_date TIMESTAMP   NOT NULL,
    updated_by  VARCHAR(100),
    updated_date TIMESTAMP,
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_categories_slug UNIQUE (slug)
);

CREATE INDEX idx_categories_parent_id ON categories (parent_id);

CREATE TABLE products (
    id                VARCHAR(36)    NOT NULL PRIMARY KEY,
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
    CONSTRAINT uq_products_slug UNIQUE (slug),
    CONSTRAINT uq_products_sku UNIQUE (sku),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id)
);

CREATE INDEX idx_products_status ON products (status);
CREATE INDEX idx_products_category_id ON products (category_id);
CREATE INDEX idx_products_updated_date ON products (updated_date);
CREATE INDEX idx_products_name ON products (name);
CREATE INDEX idx_products_sku ON products (sku);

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

INSERT INTO categories (id, name, slug, parent_id, created_by, created_date, version)
VALUES
    ('cat-vegetables', 'Vegetables', 'vegetables', NULL, 'system', CURRENT_TIMESTAMP, 0),
    ('cat-fruits', 'Fruits', 'fruits', NULL, 'system', CURRENT_TIMESTAMP, 0),
    ('cat-grocery', 'Grocery', 'grocery', NULL, 'system', CURRENT_TIMESTAMP, 0),
    ('cat-snacks', 'Snacks', 'snacks', NULL, 'system', CURRENT_TIMESTAMP, 0),
    ('cat-dairy', 'Dairy', 'dairy', NULL, 'system', CURRENT_TIMESTAMP, 0);
