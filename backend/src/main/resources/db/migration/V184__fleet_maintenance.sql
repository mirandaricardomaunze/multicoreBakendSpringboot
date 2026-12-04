-- Fleet maintenance (decision 2026-12-04): service plan per vehicle, the maintenance record, and the expense account
-- its cost is posted to (6222), added to companies that already have a chart of accounts.
ALTER TABLE fleet_vehicles ADD COLUMN IF NOT EXISTS service_interval_km integer;
ALTER TABLE fleet_vehicles ADD COLUMN IF NOT EXISTS service_interval_days integer;
ALTER TABLE fleet_vehicles ADD COLUMN IF NOT EXISTS last_service_date date;
ALTER TABLE fleet_vehicles ADD COLUMN IF NOT EXISTS last_service_odometer_km numeric(15, 2);

CREATE TABLE IF NOT EXISTS fleet_vehicle_maintenance (
    id               bigserial PRIMARY KEY,
    vehicle_id       bigint         NOT NULL REFERENCES fleet_vehicles (id),
    maintenance_type varchar(20)    NOT NULL,
    service_date     date           NOT NULL,
    odometer_km      numeric(15, 2) NOT NULL,
    workshop         varchar(150),
    description      varchar(300)   NOT NULL,
    cost             numeric(15, 2) NOT NULL,
    created_at       timestamp(6)   NOT NULL,
    updated_at       timestamp(6),
    created_by       varchar(255)
);
CREATE INDEX IF NOT EXISTS idx_fleet_maintenance_vehicle ON fleet_vehicle_maintenance (vehicle_id, service_date);

INSERT INTO accounts (code, name, company_id, account_class, nature, postable, active, parent_code,
                      created_at, created_by)
SELECT '6222', 'Conservação e reparação da frota', c.id, 'CUSTOS_E_PERDAS', 'DEVEDORA', TRUE, TRUE, '622',
       CURRENT_TIMESTAMP, 'flyway'
FROM companies c
WHERE EXISTS (SELECT 1 FROM accounts a WHERE a.company_id = c.id)
  AND NOT EXISTS (SELECT 1 FROM accounts a WHERE a.company_id = c.id AND a.code = '6222');
