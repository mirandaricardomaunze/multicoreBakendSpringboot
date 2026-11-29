---
id: GOAL-017
title: "Entregas agendadas por dia e camião, com prova de entrega e devolução na obra"
status: DONE
priority: MEDIUM
spec: docs/ENTREGAS_AGENDA_PROVA_SPEC.md
harness: docs/ENTREGAS_AGENDA_PROVA_HARNESS.md
verify: ["DeliveryScheduleRulesTest", "DeliveryAgendaQueryHarnessTest", "DeliveryProofTest", "SiteReturnTest", "SiteReturnReceiptTest", "CreditNoteServiceTest", "DeliveryGuideBillingHarnessTest", "DeliveryScheduleHttpIntegrationTest", "ApiRolePolicyEndpointCoverageHarnessTest", "PostgresSchemaParityHarnessTest", "MigrationPostgresDialectHarnessTest", "DeliveryAgendaUiHarnessTest"]
blockedBy: []
---

# Objectivo

O estaleiro sabe que entregas há em cada dia e em que camião, guarda a prova de quem recebeu o material
e, quando sobra material na obra, o stock volta ao chegar ao armazém e a nota de crédito fica pronta para
o gestor aprovar. Regras em `docs/ENTREGAS_AGENDA_PROVA_SPEC.md` §3 (decididas pelo responsável em 2026-11-28).

## Critérios de aceitação

- [x] EN-01 — agendar guia aprovada com dia, período e camião; estados da entrega — `DeliveryScheduleRulesTest`
- [x] EN-02 — não entregue com motivo, reagendar, sem stock — `DeliveryScheduleRulesTest`
- [x] EN-03 — agenda do dia por camião e período — `DeliveryScheduleRulesTest`
- [x] EN-04 — prova de entrega: nome obrigatório, assinatura e foto opcionais — `DeliveryProofTest`
- [x] EN-05 — prova no PDF da guia — `DeliveryProofTest`
- [x] EN-06 — registar devolução na obra sem mexer no stock — `SiteReturnTest`
- [x] EN-07 — receber devolução no armazém repõe o stock — `SiteReturnReceiptTest`
- [x] EN-08 — guia faturada: nota de crédito pendente sem segunda devolução de stock — `SiteReturnTest`
- [x] EN-09 — guia por faturar: fatura só o líquido entregue — `SiteReturnTest`
- [x] EN-10 — endpoints, perfis e empresa activa — `DeliveryScheduleHttpIntegrationTest`
- [x] EN-UI-01 — acções agendar, registar entrega e não entregue — `DeliveryAgendaUiHarnessTest`
- [x] EN-UI-02 — acções devolução na obra e receber devolução — `DeliveryAgendaUiHarnessTest`
- [x] EN-UI-03 — separador Agenda de Entregas — `DeliveryAgendaUiHarnessTest`

## Fora de âmbito

- App de telemóvel do motorista, GPS, hora exacta, frete e manifestos (SPEC §4).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
- 2026-11-28 · EN-01 · `DeliveryScheduleService.schedule` agenda/reagenda só guias aprovadas (dia ≥ hoje, Manhã/Tarde, viatura operacional da empresa via `VehicleLookup.requireForCompany`), estado `DeliveryStatus` na guia (V165), entregue não se reagenda; `DeliveryScheduleRulesTest` 16/16 verde.
- 2026-11-28 · EN-02 · `DeliveryScheduleService.markNotDelivered` só em entregas agendadas, motivo obrigatório (≤255, guardado em `not_delivered_reason`, V166) e auditoria `DELIVERY_NOT_DELIVERED`; reagendar volta a Agendada e limpa o motivo; serviço sem dependência do inventário; `DeliveryScheduleRulesTest` 25/25 verde.
- 2026-11-28 · EN-03 · `DeliveryAgendaService.agenda(dia, camião)` (dia por omissão amanhã) lê `findScheduledForDay` (guias aprovadas da empresa activa com entrega marcada para o dia), agrupa por camião e Manhã/Tarde com cliente, morada, contacto (da encomenda, senão do cliente), número e estado; `DeliveryScheduleRulesTest` 30/30 e `DeliveryAgendaQueryHarnessTest` 1/1 verdes.
- 2026-11-28 · EN-04 · `DeliveryProofService.confirm` regista a entrega só de guias aprovadas e agendadas: nome de quem recebeu obrigatório (2–120), documento (≤40), assinatura e foto PNG/JPEG opcionais validadas pelo `ImagePayloadValidator` (≤2 MB), quem/quando registados, em tabela própria `delivery_proofs` (V167, uma por guia); prova imutável, auditoria `DELIVERY_CONFIRM`, `find` para o detalhe; `DeliveryProofTest` 21/21 verde.
- 2026-11-28 · EN-05 · PDF da guia (todas as vias) ganha o bloco "Prova de entrega" (`DeliveryProofBlockRenderer`): recebido por (nome e documento), data/hora do registo e assinatura desenhada quando existe; uma assinatura ilegível não impede o PDF; o renderer lê a prova por `DeliveryProofService.findForPrint` (só empresa activa); `DeliveryProofTest` 26/26 verde.
- 2026-11-28 · EN-05 (gate) · diff-guard corrigido: `DeliveryGuideDocumentRenderer` com construtor único (sem `@Autowired`) e fábrica `withoutDeliveryProof`; limites da assinatura em `int` em vez de `float`; `DeliveryProofTest` 26/26 e `DeliveryGuidesPrintServiceTest` 2/2 verdes.
- 2026-11-28 · EN-06 · `SiteReturnService.register` regista a devolução na obra só de entregas `DELIVERED` (motivo obrigatório ≤255, 0 ≤ devolvida ≤ linha, linhas da própria guia sem repetir, pelo menos uma > 0, só guarda as > 0), nasce `PENDING_RECEIPT` em `site_returns`/`site_return_lines` (V168), uma devolução activa por guia; `cancel` só gestão, com motivo, só a caminho do armazém; auditorias `SITE_RETURN_REGISTER`/`SITE_RETURN_CANCEL`; serviço sem dependência do inventário; `SiteReturnTest` 24/24 verde.
- 2026-11-28 · EN-07 · `SiteReturnReceiptService.receive` (só gestão) recebe no armazém uma devolução a caminho: movimento `RETURN` por linha no armazém da guia com lote/série da linha, passa a `RECEIVED` com quem/quando (V169), auditoria `SITE_RETURN_RECEIVE`; receber duas vezes ou devolução cancelada/de outra empresa recusado; bloqueio da guia partilhado com o cancelamento (`SiteReturnService.lockPending`); `SiteReturnReceiptTest` 9/9 e `SiteReturnTest` 24/24 verdes.
- 2026-11-28 · EN-08 · `SiteReturnCreditNoteProposer` (chamado por `SiteReturnReceiptService.receive` depois de repor o stock) cria, se a guia está faturada, a nota de crédito RETURN pendente sobre a fatura da guia com as quantidades devolvidas ao preço da linha da fatura (mesmo produto/lote/série), motivo "Devolução na obra — Guia {número}" e `stockAlreadyReturned = true` (V170); aprovar essa nota não mexe no stock, as normais continuam a devolver; regra das notas que a recuse → recepção válida, motivo guardado em `site_returns.credit_note_issue` e aviso da operação (`createWithStockAlreadyReturned` com `noRollbackFor`, numeração só depois das regras); `SiteReturnTest` 33/33, `SiteReturnReceiptTest` 9/9 e `CreditNoteServiceTest` 8/8 verdes.
- 2026-11-28 · EN-09 · `DeliveryGuideBillingService.bill` fatura por linha o entregue menos o devolvido já recebido no armazém (`SiteReturnService.receivedReturnedByGuideLine`, só a devolução `RECEIVED`); linhas a zero ficam de fora e, se tudo foi devolvido, a faturação é recusada ("não há nada a faturar"); `SiteReturnTest` 38/38, `DeliveryGuideBillingHarnessTest` 4/4 e `SiteReturnReceiptTest` 9/9 verdes.
- 2026-11-28 · EN-10 · `DeliveryScheduleController` em `/api/comercial/delivery-guides` (área da gestão no `ApiRolePolicy`): `GET /agenda` (dia por omissão amanhã, camião), `POST /{id}/schedule`, `/{id}/not-delivered`, `/{id}/deliver`, `GET /{id}/proof` (204 sem prova), `GET`/`POST /{id}/site-returns`, `POST /site-returns/{id}/receive` e `/cancel` (`CancelSiteReturnRequest`), `GET /site-returns/credit-note-issues` (sino da gestão); leituras em `SiteReturnQueryService`, sempre na empresa activa; `DeliveryScheduleHttpIntegrationTest` 1/1 (fluxo completo, EMPLOYEE 403, outra empresa recusada, stock só volta na recepção) e `ApiRolePolicyEndpointCoverageHarnessTest` verdes.
- 2026-11-28 · EN-UI-01 · Comercial › Guias de remessa ganha o menu "Entrega" (`DeliveryScheduleActions`): Agendar entrega (`ScheduleDeliveryForm`: dia, amanhã por omissão, Manhã/Tarde, só camiões operacionais da frota via `ComercialPanel` → `setVehicles`), Registar entrega (`ConfirmDeliveryForm`: nome obrigatório 2–120 no campo com `FieldValidationException`, documento ≤40, quadro de assinatura `SignaturePad` exportado em PNG ou imagem escolhida, foto opcional ≤2 MB) e Não entregue (motivo obrigatório); cliente HTTP com `/schedule`, `/not-delivered`, `/deliver`; guardas da guia avulsa passaram para `StandaloneDeliveryGuideDialog` para o painel ficar ≤250 linhas; `DeliveryAgendaUiHarnessTest` 6/6, `DesktopThinContextTest` e harness do painel verdes.
- 2026-11-28 · EN-UI-02 · menu "Entrega" das Guias de remessa ganha Devolução na obra (`SiteReturnForm`: motivo obrigatório ≤255 no campo, quantidade devolvida por linha de 0 até à entregue, só segue o que é > 0, pelo menos uma linha) e, só para a gestão (`SignedInUser.isManagerOrAdmin`), Receber devolução (escolhe a devolução a caminho, confirma as quantidades, mostra a nota de crédito proposta ou o aviso `creditNoteIssue`); acções em `SiteReturnActions`, cliente com `GET`/`POST /{id}/site-returns` e `/site-returns/{id}/receive`; `DeliveryAgendaUiHarnessTest` 10/10 e `DesktopThinContextTest` verdes.
- 2026-11-28 · EN-UI-03 · Comercial › Guias passa a ter dois sub-separadores (`DeliveryGuidesTabs`): "Guias de remessa" e "Agenda de Entregas" (`DeliveryAgendaPanel`, carrega ao ser mostrado): dia (amanhã por omissão), camião (todos ou um da frota, mantém a escolha ao recarregar), linhas por camião com Manhã antes de Tarde (período, camião, guia, cliente, morada, contacto, estado, motivo), estado pelo `TableCellRenderers.status()`/`StatusTone` (Agendada azul, Entregue verde, Não entregue vermelho, Por agendar amarelo), resumo "N entregas · Manhã x · Tarde y"; "Abrir guia" (ou duplo clique) selecciona a guia na lista via `TableRowLocator` (limpa filtros e vai à página pela `ClientTablePagination.reveal`); cliente `GET /agenda?day=&vehicleId=`; não coube como separador de topo (barra do Comercial a 1211/1270 px); `DeliveryAgendaUiHarnessTest` 15/15 e `DesktopThinContextTest` verdes.
