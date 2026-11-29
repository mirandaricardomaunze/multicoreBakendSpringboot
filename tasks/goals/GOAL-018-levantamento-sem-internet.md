---
id: GOAL-018
title: "Cliente levanta material já pago mesmo sem internet no estaleiro"
status: IN_PROGRESS
priority: MEDIUM
spec: docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md
harness: docs/LEVANTAMENTO_CONTINGENCIA_HARNESS.md
verify: ["PickupOfflineCacheTest", "PickupContingencyQueueTest", "PickupContingencySyncTest", "PickupContingencyIncidentTest", "PickupContingencyHttpIntegrationTest", "ApiRolePolicyEndpointCoverageHarnessTest", "PostgresSchemaParityHarnessTest", "MigrationPostgresDialectHarnessTest", "PrintableTextHarnessTest", "PickupContingencyUiHarnessTest"]
blockedBy: []
---

# Objectivo

Quando a internet cai, o balcão do estaleiro emite um talão de levantamento provisório limitado ao último
saldo conhecido; quando a ligação volta, o talão vira LV normal ou, se não puder ser aceite, vai para o
gestor resolver. Regras em `docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md` §3 (decididas pelo responsável em 2026-11-28).

## Critérios de aceitação

- [x] LC2-01 — saldos guardados no computador — `PickupOfflineCacheTest`
- [x] LC2-02 — regras do talão provisório e limite pelo saldo guardado — `PickupContingencyQueueTest`
- [x] LC2-03 — fila local durável — `PickupContingencyQueueTest`
- [x] LC2-04 — impressão do talão provisório no desktop — `PickupContingencyQueueTest`
- [x] LC2-05 — servidor aceita o talão sincronizado sem duplicar — `PickupContingencySyncTest`
- [x] LC2-06 — servidor grava incidente "Para rever" na recusa — `PickupContingencySyncTest`
- [x] LC2-07 — sincronização em segundo plano e manual — `PickupContingencyQueueTest`
- [x] LC2-08 — gestor aceita, cobra a diferença ou anula — `PickupContingencyIncidentTest`
- [x] LC2-09 — endpoints, perfis e empresa activa — `PickupContingencyHttpIntegrationTest`
- [ ] LC2-UI-01 — ecrã Material por Levantar sem ligação — `PickupContingencyUiHarnessTest`
- [ ] LC2-UI-02 — ecrã de incidentes para a gestão — `PickupContingencyUiHarnessTest`

## Fora de âmbito

- Login sem internet; guias, faturas e produção sem internet; stock (SPEC §4).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
- 2026-11-28 · LC2-01 · `PickupOfflineCache` guarda por empresa, em `%LOCALAPPDATA%/MulticoreERP/data/pickup_offline_balances.json` (pasta comum em `DesktopDataDirectory`, agora usada também pelos stores do POS), as contas de levantamento com fatura, cliente, prazo, estado, fatura activa e saldo por linha, mais a data/hora da gravação; gravação atómica (temporário + troca), ficheiro estragado é ignorado e regravado; `PickupOfflineSnapshotter` copia o que o ecrã Material por Levantar carregou com ligação (saldo por linha só das abertas, das fechadas/anuladas só o estado) e o `PickupsPanel` corre-o em segundo plano após cada carregamento; `PickupOfflineCacheTest` 5/5, `PickupUiHarnessTest`, `PosContingencyManagerTest` e `DesktopThinContextTest` verdes.
- 2026-11-28 · LC2-02 · `PickupContingencyRules` (desktop, sem I/O): provisório só quando `ConnectivityErrors` (detecção de falha de rede extraída do `PosContingencyManager`, que agora delega) reconhece rede/timeout, nunca numa recusa do servidor; limite por linha = saldo guardado − provisórios por sincronizar (nunca negativo), acima disso recusado com mensagem PT-MZ; conta fechada/anulada ou fatura anulada recusada; prazo vencido só com sessão de gestão; chave `CONT-LV-YYYYMMDD-HHMMSS-XXXX` com sufixo de `SecureRandom`; `PickupContingencyQueueTest` (`lc202_*`) 5/5 e `PosContingencyManagerTest` verdes.
- 2026-11-28 · LC2-03 · `PickupContingencyQueue` (desktop) guarda os talões provisórios em `pickup_contingency_queue.json` na pasta de dados local, com chave, empresa, conta, fatura, cliente, linhas (artigo, unidade, quantidade), quem levanta, documento, viatura, utilizador e data/hora; o ficheiro é a fonte de verdade (sobrevive a reinício), gravação atómica via `AtomicJsonFile` (agora partilhado com `PickupOfflineCache`), ordem FIFO por emissão, filtro por empresa, `pendingByLine` alimenta o limite do LC2-02; estados `PENDING_SYNC` → `SYNCED` (com número LV) / `REVIEW_NEEDED` (com motivo), sem segunda transição nem chave repetida; ficheiro ilegível é guardado à parte (`.corrupt-…`), nunca apagado; `PickupContingencyQueueTest` 8/8 e `PickupOfflineCacheTest` 5/5 verdes.
- 2026-11-28 · LC2-04 · `PickupContingencySlipText` (desktop, puro) monta o talão provisório: título `TALÃO PROVISÓRIO DE LEVANTAMENTO (SEM LIGAÇÃO)`, chave, data/hora, cliente, fatura, artigos (código, nome, quantidade com `DisplayNumbers.qty` e unidade), quem levanta, documento, viatura, emitido por, espaço para as duas assinaturas e o aviso final; texto escrito pelo utilizador fora do Cp1252 sai como `?` e campos vazios como `-`; `PickupContingencySlipPrinter` imprime-o com AWT `Printable` (em páginas, diálogo de impressão, sem servidor e sem compor PDF, como o talão de contingência do POS); `PickupContingencyQueueTest` 10/10, `PrintableTextHarnessTest`, `MultiModuleArchitectureHarnessTest`, `CleanArchitectureHarnessTest` e `DesktopThinContextTest` verdes.
- 2026-11-29 · LC2-05 · `POST /api/pickups/slips` aceita `offlineIssuedAt`/`offlineIssuedBy` (novos campos opcionais do `IssuePickupRequest`, com construtor de 8 argumentos para o talão com ligação): o `PickupService` emite o LV normal, guarda a chave `CONT-LV-…` em `request_key` e a data/hora real e quem emitiu sem ligação em `material_pickups.offline_issued_at/_by` (migração `V171`, sintaxe PostgreSQL), regista-os na auditoria `MATERIAL_PICKUP_ISSUE` e devolve-os no `MaterialPickupDTO`; campos sem ligação incompletos (sem chave, hora ou emissor) são recusados com mensagem PT-MZ; reenviar a mesma chave devolve o mesmo talão sem descontar duas vezes; `PickupContingencySyncTest` (`lc205_*`) 4/4, `PickupHttpIntegrationTest`, `MigrationPostgresDialectHarnessTest`, `CleanArchitectureHarnessTest` e `MultiModuleArchitectureHarnessTest` verdes.
- 2026-11-29 · LC2-06 · `PickupSlipSyncService` passa a ser a entrada de `POST /api/pickups/slips`: talão com ligação segue para o `PickupService`; talão provisório (chave + hora + emissor) recusado por regra de negócio faz rollback do LV (saldo intacto) e grava, em transacção própria, um `PickupContingencyIncident` `REVIEW_NEEDED` "Para rever" (migração `V172`, sintaxe PostgreSQL, único por empresa+chave) com conta, quem levanta, documento, viatura, notas, hora/emissor sem ligação, linhas (artigo, unidade, quantidade) e o motivo, auditado `PICKUP_CONTINGENCY_INCIDENT`; a resposta 400 traz a chave e "Para rever"; reenviar a chave devolve a mesma recusa sem segundo incidente; recusas de perfil/empresa, talões com ligação e dados sem ligação incompletos não criam incidente; `GET /api/pickups/incidents/review-needed` (só ADMIN/MANAGER no `ApiRolePolicy`) alimenta o sino da gestão; `PickupContingencySyncTest` 8/8, `ApiRolePolicyEndpointCoverageHarnessTest`, `PickupHttpIntegrationTest`, `MigrationPostgresDialectHarnessTest`, `CleanArchitectureHarnessTest` e `MultiModuleArchitectureHarnessTest` verdes.
- 2026-11-29 · LC2-07 · `PickupContingencySynchronizer` (desktop, sem Spring) envia os talões por sincronizar da empresa activa por ordem de emissão como `IssuePickupRequest` (chave `CONT-LV-…` em `requestKey`, `offlineIssuedAt`/`offlineIssuedBy`, linhas): aceite → `SYNCED` com o número LV; recusa do servidor 400/404/409/422 → `REVIEW_NEEDED` com o motivo e segue; rede, sessão (401), perfil (403) ou erro do servidor → fica `PENDING_SYNC` e pára até à próxima tentativa; `PickupContingencySyncService` (componente `desktop`) tenta a cada 45 s para a empresa da sessão aberta (`DesktopSessionStore.findActiveCompanyId`, seguro em segundo plano) e expõe "Sincronizar agora" com progresso e resumo PT-MZ, mais a fila partilhada para o ecrã; `PickupContingencyQueueTest` 14/14, `PickupOfflineCacheTest`, `PosContingencyManagerTest`, `DesktopThinContextTest`, `CleanArchitectureHarnessTest` e `MultiModuleArchitectureHarnessTest` verdes.
- 2026-11-29 · LC2-08 · `POST /api/pickups/incidents/{id}/resolve` (rota já só ADMIN/MANAGER no `ApiRolePolicy`) com `ResolvePickupIncidentRequest` (decisão `ACCEPTED`/`CHARGED_DIFFERENCE`/`VOIDED`, nota obrigatória, fatura para cobrar a diferença): `PickupIncidentResolutionService` tranca o incidente (`PESSIMISTIC_WRITE`), recusa resolver duas vezes, e emite os LV pelo `PickupService.issue` (saldo nunca negativo, guardando quem levanta e a hora real sem ligação): aceitar emite na mesma conta só se o saldo actual chegar; cobrar a diferença abre/usa a conta da fatura nova do mesmo cliente (`PickupService.openOrGet`), põe na conta original o que o saldo cobre e o resto nas linhas do mesmo artigo da fatura nova (chave `…-DIF`), recusando se as duas não cobrem; anular fecha sem talão; fica `RESOLVED` com decisão, nota, quem, quando e os números LV (migração `V173`, sintaxe PostgreSQL), auditado `PICKUP_INCIDENT_RESOLVE`; helpers HTTP partilhados em `PickupContingencyFixture`; `PickupContingencyIncidentTest` 6/6, `PickupContingencySyncTest` 8/8, `PickupHttpIntegrationTest`, `ApiRolePolicyEndpointCoverageHarnessTest`, `MigrationPostgresDialectHarnessTest`, `CleanArchitectureHarnessTest` e `MultiModuleArchitectureHarnessTest` verdes.
- 2026-11-29 · LC2-09 · `PickupContingencyHttpIntegrationTest` (`lc209_*`) prova por HTTP a §3.5 sem mudar código de produção: um SELLER da mesma empresa sincroniza o talão provisório emitido sem ligação por outro utilizador (fica o LV, a chave e `offlineIssuedBy` do emissor real); EMPLOYEE recebe 403 ao sincronizar, sem descontar saldo nem criar incidente; SELLER recebe 403 ao listar e resolver incidentes, MANAGER vê e resolve; sincronizar, listar e resolver noutra empresa que não a activa é recusado, sem incidente novo e com o incidente original ainda "Para rever"; `PickupContingencyHttpIntegrationTest` 4/4 e `ApiRolePolicyEndpointCoverageHarnessTest` verdes.
