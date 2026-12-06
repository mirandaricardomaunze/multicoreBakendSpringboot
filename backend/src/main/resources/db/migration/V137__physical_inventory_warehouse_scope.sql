ALTER TABLE inventory_physical_sessions ADD COLUMN warehouse_id BIGINT;
ALTER TABLE inventory_physical_sessions
    ADD CONSTRAINT fk_inventory_physical_session_warehouse
    FOREIGN KEY (warehouse_id) REFERENCES warehouses(id);

ALTER TABLE inventory_physical_items ADD COLUMN counted BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE inventory_physical_items
SET counted = TRUE
WHERE counted_quantity <> 0 OR notes IS NOT NULL;

CREATE INDEX idx_inventory_physical_session_warehouse
    ON inventory_physical_sessions(company_id, warehouse_id, status);

CREATE UNIQUE INDEX uq_inventory_physical_active_warehouse
    ON inventory_physical_sessions(company_id, warehouse_id)
    WHERE status = 'IN_PROGRESS' AND warehouse_id IS NOT NULL;
