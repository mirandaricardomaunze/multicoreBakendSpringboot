# Diálogos de recebimento — Especificação e harness

**Última actualização:** 2026-12-06

## Problema

O responsável achou o "Receber Pagamento" das Contas Correntes amador e sem DRY. A revisão confirmou:

- o método aparecia como código do servidor ("CASH");
- o resumo era uma linha de HTML com negritos e valores formatados à mão;
- havia quatro listas de métodos de pagamento: "CASH" neste diálogo, "Numerário" no recibo e nos adiantamentos,
  "Dinheiro" nas tabelas e no filtro dos recibos;
- o recebimento da fatura em dívida e o recibo montavam cada um o seu formulário, com campos, ordem e palavras
  diferentes, e o primeiro validava só depois de o diálogo fechar;
- a tradução dos estados existia duas vezes (`UiStatusLabels` e `UiFormComponentStyler`), uma delas morta.

## Regras

| Id | Regra |
|----|-------|
| PG-01 | Um só catálogo de métodos (`PaymentMethods`): código do servidor e palavra para pessoas. "CASH" lê-se "Numerário" em todas as tabelas, filtros e diálogos. Fora do catálogo ninguém escreve os códigos, excepto o POS (desenho e crédito de loja próprios) e a facturação da plataforma (outros códigos). |
| PG-02 | Os diálogos de recebimento usam o `PaymentForm`: resumo do documento num cartão (rótulo sobre valor) e os campos Método, Conta de tesouraria, Valor a receber e, quando o servidor a aceita, Referência. |
| PG-03 | A conta segue o método: numerário vai para uma conta de caixa, o resto para o banco. Cada conta mostra o saldo. |
| PG-04 | O valor é validado no próprio campo com o diálogo aberto; o pedido corre fora da interface e, se falhar, o diálogo fica aberto com o erro (`setOnSaveAsync`). |
| PG-05 | Os estados têm uma só tradução (`UiStatusLabels.humanStatus`); `UiFormComponentStyler` delega nela. |
| PG-06 | Carteiras móveis (2026-12-20): o recebimento de uma factura e o filtro de recibos oferecem M-Pesa e e-Mola; o pagamento posterior de uma venda a crédito também. Sem operador ligado, a referência do SMS do cliente é obrigatória em M-Pesa e e-Mola onde o diálogo tem o campo Referência (a regra PP-05 do POS); nos outros métodos continua opcional. |

## Harness

`PaymentsDryHarnessTest`: `pg01_oneWordPerMethodEverywhere`, `pg01_noHandWrittenPaymentCodesOutsideTheCatalogue`,
`pg02_paymentDialogsShareTheForm`, `pg03_accountFollowsTheMethodAndAmountIsCheckedOnTheField`,
`pg04_receiptsOfferBothMobileWallets`, `pg05_creditSaleCanBePaidByMobileWalletWithReference`.
`TableStatusPtMzHarnessTest` passa a esperar "Numerário" para CASH.
