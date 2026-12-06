---
id: GOAL-021
title: "O fecho do inventário só acerta o que foi contado, no armazém certo e sem estragar as vendas do dia"
status: DONE
priority: HIGH
spec: docs/INVENTARIO_CONTAGEM_FISICA_SPEC.md
harness: docs/INVENTARIO_CONTAGEM_FISICA_HARNESS.md
verify: ["InventoryCountingCloseRulesTest", "InventoryCountingHttpIntegrationTest", "InventoryCountingVisibilityTest", "ApiRolePolicyEndpointCoverageHarnessTest", "PostgresSchemaParityHarnessTest", "MigrationPostgresDialectHarnessTest", "PhysicalInventoryCloseUiHarnessTest", "PhysicalInventoryCountEntryTest", "DesktopThinContextTest"]
blockedBy: []
---

# Objectivo

Fechar um inventário deixa de poder estragar o stock: só os artigos contados são acertados, cada
inventário é de um armazém, o esperado é o da hora da contagem e o gestor vê um resumo antes de
confirmar. Os funcionários passam a poder contar. Regras em `docs/INVENTARIO_CONTAGEM_FISICA_SPEC.md` §5
(responsável, 2026-11-30).

## Critérios de aceitação

- [x] ICF-13 — só as linhas contadas são acertadas; 0 é contagem válida — `InventoryCountingCloseRulesTest`
- [x] ICF-14 — um armazém por inventário, esperado e acertos nesse armazém — `InventoryCountingCloseRulesTest`
- [x] ICF-15 — esperado na hora da contagem, fecho aplica a diferença — `InventoryCountingCloseRulesTest`
- [x] ICF-17 — resumo antes do fecho com os mesmos números do fecho — `InventoryCountingCloseRulesTest`
- [x] ICF-16 — funcionários contam; abrir/fechar/cancelar só gestão — `InventoryCountingHttpIntegrationTest`
- [x] ICF-UI-02 — nova sessão com armazém; ecrã do funcionário — `PhysicalInventoryCloseUiHarnessTest`
- [x] ICF-UI-03 — resumo e confirmação no Fecho & Acerto — `PhysicalInventoryCloseUiHarnessTest`

## Fora de âmbito

- Inventário por zona, recontagem, aprovação do acerto, lotes, ABC, motivos, modo leitor, portal
  (sugestões 5–12 e 14 de 2026-11-30, para goals próprios).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
- 2026-11-30 · ICF-13 · marca `counted` (com `countedAt`/`countedBy`, migração V174 que marca as linhas antigas com contado > 0 ou notas); 0 é contagem válida; o fecho só acerta linhas contadas e as não contadas não mexem no stock; KPI "contados" pela marca; `InventoryItemDTO.counted` chega ao desktop; `InventoryCountingCloseRulesTest` 4/4 verde.
- 2026-11-30 · ICF-14 · sessão com armazém (`warehouse_id`, migração V175); abrir exige armazém activo da empresa e recusa segundo inventário aberto (`DRAFT`/`IN_PROGRESS`) no mesmo armazém; esperado = stock desse armazém e acertos só nele; sessão antiga sem armazém não fecha com acerto (mensagem da SPEC); `InventorySessionDTO` com armazém e o dossiê PDF mostra-o; regra em `InventoryCountingWarehouseGuard`; `InventoryCountingCloseRulesTest` 10/10 verde. Nota: o desktop ainda não envia o armazém ao abrir (fica para ICF-UI-02), por isso "Nova sessão" é recusada com "Escolha o armazém a inventariar." até lá.
- 2026-12-01 · ICF-15 · definir o contado fixa o esperado no stock do armazém nesse momento (`fixExpectedAtCountTime`), incrementar fixa-o só na primeira leitura; antes de contada a linha mostra ao gestor o stock actual do armazém; o fecho aplica a diferença, por isso uma venda depois da contagem não estraga o resultado; InventoryCountingCloseRulesTest 14/14 e InventoryCountingVisibilityTest 6/6 verdes.
- 2026-12-01 · ICF-17 · `InventoryClosePlan` é a única fonte do fecho: `GET /api/inventory/physical-counting/{id}/close-preview` (`InventoryClosePreviewDTO`) mostra contados, a acertar, não contados, sobras, faltas, variação e linhas, e `closeAndAdjustStock` aplica exactamente esse plano; sem linhas contadas o fecho é recusado; `InventoryShownExpected` e `InventoryCountRules` extraídos para os serviços voltarem aos limites do harness de decomposição (construtor antigo sem uso removido); InventoryCountingCloseRulesTest 17/17, decomposição, ApiRolePolicy e arquitectura verdes.
- 2026-12-01 · ICF-16 · `ApiRolePolicy` deixa quem não é gestão ler `/api/inventory/physical-counting` e `/{id}` e registar `/{id}/count`; abrir, iniciar, fechar, resumo e cancelar com `PermissionGuard` no serviço e dossiê PDF no `InventoryPhysicalCountingPrintService`; quem conta vê sessões em curso e fechadas (resultado, §4.2), nunca rascunhos nem canceladas (`InventoryCountingVisibility.counterSees`); contagens só em `IN_PROGRESS`; SPEC §5.4 clarificada; InventoryCountingHttpIntegrationTest 3/3, CloseRules 17/17, Visibility 6/6 (icf08 inicia a sessão antes de a ler como vendedor), ApiRolePolicy e arquitectura verdes.
- 2026-12-01 · ICF-UI-02 · "Nova Sessão" pede o armazém (só activos, `UIHelper.createComboBox`) e envia-o no `CreateInventorySessionRequest`; o cabeçalho mostra o armazém; contar e "Fecho & Acerto" só com a sessão em contagem; quem não é gestão não vê Nova Sessão, Ciclo da Sessão nem Imprimir (`showManagementOnlyTo`); PhysicalInventoryCloseUiHarnessTest verde.
- 2026-12-01 · ICF-UI-03 · "Fecho & Acerto" pede `close-preview`, mostra `PhysicalInventoryCloseSummary` (armazém, contados, a acertar, não contados que não mudam, sobras, faltas, variação e lista) e só fecha depois de "Fechar e Acertar"; suite do desktop 1501/0 — GOAL-021 concluído.
