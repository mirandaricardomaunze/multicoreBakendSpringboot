-- Inventário físico, fecho seguro (docs/INVENTARIO_CONTAGEM_FISICA_SPEC.md §5.2, ICF-14): cada sessão é de um
-- armazém. O esperado é o stock desse armazém e os acertos vão só para ele. Sessões antigas ficam sem armazém
-- (não fecham com acerto: o gestor cancela-as e abre outra escolhendo o armazém).
alter table inventory_physical_sessions add column if not exists warehouse_id bigint references warehouses (id);
create index if not exists idx_inventory_physical_sessions_warehouse on inventory_physical_sessions (warehouse_id, status);
