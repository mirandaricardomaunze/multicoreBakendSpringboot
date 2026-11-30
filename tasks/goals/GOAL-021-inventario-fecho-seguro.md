---
id: GOAL-021
title: "O fecho do inventário só acerta o que foi contado, no armazém certo e sem estragar as vendas do dia"
status: TODO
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

- [ ] ICF-13 — só as linhas contadas são acertadas; 0 é contagem válida — `InventoryCountingCloseRulesTest`
- [ ] ICF-14 — um armazém por inventário, esperado e acertos nesse armazém — `InventoryCountingCloseRulesTest`
- [ ] ICF-15 — esperado na hora da contagem, fecho aplica a diferença — `InventoryCountingCloseRulesTest`
- [ ] ICF-17 — resumo antes do fecho com os mesmos números do fecho — `InventoryCountingCloseRulesTest`
- [ ] ICF-16 — funcionários contam; abrir/fechar/cancelar só gestão — `InventoryCountingHttpIntegrationTest`
- [ ] ICF-UI-02 — nova sessão com armazém; ecrã do funcionário — `PhysicalInventoryCloseUiHarnessTest`
- [ ] ICF-UI-03 — resumo e confirmação no Fecho & Acerto — `PhysicalInventoryCloseUiHarnessTest`

## Fora de âmbito

- Inventário por zona, recontagem, aprovação do acerto, lotes, ABC, motivos, modo leitor, portal
  (sugestões 5–12 e 14 de 2026-11-30, para goals próprios).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
