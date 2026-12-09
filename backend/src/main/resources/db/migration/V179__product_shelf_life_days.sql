-- Prazo de validade em dias por artigo (decisão do responsável de 2026-12-03): os cortes de uma desmancha entram
-- com validade = data da desmancha + este prazo. Artigo sem prazo continua sem validade.
alter table products add column if not exists shelf_life_days integer;
