# SPEC — Descontos: nunca negativos, uma só regra

Status: **canonical** · Decisão do responsável de 2026-12-28 ("nos descontos não pode aceitar negativo, em qualquer
lugar").

## Regra

1. Um desconto é uma percentagem **de 0 a 100%**. Um desconto negativo aumentaria o preço; por isso nunca é aceite.
2. A regra vive num só sítio: `DiscountPercent` (`contracts`, pacote `architecture.pricing`), usado pelo servidor e
   pelo desktop. Na web, `lib/discount.ts`. Nenhum outro código repete a verificação do intervalo.
3. **Servidor:** toda a linha com desconto (cotação nova e alterada, encomenda, factura, venda no POS) recusa um
   desconto fora do intervalo com "O desconto deve estar entre 0 e 100%." O POS deixa de ignorar em silêncio um
   desconto negativo.
4. **Ecrã (web e desktop):** os campos de desconto não deixam escrever o sinal menos nem letras. Campos abrangidos:
   desconto das linhas de cotação, encomenda e factura, desconto de linha no POS (F5), desconto das promoções e
   remarcação de validades.
5. Regras próprias de cada ecrã continuam por cima desta: a promoção pede mais de 0%, a remarcação de validades
   entre 1 e 90%, o desconto do caixa acima de 10% pede o PIN de um gerente.

## Harness

| ID | Garantia | Teste |
|---|---|---|
| DSC-01 | Intervalo 0–100%, vazio vale 0, fora do intervalo é recusado com a mensagem da regra | `DiscountPercentTest` |
| DSC-02 | Nenhuma verificação de intervalo de desconto repetida fora de `DiscountPercent` (servidor e desktop) | `DiscountRuleHarnessTest` |
| DSC-03 | Cotação nova, encomenda, factura e POS recusam desconto negativo | `DiscountRuleHarnessTest` |
| DSC-04 | Desktop: o campo de desconto não aceita o sinal menos nem letras e recusa mais de 100% | `DiscountFieldTest` |
| DSC-05 | Desktop: todos os campos de desconto usam `DiscountField` | `DiscountFieldTest` |
| DSC-UI-01 | Web: todos os campos de desconto passam por `discountInput` de `lib/discount.ts` | `web/scripts/harness/rules.mjs` |
