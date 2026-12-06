# Harness — Agenda de entregas, prova de entrega e devolução na obra

> Cenários que provam [ENTREGAS_AGENDA_PROVA_SPEC.md](ENTREGAS_AGENDA_PROVA_SPEC.md).
> Um ID por regra verificável; o goal só marca um critério quando o teste da linha está verde.

**Última actualização:** 2026-11-28 (EN-01 a EN-10 e EN-UI-01 a EN-UI-03 verdes: `DeliveryAgendaUiHarnessTest` (`enUi01_*`, `enUi02_*`, `enUi03_*`), `DeliveryScheduleRulesTest`, `DeliveryAgendaQueryHarnessTest`, `DeliveryProofTest`, `SiteReturnTest`, `SiteReturnReceiptTest`, `DeliveryScheduleHttpIntegrationTest`, migrações V165 a V170; a Agenda de Entregas é sub-separador de Comercial › Guias porque a barra principal não tem largura para mais um separador)

| ID | Garantia | Teste |
|---|---|---|
| EN-01 | Só guia `APPROVED` se agenda; dia não anterior a hoje; período `MORNING`/`AFTERNOON`; viatura activa da mesma empresa; reagendar até `DELIVERED`; estados `UNSCHEDULED`→`SCHEDULED`→`DELIVERED`/`NOT_DELIVERED` (§3.1) | `DeliveryScheduleRulesTest` (`en01_*`) · `MigrationPostgresDialectHarnessTest` · `PostgresSchemaParityHarnessTest` |
| EN-02 | "Não entregue" exige motivo; reagendar volta a `SCHEDULED`; agendar não mexe no stock (§3.1) | `DeliveryScheduleRulesTest` (`en02_*`) · `MigrationPostgresDialectHarnessTest` |
| EN-03 | Agenda do dia por camião e período, só entregas agendadas da empresa activa, filtros dia (amanhã por omissão)/camião; morada e contacto da encomenda ou do cliente (§3.1) | `DeliveryScheduleRulesTest` (`en03_*`) · `DeliveryAgendaQueryHarnessTest` (`en03_*`) |
| EN-04 | Entregue exige nome de quem recebeu; documento, assinatura e foto opcionais e validados pelo `ImagePayloadValidator`; quem/quando registados; prova imutável; auditoria `DELIVERY_CONFIRM` (§3.2) | `DeliveryProofTest` (`en04_*`) · `MigrationPostgresDialectHarnessTest` |
| EN-05 | PDF da guia mostra nome, data/hora e assinatura quando existe (§3.2) | `DeliveryProofTest` (`en05_*`) · `DeliveryGuidesPrintServiceTest` |
| EN-06 | Devolução só em entrega `DELIVERED`; 0 ≤ devolvida ≤ linha; motivo obrigatório; nasce `PENDING_RECEIPT` sem mexer no stock; uma devolução activa por guia; cancelar só gestão, com motivo, sem stock (§3.3) | `SiteReturnTest` (`en06_*`) · `MigrationPostgresDialectHarnessTest` |
| EN-07 | Receber no armazém: só gestão, movimento `RETURN` no armazém da guia com lote, `RECEIVED`, auditoria; receber duas vezes recusado (§3.3) | `SiteReturnReceiptTest` (`en07_*`) · `MigrationPostgresDialectHarnessTest` |
| EN-08 | Guia faturada: recepção cria nota de crédito pendente ao preço da fatura com `stockAlreadyReturned`; aprová-la não mexe no stock; notas normais continuam a devolver stock; falha das regras da nota → aviso guardado na devolução (`creditNoteIssue`, sino) e recepção válida, sem gastar número (§3.3) | `SiteReturnTest` (`en08_*`) · `CreditNoteServiceTest` · `MigrationPostgresDialectHarnessTest` |
| EN-09 | Guia por faturar: a fatura da guia leva entregue − devolvido recebido por linha; linhas a zero ficam de fora; devolução a caminho não conta; tudo devolvido → recusa (§3.3) | `SiteReturnTest` (`en09_*`) · `DeliveryGuideBillingHarnessTest` |
| EN-10 | Endpoints de agenda, entrega, não entrega, prova, devolução (registar, listar, cancelar), recepção e avisos de nota de crédito (sino); perfis da §3.4 (área da gestão, EMPLOYEE 403); empresa activa; rotas classificadas (§3.4) | `DeliveryScheduleHttpIntegrationTest` (`en10_*`) · `ApiRolePolicyEndpointCoverageHarnessTest` |
| EN-UI-01 | Guias de remessa: acções Agendar, Registar entrega (nome obrigatório no campo, quadro de assinatura, foto), Não entregue (§3.5) | `DeliveryAgendaUiHarnessTest` (`enUi01_*`) · `DesktopThinContextTest` |
| EN-UI-02 | Acções Devolução na obra (motivo obrigatório no campo, 0 ≤ devolvida ≤ entregue, só linhas > 0) e Receber devolução (só gestão; nota proposta ou aviso `creditNoteIssue`) (§3.5) | `DeliveryAgendaUiHarnessTest` (`enUi02_*`) · `DesktopThinContextTest` |
| EN-UI-03 | Separador Agenda de Entregas (sub-separador de Comercial › Guias): dia (amanhã por omissão), camião, períodos, estado com `StatusTone`, abrir a guia na lista mesmo filtrada ou noutra página (§3.5) | `DeliveryAgendaUiHarnessTest` (`enUi03_*`) · `DesktopThinContextTest` · `TabStripFitsTest` |
