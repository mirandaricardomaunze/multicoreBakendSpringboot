# HARNESS-PP-001: Permissões profissionais

> Cenários que provam [PERMISSOES_PROFISSIONAIS_SPEC.md](PERMISSOES_PROFISSIONAIS_SPEC.md). Um ID por regra
> verificável; o teste é escrito antes da implementação e tem de falhar no código anterior.

## Regras de engenharia (todos os goals)

| ID | Garantia | Teste |
|---|---|---|
| PP-ENG-01 | Perfil de qualidade do projecto verde (camadas, SRP, desacoplamento, diff-guard) | `CleanArchitectureHarnessTest`, `ModuleDecouplingHarnessTest`, `MultiModuleArchitectureHarnessTest` |
| PP-ENG-02 | Classes novas de autorização: ≤ 150 linhas, nomes em inglês, regra pura sem Spring/HTTP/JPA | `PermissionEngineeringHarnessTest` |
| PP-ENG-03 | Efeitos secundários da autorização só por eventos ou portas; nenhum módulo chama o Service interno de outro para isso. Quem aplica a separação de funções só conhece a porta `AuditTrail` e regista cada aprovação com `recordApproval` | `PermissionEngineeringHarnessTest` |
| PP-ENG-04 | Comentários de código em inglês: nenhum em português no Java (servidor, contratos, desktop); na web os 348 antigos estão congelados e o total só pode diminuir | `CodeCommentLanguageHarnessTest` (CCL-01, CCL-02) |
| PP-ENG-05 | Web: tipos verificados e harness da web verde | `web/scripts/harness/rules.mjs` (gate: `tsc -b` + `npm run harness`) |

## Separação de funções (GOAL-022)

| ID | Garantia | Teste |
|---|---|---|
| SD-01 | Registo criado num pedido autenticado guarda o utilizador real; `SYSTEM` só sem utilizador | `CreatorStampTest` |
| SD-02 | Regra pura: criador que não é Administrador não aprova; Administrador aprova sempre; criador `SYSTEM`/vazio é aprovável | `SegregationOfDutiesRulesTest` |
| SD-03 | Encomendas de cliente: aprovar e recusar respeitam SD-02 com 403 e a mensagem da SPEC §3.2, no ecrã de encomendas e na fila de aprovações | `SegregationOfDutiesHttpScenarioTest` |
| SD-04 | Notas de crédito, notas de débito e guias de entrega respeitam SD-02 ao aprovar e ao rejeitar; a nota do assistente de devolução criada por um Gestor fica pendente; a devolução no POS e os sinais continuam num só passo (SPEC §3.5) | `SegregationOfDutiesHttpScenarioTest` |
| SD-05 | Transferências, quebras de stock e medições de granel respeitam SD-02 ao aprovar e ao rejeitar, também na fila de aprovações; a quebra acima de 2.500 MT de um Gestor fica pendente sem abater stock; até 2.500 MT ou do Administrador continua num só passo (SPEC §3.5) | `SegregationOfDutiesHttpScenarioTest` |
| SD-06 | Aprovações genéricas (qualquer tipo da fila, pelo criador do pedido), recibos de salário, prémios, devoluções de IRPS (pelo criador do recibo de origem) e documentos de IA respeitam SD-02; prémios e documentos de IA continuam só do Administrador, que também decide os seus | `SegregationOfDutiesHttpScenarioTest` |
| SD-07 | Um documento aprovável novo entra na regra só por implementar a porta (sem mudar a regra) | `SegregationOfDutiesRulesTest` |
| SD-08 | A auditoria de cada aprovação grava criador e aprovador ("Criado por X, aprovado por Y."), também na fila de aprovações e nas operações num só passo; criador `SYSTEM` ou vazio aparece como "Criador não registado" | `SegregationOfDutiesHttpScenarioTest` |
| SD-UI-01 | Web: botão de aprovar (e de rejeitar, que o servidor também recusa) desactivado com a explicação quando o utilizador é o criador e não é Administrador; o servidor envia o criador de cada documento, também na fila de aprovações | `web/scripts/harness/rules.mjs` (regra SD-UI-01), `SegregationOfDutiesHttpScenarioTest` |
| SD-UI-02 | Desktop: o mesmo comportamento que SD-UI-01, com a explicação na dica do botão ou da acção do menu e à vista nos diálogos; todos os ecrãs com "Aprovar"/"Rejeitar" usam `SelfApprovalGuard` ou `SignedInUser.selfApprovalReason` (férias ficam de fora, SPEC §3.3) | `SegregationOfDutiesUiHarnessTest` |

## Registo de recusas (GOAL-023)

| ID | Garantia | Teste |
|---|---|---|
| AR-01 | Recusa por rota, `PermissionGuard`, outra empresa e separação de funções publica um evento de recusa | `PermissionDenialEventTest` |
| AR-02 | O módulo de auditoria grava utilizador, perfil, empresa, método, rota, motivo, IP e hora | `PermissionDenialAuditHttpScenarioTest` |
| AR-03 | Nunca grava corpo, tokens, senhas nem parâmetros com dados pessoais | `PermissionDenialAuditHttpScenarioTest` |
| AR-04 | A mesma recusa repetida em 1 minuto conta uma vez com o número de repetições | `PermissionDenialDeduplicationTest` |
| AR-05 | O registo não muda o estado nem a mensagem da resposta recusada | `PermissionDenialAuditHttpScenarioTest` |
| AR-06 | Só o Administrador consulta as recusas | `ApiRolePolicyTest` |
| AR-UI-01 | Web: filtro "Recusas de permissão" na Auditoria | `web/scripts/harness/rules.mjs` |
| AR-UI-02 | Desktop: o mesmo filtro na Auditoria | `PermissionDenialAuditUiHarnessTest` |

## Perfis configuráveis (GOAL-024)

| ID | Garantia | Teste |
|---|---|---|
| PC-01 | Catálogo de permissões área × acção com chaves `domain.action` em inglês | `PermissionCatalogTest` |
| PC-02 | Perfis de base com exactamente as permissões de hoje; a matriz actual passa sem alterações | `ApiRolePolicyTest`, `BuiltInRolePermissionsTest` |
| PC-03 | Perfil da empresa criado a partir de um perfil de base; perfis de base não editáveis | `CompanyRoleServiceTest` |
| PC-04 | O Administrador tem todas as permissões; a empresa mantém pelo menos um Administrador activo | `CompanyRoleServiceTest` |
| PC-05 | O servidor decide pela permissão do perfil do utilizador na empresa | `ConfigurableRoleHttpScenarioTest` |
| PC-06 | `costs.view` e `clients.grantCredit` substituem as verificações fixas de Gestor | `ConfigurableRoleHttpScenarioTest` |
| PC-07 | Criar, alterar, apagar perfis e mudar o perfil de um utilizador fica auditado | `ConfigurableRoleHttpScenarioTest` |
| PC-08 | Rotas novas classificadas na política | `ApiRolePolicyEndpointCoverageHarnessTest` |
| PC-09 | Migração compatível com PostgreSQL | `PostgresSchemaParityHarnessTest`, `MigrationPostgresDialectHarnessTest` |
| PC-UI-01 | Web: matriz área × acção em Configurações → Utilizadores & Permissões → Perfis | `web/scripts/harness/rules.mjs` |
| PC-UI-02 | Desktop: a mesma matriz | `ConfigurableRolesUiHarnessTest` |
