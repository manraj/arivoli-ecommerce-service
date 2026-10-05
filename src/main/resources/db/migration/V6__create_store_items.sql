-- Store assortment and pricing (roadmap §4.5, D-7). Prices are tax-inclusive INR; a row may exist unpriced and
-- unlisted, but listing requires both prices.
CREATE TABLE store_items (
    id              VARCHAR(36)    NOT NULL PRIMARY KEY,
    tenant_id       VARCHAR(36)    NOT NULL,
    organization_id VARCHAR(36)    NOT NULL,
    store_id        VARCHAR(36)    NOT NULL,
    item_id         VARCHAR(36)    NOT NULL,
    listed          BOOLEAN        NOT NULL DEFAULT FALSE,
    mrp             DECIMAL(12, 2),
    selling_price   DECIMAL(12, 2),
    created_by      VARCHAR(100)   NOT NULL,
    created_date    TIMESTAMP      NOT NULL,
    updated_by      VARCHAR(100),
    updated_date    TIMESTAMP,
    version         BIGINT         NOT NULL DEFAULT 0,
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
