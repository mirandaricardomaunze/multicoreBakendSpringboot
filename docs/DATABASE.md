# Base de Dados - Multicore ERP

Este documento define regras de persistencia, migrations e integridade. Complementa `src/main/resources/db/migration/README.md`.

## Stack

- Dev local: H2.
- Producao alvo: PostgreSQL.
- ORM: JPA/Hibernate.
- Migrations: SQL versionado em `src/main/resources/db/migration`.

## Regras de entidade

- Entidades vivem em `modules/<dominio>/model`.
- Entidades de negocio devem herdar `BaseEntity` quando fizer sentido.
- Tabelas e colunas em ingles, `snake_case`.
- Tabelas no plural: `products`, `stock_movements`, `payroll_tax_configs`.
- IDs tecnicos usam `Long`.
- Dinheiro e quantidades usam `BigDecimal` com `precision` e `scale`.
- Datas sem hora usam `LocalDate`; timestamps usam `LocalDateTime` ou `Instant` conforme padrao existente.

## Relacionamentos JPA

- `@ManyToOne` e `@OneToOne` devem usar `fetch = FetchType.LAZY`.
- `@OneToMany` deve ser LAZY por defeito.
- Usar `JOIN FETCH` em Repository quando a leitura precisa percorrer relacoes.
- Evitar cascades amplos em agregados grandes.
- Nao serializar Entity directamente em Controller.

## Tenant e empresa

- Dados operacionais devem ser filtrados pela empresa actual quando aplicavel.
- Usar `CurrentUserContext` e Services de seguranca existentes.
- Nunca confiar num `companyId` vindo do cliente sem validar acesso.
- Queries agregadas devem respeitar escopo de tenant.

## Migrations

Formato:

```text
V<numero>__descricao_curta_em_ingles.sql
```

Regras:

- Nunca editar migration ja aplicada em ambiente partilhado.
- Criar nova migration para alteracoes de schema.
- Migrations destrutivas exigem decisao explicita do utilizador.
- Seeds fiscais ou legais devem ser idempotentes quando possivel.
- Indices devem acompanhar finders frequentes e chaves de busca.

## Integridade

Usar constraints na BD para proteger invariantes estruturais:

- `not null` para campos obrigatorios.
- `unique` para codigos, series e numeros quando aplicavel.
- FK para relacoes obrigatorias.
- Indices para tenant, data, status, numero e referencias de documento.

Mas erros de utilizador devem ser tratados antes no Service com `BusinessRuleException`, para mensagem clara.

## Checklist para nova tabela

- [ ] Nome da tabela esta em ingles e plural.
- [ ] Ha entidade no modulo dono.
- [ ] Campos monetarios usam `BigDecimal`.
- [ ] Campos obrigatorios tem validacao no DTO e constraint na BD.
- [ ] Relacoes usam LAZY.
- [ ] Tenant/empresa foi considerado.
- [ ] Indices foram adicionados para consultas importantes.
- [ ] Migration nova foi criada.
- [ ] Service cobre regras antes de persistir.
## Exemplo de persistência: saúde ocupacional

- `occupational_health_exams` guarda o histórico por `company_id` e `employee_id`.
- `fitness_result` aceita `FIT`, `FIT_WITH_RESTRICTIONS` ou `UNFIT`; o estado de validade é
  derivado de `expiry_date`, nunca persistido.
- A migration `V58__occupational_health_exams.sql` cria índices por trabalhador/data e validade.
- A migration `V59__occupational_health_provider_cost.sql` acrescenta `provider_id` (FK para
  `suppliers`), `cost`, `invoice_number` e `paid_at`. O prestador é o cadastro de fornecedores, não
  um cadastro próprio do RH; `clinic` em texto livre fica para clínicas não cadastradas e para os
  registos anteriores à V59.

## Guias de remessa avulsas

- A migration `V87__standalone_delivery_guides.sql` torna `delivery_guides.order_id` anulável.
- `order_id` nulo identifica uma guia avulsa; as linhas continuam obrigatórias em
  `delivery_guide_lines` e mantêm FK para produto.
- A migration é aditiva e não transforma nem elimina guias existentes.

## Stock em trânsito (transferência em 2 passos)

- A migration `V92__stock_transfer_in_transit.sql` adiciona `requires_receipt`, `dispatched_at`, `dispatched_by`, `received_at`, `received_by` e `receipt_notes` a `stock_transfers`.
- Cria a tabela `stock_transfer_line_batches` (com FK para `stock_transfer_lines`), registando os lotes e validades exactos que saíram da origem e estão a viajar, permitindo creditar com precisão o armazém de destino na confirmação de recepção.

## Sessões de inventário físico por armazém

- `V137__physical_inventory_warehouse_scope.sql` adiciona `warehouse_id` anulável às sessões
  existentes, com FK para `warehouses`, e o marcador `counted` às linhas.
- Sessões antigas sem armazém permanecem legíveis, mas não podem ser fechadas com ajuste de stock;
  é necessário abrir uma nova sessão num armazém explícito.
- O índice `(company_id, warehouse_id, status)` apoia as consultas; um índice único parcial
  impede duas sessões `IN_PROGRESS` no mesmo armazém da mesma empresa.

