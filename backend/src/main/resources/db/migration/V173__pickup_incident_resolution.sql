-- Talão de levantamento sem internet (docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md §3.4, LC2-08): o gestor resolve o
-- incidente "Para rever" (aceitar, cobrar a diferença ou anular) com nota; fica a decisão, quem, quando e os LV emitidos.
alter table pickup_contingency_incidents add column if not exists resolution varchar(30);
alter table pickup_contingency_incidents add column if not exists resolution_note varchar(500);
alter table pickup_contingency_incidents add column if not exists resolved_by varchar(100);
alter table pickup_contingency_incidents add column if not exists resolved_at timestamp;
alter table pickup_contingency_incidents add column if not exists resolution_slips varchar(200);

alter table pickup_contingency_incidents drop constraint if exists ck_pickup_incident_resolution;
alter table pickup_contingency_incidents add constraint ck_pickup_incident_resolution
    check (resolution is null or resolution in ('ACCEPTED', 'CHARGED_DIFFERENCE', 'VOIDED'));
