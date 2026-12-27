---
id: GOAL-023
title: "Cada pedido recusado por permissão fica na auditoria: quem, o quê, quando e de onde"
status: TODO
priority: MEDIUM
spec: docs/PERMISSOES_PROFISSIONAIS_SPEC.md
harness: docs/PERMISSOES_PROFISSIONAIS_HARNESS.md
verify: ["PermissionDenialEventTest", "PermissionDenialDeduplicationTest", "PermissionDenialAuditHttpScenarioTest", "ApiRolePolicyTest", "PermissionEngineeringHarnessTest", "CodeCommentLanguageHarnessTest", "PermissionDenialAuditUiHarnessTest", "web/scripts/harness/rules.mjs"]
blockedBy: []
---

# Objectivo

O Administrador passa a ver na Auditoria as tentativas recusadas por falta de permissão, sem dados sensíveis e sem
repetições a encher o registo. Regras em `docs/PERMISSOES_PROFISSIONAIS_SPEC.md` §1 e §4 (responsável, 2026-12-27).

## Critérios de aceitação

- [ ] AR-01 — toda a recusa publica um evento — `PermissionDenialEventTest`
- [ ] AR-04 — repetições dentro de 1 minuto contam uma vez — `PermissionDenialDeduplicationTest`
- [ ] PP-ENG-02 — classes novas pequenas, em inglês, regra sem Spring — `PermissionEngineeringHarnessTest`
- [ ] AR-02 — auditoria com utilizador, perfil, empresa, rota, motivo, IP e hora — `PermissionDenialAuditHttpScenarioTest`
- [ ] AR-03 — sem corpo, tokens, senhas nem dados pessoais — `PermissionDenialAuditHttpScenarioTest`
- [ ] AR-05 — a resposta recusada não muda — `PermissionDenialAuditHttpScenarioTest`
- [ ] PP-ENG-03 — segurança publica, auditoria grava; sem acoplar módulos — `PermissionEngineeringHarnessTest`
- [ ] AR-06 — só o Administrador consulta — `ApiRolePolicyTest`
- [ ] AR-UI-01 — web: filtro "Recusas de permissão" — `web/scripts/harness/rules.mjs`
- [ ] AR-UI-02 — desktop: o mesmo filtro — `PermissionDenialAuditUiHarnessTest`
- [ ] PP-ENG-04 — comentários em inglês — `CodeCommentLanguageHarnessTest`
- [ ] PP-ENG-05 — web com `tsc` e harness verdes — `web/scripts/harness/rules.mjs`

## Fora de âmbito

- Alertas automáticos por excesso de recusas (decisão futura do responsável).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
