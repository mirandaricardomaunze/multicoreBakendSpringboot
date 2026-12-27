---
id: GOAL-024
title: "O Administrador define perfis próprios com uma matriz de permissões, sem mudar código"
status: TODO
priority: LOW
spec: docs/PERMISSOES_PROFISSIONAIS_SPEC.md
harness: docs/PERMISSOES_PROFISSIONAIS_HARNESS.md
verify: ["PermissionCatalogTest", "BuiltInRolePermissionsTest", "ApiRolePolicyTest", "CompanyRoleServiceTest", "ConfigurableRoleHttpScenarioTest", "ApiRolePolicyEndpointCoverageHarnessTest", "PostgresSchemaParityHarnessTest", "MigrationPostgresDialectHarnessTest", "PermissionEngineeringHarnessTest", "CodeCommentLanguageHarnessTest", "ConfigurableRolesUiHarnessTest", "web/scripts/harness/rules.mjs"]
blockedBy: []
---

# Objectivo

Além dos quatro perfis de base, cada empresa pode ter perfis próprios (por exemplo, "Vendedor com devoluções"),
criados pelo Administrador a partir de um perfil de base, sem regressões no que já funciona. Regras em
`docs/PERMISSOES_PROFISSIONAIS_SPEC.md` §1 e §5 (decisões por omissão da SPEC, 2026-12-27).

## Critérios de aceitação

- [ ] PC-01 — catálogo área × acção com chaves em inglês — `PermissionCatalogTest`
- [ ] PC-02 — perfis de base iguais aos de hoje, sem regressões — `BuiltInRolePermissionsTest`
- [ ] PP-ENG-02 — classes novas pequenas, em inglês, regra sem Spring — `PermissionEngineeringHarnessTest`
- [ ] PC-03 — perfis da empresa a partir de um perfil de base — `CompanyRoleServiceTest`
- [ ] PC-04 — Administrador com tudo e pelo menos um activo — `CompanyRoleServiceTest`
- [ ] PC-09 — migração compatível com PostgreSQL — `MigrationPostgresDialectHarnessTest`
- [ ] PC-05 — o servidor decide pela permissão do perfil — `ConfigurableRoleHttpScenarioTest`
- [ ] PC-06 — custos e crédito passam a permissões — `ConfigurableRoleHttpScenarioTest`
- [ ] PC-07 — alterações de perfis auditadas — `ConfigurableRoleHttpScenarioTest`
- [ ] PC-08 — rotas novas classificadas — `ApiRolePolicyEndpointCoverageHarnessTest`
- [ ] PP-ENG-03 — decisão num só sítio, sem acoplar módulos — `PermissionEngineeringHarnessTest`
- [ ] PC-UI-01 — web: matriz de perfis — `web/scripts/harness/rules.mjs`
- [ ] PC-UI-02 — desktop: a mesma matriz — `ConfigurableRolesUiHarnessTest`
- [ ] PP-ENG-04 — comentários em inglês — `CodeCommentLanguageHarnessTest`
- [ ] PP-ENG-05 — web com `tsc` e harness verdes — `web/scripts/harness/rules.mjs`

## Fora de âmbito

- Permissões por campo ou por registo individual.
- Perfis partilhados entre empresas.

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
