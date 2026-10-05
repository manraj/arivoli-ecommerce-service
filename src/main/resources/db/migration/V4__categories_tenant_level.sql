-- v2 catalog: categories are owned by the tenant; the creating organization/store is kept for edit governance.
ALTER TABLE categories ADD COLUMN origin_organization_id VARCHAR(36);
ALTER TABLE categories ADD COLUMN origin_store_id VARCHAR(36);
ALTER TABLE categories ADD COLUMN description VARCHAR(500);
ALTER TABLE categories ADD COLUMN image_url VARCHAR(500);
ALTER TABLE categories ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0;
ALTER TABLE categories ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';

UPDATE categories SET origin_organization_id = organization_id;

DROP INDEX IF EXISTS idx_categories_tenant_org;
DROP INDEX IF EXISTS idx_categories_organization_id;
ALTER TABLE categories DROP COLUMN organization_id;

ALTER TABLE categories
    ADD CONSTRAINT fk_categories_parent FOREIGN KEY (parent_id) REFERENCES categories (id);

CREATE INDEX idx_categories_tenant_status ON categories (tenant_id, status);
CREATE INDEX idx_categories_tenant_parent ON categories (tenant_id, parent_id);
