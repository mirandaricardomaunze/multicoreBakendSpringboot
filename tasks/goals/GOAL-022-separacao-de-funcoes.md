---
id: GOAL-022
title: "Quem cria um documento não o aprova: aprova outro Gestor ou um Administrador"
status: DONE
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

- [x] SD-01 — criador real gravado; `SYSTEM` só sem utilizador — `CreatorStampTest`
- [x] SD-02 — regra pura de separação de funções — `SegregationOfDutiesRulesTest`
- [x] SD-07 — documento aprovável novo entra pela porta, sem mudar a regra — `SegregationOfDutiesRulesTest`
- [x] PP-ENG-02 — classes novas pequenas, em inglês, regra sem Spring — `PermissionEngineeringHarnessTest`
- [x] SD-03 — encomendas de cliente — `SegregationOfDutiesHttpScenarioTest`
- [x] SD-04 — notas de crédito, notas de débito, guias de entrega — `SegregationOfDutiesHttpScenarioTest`
- [x] SD-05 — transferências, quebras, medições de granel — `SegregationOfDutiesHttpScenarioTest`
- [x] SD-06 — compras, salários, prémios, IRPS, documentos de IA — `SegregationOfDutiesHttpScenarioTest`
- [x] SD-08 — auditoria com criador e aprovador — `SegregationOfDutiesHttpScenarioTest`
- [x] PP-ENG-03 — auditoria por evento ou porta, sem acoplar módulos — `PermissionEngineeringHarnessTest`
- [x] SD-UI-01 — web: botão de aprovar desactivado com a explicação — `web/scripts/harness/rules.mjs`
- [x] SD-UI-02 — desktop: o mesmo comportamento — `SegregationOfDutiesUiHarnessTest`
- [x] PP-ENG-04 — comentários em inglês — `CodeCommentLanguageHarnessTest`
- [x] PP-ENG-05 — web com `tsc` e harness verdes — `web/scripts/harness/rules.mjs`

## Fora de âmbito

- Limites por valor (aprovação obrigatória acima de um montante).
- Visibilidade do Vendedor só nos seus documentos (SPEC §6, sem goal).
- Publicação do instalador do desktop (feita pelo responsável depois do merge).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
- 2026-12-27 · SD-01 · `CreatorStamp` decide o criador (utilizador autenticado, `SYSTEM` só sem utilizador); `BaseEntity` usa-o e 11 serviços em pedidos de utilizador deixaram de forçar `SYSTEM`
- 2026-12-27 · SD-02 · regra pura `SegregationOfDuties` (criador não aprova, Administrador aprova sempre, criador `SYSTEM`/vazio é aprovável) com `SelfApprovalDeniedException` (403) e a mensagem da SPEC; ainda não ligada aos documentos (SD-03 a SD-06)
- 2026-12-27 · SD-07 · porta `ApprovableDocument` (`getCreatedBy()`, já dado por `BaseEntity`) e `SegregationOfDuties.requireMayApprove(documento, aprovador)`; em SD-03 a SD-06 cada entidade só declara a porta e o Service chama a regra
- 2026-12-27 · PP-ENG-02 · `PermissionEngineeringHarnessTest` varre `architecture.security` (e `modules.authorization` quando existir): ≤ 150 linhas, com 5 classes antigas congeladas no tamanho actual, identificadores em inglês, e regra de separação de funções sem Spring/HTTP/JPA; PP-ENG-03 entra na mesma classe
- 2026-12-27 · SD-03 · `Order` implementa `ApprovableDocument`; aprovar e recusar encomendas pelo próprio criador dá 403 com a mensagem da SPEC, também pela fila `/api/approvals` (que deixava passar quando outro Gestor editava a encomenda). Em SD-04 a SD-06, os tipos que passam pela fila só declaram `ApprovalCallback.findApprovable`; a recusa antiga por "pedido que submeteu" (400) mantém-se e fica para rever em SD-06
- 2026-12-27 · SD-04 · sem código: falta a regra para as operações em que o Gestor cria e aprova no mesmo passo (ver Perguntas em aberto); a resposta também decide SD-05
- 2026-12-27 · SD-04/SD-05 · decisão do responsável: opção C, escrita na SPEC §3.5 (assistente de devolução e quebras acima de 2.500 MT ficam pendentes; devolução no POS e sinais num só passo)
- 2026-12-27 · SD-04 · `CreditNote`, `DebitNote` e `DeliveryGuide` implementam `ApprovableDocument`; aprovar e rejeitar pelo criador dá 403. `CreditNoteService.approve` é a decisão de uma pessoa (com a regra) e `approveWithinOperation` serve só a devolução no POS e os sinais. No assistente de devolução, "Aprovação Imediata" só está activa para o Administrador (web e desktop), a nota do Gestor fica pendente e a mensagem di-lo; um erro ao aprovar deixou de ser engolido. A nota proposta ao receber uma devolução na obra também segue a regra. Os botões de aprovar das listas ficam para SD-UI-01/02
- 2026-12-27 · SD-05 · `StockTransfer`, `StockWaste` e `BulkMeasurement` implementam `ApprovableDocument`; aprovar e rejeitar pelo criador dá 403, também na fila `/api/approvals` (transferências e quebras). A quebra acima de 2.500 MT de um Gestor fica pendente e não abate stock, também quando nasce das validades, da consignação ou do fecho da produção (usam o mesmo registo de quebras); até 2.500 MT ou do Administrador continua num só passo. `StockWasteHarnessTest` passou a exigir a regra nova para o Gestor e mantém o passo único para o Administrador
- 2026-12-27 · SD-06 · `ApprovalRequest`, `Payslip`, `SalesGoalBonus` e `AiManagedDocument` implementam `ApprovableDocument`. Na fila `/api/approvals`, um tipo que não expõe o documento (despesas, faturas, crédito) segue o criador do pedido: aprovar e rejeitar dá 403. Hoje nenhuma compra passa pela fila; quando passar, fica abrangida. A recusa antiga por "pedido que submeteu" (400) fica só para quem submete o documento de um colega. Para o responsável confirmar: (1) na devolução de IRPS conta o criador do recibo de origem, porque a devolução é calculada e não tem criador próprio; (2) o Administrador passou a poder aprovar e rejeitar os documentos de IA que criou (SPEC §3: "aprova sempre"), o que substitui a DL-05 antiga, e `AiDocumentLifecycleHarnessTest` passou a exigir a regra comum em vez do texto antigo. Corrigido também o PDF dos documentos de IA, que não cabia na coluna na base H2 de desenvolvimento (produção não era afectada)
- 2026-12-27 · SD-08 · a auditoria de cada aprovação termina com "Criado por X, aprovado por Y." (ou "Criador não registado" nos documentos antigos), pela porta `AuditTrail.recordApproval` do módulo de auditoria, que os Services de aprovação usam em vez de `AuditLogService` (adianta PP-ENG-03, que ainda precisa do teste). A fila `/api/approvals` passou a auditar cada aprovação (`APPROVAL_REQUEST_APPROVE`) com o criador do documento, não com quem o submeteu; a devolução de IRPS grava uma entrada por recibo, porque os criadores podem ser diferentes. Os códigos novos têm nome na Auditoria da web e do desktop. As quebras até 2.500 MT, aprovadas automaticamente, continuam só com a entrada de registo (quem registou e o estado)
- 2026-12-27 · PP-ENG-03 · só testes, porque o código já usava a porta desde SD-08: `PermissionEngineeringHarnessTest` descobre sozinho os Services que chamam `SegregationOfDuties.requireMayApprove` e exige que só conheçam a porta `AuditTrail` (as classes de autorização também) e que registem a aprovação com `recordApproval`; um código `*_APPROVE` num `logCurrent`/`logEvent` comum é recusado em qualquer módulo. Confirmado que falha com uma violação introduzida de propósito e retirada
- 2026-12-27 · SD-UI-01 · na web, aprovar e rejeitar ficam desactivados com a explicação da SPEC §3.6 para quem criou o documento e não é Administrador: aprovações, encomendas, guias, notas, transferências, quebras, granel, recibos de salário, IRPS, prémios e documentos de IA (férias ficam de fora, SPEC §3.3). A regra está em `useSelfApproval` e o kit ganhou `disabledReason` (dica no botão, linha por baixo no menu "Acções"). Os DTOs que não traziam o criador ganharam `createdBy`, que SD-UI-02 também vai usar; na fila só os pedidos pendentes o trazem, e é o do documento, não o de quem submeteu. **Por confirmar no gate:** o `node` não estava autorizado nesta iteração, por isso o `tsc` e o harness da web (regra nova SD-UI-01) não correram, e `web/src/contracts/generated.ts` foi editado à mão no formato do gerador (convém correr `npm run gen:contracts`). Corrigidos dois limites de linhas que o goal já tinha ultrapassado em iterações anteriores: `ApprovalLifecycleService` (nova classe `ApprovalCallbackRouter`) e `StockWasteLifecycleService`
- 2026-12-27 · SD-UI-02 · no desktop, aprovar e rejeitar ficam desactivados com a explicação da SPEC §3.6 para quem criou o documento e não é Administrador, nos mesmos ecrãs da web (férias de fora). A regra está em `SignedInUser.selfApprovalReason` e o efeito nos botões e menus em `SelfApprovalGuard` (segue a linha seleccionada; explicação na dica). Nas aprovações, encomendas e IRPS a explicação fica à vista no diálogo; no IRPS os recibos próprios não se podem marcar e aparecem "(criado por si)". Só bloqueia enquanto o documento espera decisão. Teste novo e suite do desktop verdes, menos `OrderEditorHarnessTest`, que procurava `auditLogService` no servidor desde que SD-08 passou à porta `AuditTrail`: corrigido o nome no teste, a exigência é a mesma. **Por confirmar no gate:** o diff-guard não estava autorizado nesta iteração
- 2026-12-27 · PP-ENG-04 · os comentários acrescentados por este goal já estavam em inglês, e o Java não tem nenhum em português (CCL-01). O teste não via a web, que a SPEC §1 inclui: a regra nova CCL-02 conta os comentários em português de `web/src` e `web/scripts` e recusa que o total passe dos 348 que já existiam. Esses 348 ficam por traduzir; quem os traduzir baixa o limite no teste. Limite da regra: conta o total, por isso um comentário novo em português passa se outro antigo for retirado
- 2026-12-27 · PP-ENG-05 · sem código novo: o gate das 22:39 correu `tsc -b` e o harness da web com sucesso (`web exit 0`, regra SD-UI-01 incluída), e nada em `web/` nem em `contracts/` mudou desde o commit do SD-UI-01. O `npm` não estava autorizado nesta iteração, por isso a prova é a do gate. O `generated.ts` editado à mão em SD-UI-01 foi comparado com os 8 contratos Java alterados e tem os mesmos campos; o gerador (`npm run gen:contracts`) continua por correr. Goal fechado, sujeito à suite completa do gate final
