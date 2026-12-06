---
id: GOAL-019
title: "Todos os documentos que o cliente recebe saem com a cor e o logótipo da empresa"
status: DONE
priority: MEDIUM
spec: docs/MODELOS_DOCUMENTO_SPEC.md
harness: docs/MODELOS_DOCUMENTO_HARNESS.md
verify: ["DocumentTemplateCommercialDocumentsTest", "DocumentTemplateRenderingTest", "DocumentTemplateFiscalElementsTest", "PrintableTextHarnessTest", "DeliveryGuidesPrintServiceTest", "AccountStatementHarnessTest", "CreditRiskHarnessTest", "CustomerStatementPrintServiceDecompositionHarnessTest", "DebtCollectionNoticePrintServiceDecompositionHarnessTest", "DeliveryProofTest", "GuideRemittancePrintServiceDecompositionHarnessTest"]
blockedBy: []
---

# Objectivo

O modelo de documento (cor, posição do logótipo, notas e contas bancárias) deixa de valer só para as
faturas: encomendas, cotações, extractos, cartas de cobrança, guias de remessa, talões LV e fichas de
encomenda passam a sair com o mesmo aspecto. Regras em `docs/MODELOS_DOCUMENTO_SPEC.md` §3.5.

## Critérios de aceitação

- [x] DT-07 — encomenda e cotação A4 com cabeçalho e fecho do modelo — `DocumentTemplateCommercialDocumentsTest`
- [x] DT-08 — extracto do cliente e carta de cobrança com cabeçalho e fecho — `DocumentTemplateCommercialDocumentsTest`
- [x] DT-09 — guias de remessa, talão LV e ficha de encomenda com cabeçalho — `DocumentTemplateCommercialDocumentsTest`
- [x] DT-10 — sem modelo saem como antes; texto igual entre modelos — `DocumentTemplateCommercialDocumentsTest`

## Fora de âmbito

- Relatórios internos e mapas oficiais/fiscais; ecrã de configuração (já existe); talões térmicos.

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
- 2026-11-29 · DT-07 · encomenda e cotação A4 com cabeçalho do modelo (`CommercialA4Header`, partilhado com a fatura) e fecho com notas e contas bancárias (`DocumentTemplateBlocks.addA4Closing`); `DocumentTemplateCommercialDocumentsTest` 3/3 verde
- 2026-11-29 · DT-08 · extracto do cliente e carta de cobrança com cabeçalho do modelo (`CompanyHeaderRenderer` com modelo) e fecho; `CustomerStatementPrintService`/`DebtCollectionNoticePrintService` recebem o `DocumentConfigService`; na carta as contas do modelo substituem as de origem; `DocumentTemplateCommercialDocumentsTest` 5/5 verde
- 2026-11-29 · DT-09 · guias de remessa (encomenda e fatura), talão LV e ficha de encomenda com o cabeçalho do modelo (`CompanyHeaderRenderer` com modelo), sem fecho; `MaterialPickupPrintService`/`CustomOrderSheetPrintService` recebem o `DocumentConfigService`; `DocumentTemplateCommercialDocumentsTest` 9/9 verde
- 2026-11-29 · DT-10 · sem modelo gravado (`DocumentTemplateDTO.defaults()`) os oito documentos da §3.5 saem sem cor de destaque, notas nem bloco bancário do modelo e a carta de cobrança mantém as contas de origem; o texto de cada documento é igual com e sem modelo; `DocumentTemplateCommercialDocumentsTest` 12/12 verde
- 2026-11-29 · gate · `GuideRemittanceDocumentRenderer` voltou ao limite de 235 linhas (compactado sem mudar comportamento); `GuideRemittancePrintServiceDecompositionHarnessTest` e `DocumentTemplateCommercialDocumentsTest` 12/12 verdes
