-- v2 catalog (roadmap §4.3-4.4): products are owned by the tenant; price and stock move to store level (Phase 4-5)
-- and the sellable unit becomes an item (SKU).
ALTER TABLE products ADD COLUMN brand VARCHAR(120);
ALTER TABLE products ADD COLUMN origin_organization_id VARCHAR(36);
ALTER TABLE products ADD COLUMN origin_store_id VARCHAR(36);

UPDATE products SET origin_organization_id = organization_id;

DROP INDEX IF EXISTS idx_products_tenant_org;
DROP INDEX IF EXISTS idx_products_organization_id;
DROP INDEX IF EXISTS idx_products_sku;
ALTER TABLE products DROP CONSTRAINT uq_products_tenant_sku;

ALTER TABLE products DROP COLUMN organization_id;
ALTER TABLE products DROP COLUMN sku;
ALTER TABLE products DROP COLUMN regular_price;
ALTER TABLE products DROP COLUMN sale_price;
ALTER TABLE products DROP COLUMN track_inventory;
ALTER TABLE products DROP COLUMN stock_quantity;
ALTER TABLE products DROP COLUMN stock_status;

CREATE INDEX idx_products_tenant_status ON products (tenant_id, status);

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
    origin_store_id        VARCHAR(36),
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
