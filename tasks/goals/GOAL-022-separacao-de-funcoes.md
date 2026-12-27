---
id: GOAL-022
title: "Quem cria um documento não o aprova: aprova outro Gestor ou um Administrador"
status: TODO
priority: HIGH
spec: docs/PERMISSOES_PROFISSIONAIS_SPEC.md
harness: docs/PERMISSOES_PROFISSIONAIS_HARNESS.md
verify: ["CreatorStampTest", "SegregationOfDutiesRulesTest", "SegregationOfDutiesHttpScenarioTest", "PermissionEngineeringHarnessTest", "CodeCommentLanguageHarnessTest", "SegregationOfDutiesUiHarnessTest", "web/scripts/harness/rules.mjs"]
blockedBy: []
---

# Objectivo

Um Gestor deixa de poder aprovar o que ele próprio criou (encomendas, notas, guias, transferências, quebras,
compras, salários e o resto da SPEC §3.3); aprova outro Gestor ou um Administrador, que aprova sempre. A auditoria
mostra quem criou e quem aprovou. Regras em `docs/PERMISSOES_PROFISSIONAIS_SPEC.md` §1 e §3 (responsável, 2026-12-27).

## Critérios de aceitação

- [ ] SD-01 — criador real gravado; `SYSTEM` só sem utilizador — `CreatorStampTest`
- [ ] SD-02 — regra pura de separação de funções — `SegregationOfDutiesRulesTest`
- [ ] SD-07 — documento aprovável novo entra pela porta, sem mudar a regra — `SegregationOfDutiesRulesTest`
- [ ] PP-ENG-02 — classes novas pequenas, em inglês, regra sem Spring — `PermissionEngineeringHarnessTest`
- [ ] SD-03 — encomendas de cliente — `SegregationOfDutiesHttpScenarioTest`
- [ ] SD-04 — notas de crédito, notas de débito, guias de entrega — `SegregationOfDutiesHttpScenarioTest`
- [ ] SD-05 — transferências, quebras, medições de granel — `SegregationOfDutiesHttpScenarioTest`
- [ ] SD-06 — compras, salários, prémios, IRPS, documentos de IA — `SegregationOfDutiesHttpScenarioTest`
- [ ] SD-08 — auditoria com criador e aprovador — `SegregationOfDutiesHttpScenarioTest`
- [ ] PP-ENG-03 — auditoria por evento ou porta, sem acoplar módulos — `PermissionEngineeringHarnessTest`
- [ ] SD-UI-01 — web: botão de aprovar desactivado com a explicação — `web/scripts/harness/rules.mjs`
- [ ] SD-UI-02 — desktop: o mesmo comportamento — `SegregationOfDutiesUiHarnessTest`
- [ ] PP-ENG-04 — comentários em inglês — `CodeCommentLanguageHarnessTest`
- [ ] PP-ENG-05 — web com `tsc` e harness verdes — `web/scripts/harness/rules.mjs`

## Fora de âmbito

- Limites por valor (aprovação obrigatória acima de um montante).
- Visibilidade do Vendedor só nos seus documentos (SPEC §6, sem goal).
- Publicação do instalador do desktop (feita pelo responsável depois do merge).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
