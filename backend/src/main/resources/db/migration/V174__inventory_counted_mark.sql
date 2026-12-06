-- Inventário físico, fecho seguro (docs/INVENTARIO_CONTAGEM_FISICA_SPEC.md §5.1, ICF-13): cada linha tem a marca
-- "contado" com quem e quando. Só as linhas contadas geram acerto no fecho; 0 é uma contagem válida.
alter table inventory_physical_items add column if not exists counted boolean not null default false;
alter table inventory_physical_items add column if not exists counted_at timestamp(6);
alter table inventory_physical_items add column if not exists counted_by varchar(100);

-- Sessões existentes: linhas com contado > 0 ou com notas ficam marcadas; as restantes ficam por contar.
update inventory_physical_items
   set counted = true
 where counted = false
   and (counted_quantity > 0 or notes is not null);
