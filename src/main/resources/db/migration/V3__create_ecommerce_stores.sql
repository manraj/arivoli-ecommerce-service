CREATE TABLE ecommerce_stores (
    store_id         VARCHAR(36)    NOT NULL PRIMARY KEY,
    tenant_id        VARCHAR(36)    NOT NULL,
    organization_id  VARCHAR(36)    NOT NULL,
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
CREATE INDEX idx_ecommerce_stores_organization_id ON ecommerce_stores (organization_id);
CREATE INDEX idx_ecommerce_stores_status ON ecommerce_stores (status);
