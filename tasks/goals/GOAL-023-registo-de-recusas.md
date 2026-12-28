---
id: GOAL-023
title: "Cada pedido recusado por permissão fica na auditoria: quem, o quê, quando e de onde"
status: DONE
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

- [x] AR-01 — toda a recusa publica um evento — `PermissionDenialEventTest`
- [x] AR-04 — repetições dentro de 1 minuto contam uma vez — `PermissionDenialDeduplicationTest`
- [x] PP-ENG-02 — classes novas pequenas, em inglês, regra sem Spring — `PermissionEngineeringHarnessTest`
- [x] AR-02 — auditoria com utilizador, perfil, empresa, rota, motivo, IP e hora — `PermissionDenialAuditHttpScenarioTest`
- [x] AR-03 — sem corpo, tokens, senhas nem dados pessoais — `PermissionDenialAuditHttpScenarioTest`
- [x] AR-05 — a resposta recusada não muda — `PermissionDenialAuditHttpScenarioTest`
- [x] PP-ENG-03 — segurança publica, auditoria grava; sem acoplar módulos — `PermissionEngineeringHarnessTest`
- [x] AR-06 — só o Administrador consulta — `ApiRolePolicyTest`
- [x] AR-UI-01 — web: filtro "Recusas de permissão" — `web/scripts/harness/rules.mjs`
- [x] AR-UI-02 — desktop: o mesmo filtro — `PermissionDenialAuditUiHarnessTest`
- [x] PP-ENG-04 — comentários em inglês — `CodeCommentLanguageHarnessTest`
- [x] PP-ENG-05 — web com `tsc` e harness verdes — `web/scripts/harness/rules.mjs`

## Fora de âmbito

- Alertas automáticos por excesso de recusas (decisão futura do responsável).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
- 2026-12-28 · AR-01 · cada recusa publica um `PermissionDeniedEvent` (`architecture.events`) pelo `PermissionDenialPublisher`: o `SecurityInterceptor` chama-o nas recusas antes do controller e o `PermissionDenialExceptionObserver` nas que saem de um Service, sem mexer na resposta. `CompanyAccessDeniedException` distingue "outra empresa" com o mesmo estado e mensagem de antes. O evento já traz utilizador, perfil, empresa, método, rota sem parâmetros, motivo, IP e hora; ainda ninguém o ouve (AR-04 e AR-02). Para AR-02: ao tentar entrar numa empresa sem acesso, `companyId` é a empresa pedida e o perfil vem vazio. Não publicam, por não serem recusas de perfil: sessão do portal fora das rotas do portal, chaves da API pública no filtro e contrato de licença por aceitar
- 2026-12-28 · AR-04 · regra pura `PermissionDenialDeduplicator` (`modules/audit/service`): junta a mesma recusa durante 1 minuto e entrega `RepeatedDenial` (primeira recusa + repetições) só com a contagem fechada, porque a auditoria não se altera depois de gravada. A empresa entra na chave, para cada empresa ver as suas recusas (esclarecido na SPEC §4.3). Ainda não está ligada ao evento. Para AR-02: um componente da auditoria ouve o evento (`register`), grava `takeClosed(agora)` por agendamento e `takeAll()` ao encerrar, com a hora da primeira recusa (hoje `logEvent` usa sempre a hora actual)
- 2026-12-28 · PP-ENG-02 · só testes, porque as classes já cumpriam: `PermissionEngineeringHarnessTest` só via `architecture.security` e passa a verificar tamanho e nomes em inglês de qualquer classe do servidor com `Denial`/`Denied` no nome ou que use o `PermissionDeniedEvent`, em qualquer pacote (o ouvinte de AR-02 fica coberto sem o listar). O evento, as excepções de recusa e a regra das repetições têm de ficar sem Spring/HTTP/JPA. `SecurityInterceptor` congelado em 181 linhas (era 184). Confirmado que falha com uma violação introduzida de propósito e retirada
- 2026-12-28 · AR-02 · `PermissionDenialRecorder` (`modules/audit/service`) ouve o `PermissionDeniedEvent`, conta em memória e grava em segundo plano (de 15 em 15 segundos, as contagens fechadas; ao encerrar, todas) com a acção `PERMISSION_DENIED` e a hora da primeira recusa (`AuditLogService.logPastEvent`). Utilizador, empresa, IP e hora vão nas colunas próprias; método, rota, perfil, repetições e motivo no texto (`PermissionDenialDescription`), sem migração. Uma entrada que falhe não perde as outras. A acção já tem nome em PT na web e no desktop. Para AR-03: a rota é gravada tal como foi pedida, por isso falta provar (ou tratar) dados pessoais em segmentos da rota. Para AR-06: a política de `/api/audit` vale para toda a auditoria e não distingue `PERMISSION_DENIED`; verificar também `/logs`, `/logs/page` e `/logs/reference`
- 2026-12-28 · AR-03 · a rota do evento passa a vir do modelo da rota (`PermissionDenialPath`, `architecture.security`) e não do texto pedido: ficam só números internos, anos e meses (`/api/comercial/invoices/57`); utilizadores, códigos de vale e outros valores ficam com o nome da variável (`/api/users/{username}/role`) e uma rota inexistente fica `/api/**`. Regra escrita na SPEC §4.2; as repetições contam pela rota já limpa (§4.3). Corpo, parâmetros e sessão nunca entravam no evento e agora está provado por HTTP. Revistos os motivos das recusas: são todos textos fixos
- 2026-12-28 · AR-05 · só testes, porque o código já cumpria: a resposta inteira (estado, código e mensagem, escritos por extenso no teste) é a mesma com o registo a funcionar e com um ouvinte que falha, na recusa pela rota, por outra empresa, pela plataforma e no serviço (403 e 400). Confirmado que falha se o `PermissionDenialPublisher` deixar passar o erro do ouvinte (alteração de propósito, retirada). Os tipos de excepção mudados em AR-01 não alteraram estados: `requireSuperAdmin` e `requireCompanyRole` só são chamados no `SecurityInterceptor`, que já respondia 403
- 2026-12-28 · PP-ENG-03 · só testes, porque o código já cumpria: `PermissionEngineeringHarnessTest` passa a exigir que só `architecture.security` crie o `PermissionDeniedEvent`, que o módulo de auditoria o ouça, e que nenhuma classe de recusa nomeie outro módulo nem (fora da segurança) `architecture.security`. Outros módulos podem vir a ouvir o evento. Confirmado que falha com uma violação introduzida de propósito e retirada
- 2026-12-28 · AR-06 · o Gestor lia as recusas, porque a política de `/api/audit` valia para toda a auditoria. Rota nova `GET /api/audit/permission-denials` (`page`, `size`, `q`; empresa activa), só para o Administrador na `ApiRolePolicy` e também no serviço. `AuditTrailReader` (`modules/audit/service`) decide o que cada perfil lê: em `/logs`, `/logs/page` (resultados e totais) e `/logs/reference` o Gestor vê tudo menos `PERMISSION_DENIED`, e o Administrador vê tudo. Regra escrita na SPEC §4.5. A monitorização e as cópias de segurança já eram só do Administrador. Para AR-UI-01 e AR-UI-02: o filtro usa a rota nova, com a mesma resposta paginada de `/logs/page`, e só aparece ao Administrador
- 2026-12-28 · AR-UI-01 · em Configurações → Log de Auditoria Geral, o Administrador tem a escolha "Todos os registos" / "Recusas de permissão" (`AuditLogTab`), que lê a rota própria por `auditApi.getPermissionDenialPage`; a pesquisa e as páginas funcionam como na auditoria geral. Regra AR-UI-01 nova no harness da web (rota, `useIsAdmin` e opção só para o Administrador). Por confirmar pelo gate: nesta iteração o `node` e o `tsc` não estavam autorizados, por isso nem o harness da web nem os tipos foram corridos, e a regra não foi vista a falhar antes da implementação. Para AR-UI-02: usar os mesmos textos no desktop
- 2026-12-28 · AR-UI-02 · em Configurações → Log de Auditoria Geral do desktop (`ConfigPanel`), o Administrador tem a mesma escolha "Todos os registos" / "Recusas de permissão", que lê a rota própria por `AuditApiClient.getPermissionDenialPage`, com a pesquisa e as páginas de sempre. A visibilidade é revista ao abrir o ecrã, porque o perfil pode mudar com a empresa. Uma resposta atrasada da vista anterior é ignorada. Teste visto a falhar antes do filtro existir; o ecrã não foi aberto na aplicação real. O desktop mudou: falta a versão nova e o instalador, feitos pelo responsável depois do merge (SPEC §2). Para PP-ENG-04: `CodeCommentLanguageHarnessTest` já passa com este código
- 2026-12-28 · PP-ENG-04 · os comentários novos do goal já estavam em inglês, mas o teste deixava passar uma frase em português dentro de um Javadoc em inglês (visto com uma violação de propósito, retirada). `CodeCommentLanguageHarnessTest` passa a avaliar também cada linha sozinha (CCL-03, visto a falhar antes). A regra mais apertada apanhou 4 comentários Java com termos em português sem aspas ou com aspas partidas em duas linhas (corrigidos) e mais 3 na web: em vez de subir o limite de 348, foram traduzidos os de `useAccess.ts` e os dos ficheiros web tocados neste goal. Só mudaram comentários e esse teste. Para PP-ENG-05: falta correr `tsc -b` e `npm run harness` na web
- 2026-12-28 · PP-ENG-05 · sem código novo: a prova é o gate da iteração 8, que correu `npx tsc -b && npm run harness` sobre o código web actual (commit `1187ee09`) e terminou sem erros, com todas as regras cumpridas, incluindo AR-UI-01 (fica assim confirmada a regra que estava por confirmar). Nesta iteração os dois comandos não estavam autorizados e não foram corridos de novo; o gate volta a corrê-los antes do commit. Goal DONE (sem `graphNode`). Fica para o responsável, depois do merge: versão nova e instalador do desktop (SPEC §2) e ver o filtro nos ecrãs reais, que não foram abertos em nenhuma iteração
