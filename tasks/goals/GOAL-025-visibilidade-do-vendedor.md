---
id: GOAL-025
title: "O Vendedor vê só os documentos que criou; o Gestor e o Administrador vêem tudo"
status: TODO
priority: MEDIUM
spec: docs/PERMISSOES_PROFISSIONAIS_SPEC.md
harness: docs/PERMISSOES_PROFISSIONAIS_HARNESS.md
verify: ["OwnDocumentsScopeTest", "SellerVisibilityHttpScenarioTest", "ApiRolePolicyTest", "PermissionEngineeringHarnessTest", "CodeCommentLanguageHarnessTest", "SellerVisibilityUiHarnessTest", "web/scripts/harness/rules.mjs"]
blockedBy: []
---

# Objectivo

Cada Vendedor deixa de ver as cotações, encomendas, vendas e faturas dos colegas; o Gestor e o Administrador
continuam a ver tudo. Regras em `docs/PERMISSOES_PROFISSIONAIS_SPEC.md` §1 e §7 (responsável, 2026-12-27).

## Critérios de aceitação

- [ ] VS-01 — regra pura de visibilidade — `OwnDocumentsScopeTest`
- [ ] PP-ENG-02 — classes novas pequenas, em inglês, regra sem Spring — `PermissionEngineeringHarnessTest`
- [ ] VS-02 — cotações e encomendas — `SellerVisibilityHttpScenarioTest`
- [ ] VS-03 — vendas do POS e faturas — `SellerVisibilityHttpScenarioTest`
- [ ] VS-04 — impressão, PDF e exportações — `SellerVisibilityHttpScenarioTest`
- [ ] VS-05 — totais e painel do Vendedor — `SellerVisibilityHttpScenarioTest`
- [ ] VS-06 — perfis da empresa e `documents.viewAll` — `SellerVisibilityHttpScenarioTest`
- [ ] PP-ENG-03 — regra num só sítio, sem acoplar módulos — `PermissionEngineeringHarnessTest`
- [ ] VS-UI-01 — web: aviso nas listas do Vendedor — `web/scripts/harness/rules.mjs`
- [ ] VS-UI-02 — desktop: o mesmo aviso — `SellerVisibilityUiHarnessTest`
- [ ] PP-ENG-04 — comentários em inglês — `CodeCommentLanguageHarnessTest`
- [ ] PP-ENG-05 — web com `tsc` e harness verdes — `web/scripts/harness/rules.mjs`

## Fora de âmbito

- Visibilidade por loja ou unidade de negócio.
- Outros documentos (notas de crédito, guias, recibos) e outros perfis.
- Publicação do instalador do desktop (feita pelo responsável depois do merge).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
