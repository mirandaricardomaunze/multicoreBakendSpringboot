# Exportação Fiscal de Vendas (SAF-T) — Harness

> Cenários de validação. Spec em [FISCAL_SAFT_EXPORT_SPEC.md](FISCAL_SAFT_EXPORT_SPEC.md).
> SF-01..SF-1x são **automáticos** (`FiscalSalesExportServiceTest`); SF-50+ são **manuais**.

**Última actualização:** 2026-12-26

---

## Automáticos (`mvn test`)

| Id | Cenário | Espera-se |
|----|---------|-----------|
| SF-01 | Export sem faturas no período | XML bem-formado, `NumberOfEntries=0`, totais a 0 |
| SF-02 | Export com 2 faturas APPROVED | `numberOfInvoices=2`; XML contém os 2 `InvoiceNo` |
| SF-03 | Fatura fora do período (data anterior a `from`) | Não aparece no XML |
| SF-04 | Fatura `DRAFT`/`PENDING_APPROVAL` no período | **Excluída** (não é documento emitido) |
| SF-05 | Fatura `CANCELLED` no período | **Incluída** com `<InvoiceStatus>A</InvoiceStatus>` (anulada) |
| SF-06 | `CANCELLED` não conta para `TotalCredit` | `totalNet` ignora a anulada |
| SF-07 | Header | Contém `CompanyName`, `TaxRegistrationNumber` (NUIT), `CurrencyCode>MZN` |
| SF-08 | Cliente com `&`/`<` no nome | Escapado (`&amp;`/`&lt;`); XML continua a fazer parse |
| SF-09 | `MasterFiles` | Lista clientes distintos do período e taxas distintas usadas |
| SF-10 | Totais conferíveis | `totalNet+totalTax == totalGross`; batem com soma das linhas |
| SF-11 | XML faz parse | `DocumentBuilder.parse(xml)` sem excepção |
| SF-12 | Sem permissão (EMPLOYEE) | `BusinessRuleException` |
| SF-13 | Empresa diferente da activa | `BusinessRuleException` (guarda multi-tenant) |
| SF-14 | Determinismo | Duas chamadas com a mesma entrada → XML idêntico |
| SF-15 | Fatura emitida às 23:59:59,5 do último dia | **Incluída** (o dia final conta inteiro) |
| SF-16 | Nome com caracteres de controlo colados (0x01, 0x0B) | Removidos; o XML continua a fazer parse |
| SF-17 | Mês real via HTTP (`SaftExportHttpScenarioTest`): cliente com NUIT, Consumidor Final, IVA 16% e isento, recibo, NC, fatura anulada | Totais, clientes e taxas do XML batem com as faturas da API; anulada fora de `TotalCredit`; NC aprovada em `TotalDebit`; recibo em `Payments`; linhas somam o `NetTotal`; isento com motivo; Consumidor Final sem NUIT; sem clientes de outra empresa |
| SF-18 | Linha 3 × 100 com 10% de desconto a 16% (`SaftDocumentsExportTest`) | `CreditAmount=270.00` (sem IVA), `TaxCode=NOR`; igual ao `NetTotal` |
| SF-19 | NC aprovada | `InvoiceType=NC`, `DebitAmount` sem IVA, `Reference` = fatura, `Reason` em português; conta em `TotalDebit` |
| SF-20 | ND aprovada | `InvoiceType=ND`, `CreditAmount`; conta em `TotalCredit`; DTO = FT + ND − NC |
| SF-21 | NC pendente / rejeitada | Pendente fora do ficheiro; rejeitada com `InvoiceStatus=A`, fora dos totais |
| SF-22 | Recibos (um anulado) | `Payments` com os dois; anulado `A` e fora de `TotalCredit`; numerário = `NU`; `OriginatingON` = fatura |
| SF-23 | Linha isenta e linha a taxa zero | `ISE` com `TaxExemptionReason` = base legal; `ZER`; duas entradas na tabela de taxas |
| SF-24 | `FT-2026/10` e `FT-2026/2` | `FT-2026/2` primeiro (ordem natural) |
| SF-25 | Produto sem stock (serviço) | `<Product>` com `ProductType=S`, código e descrição |
| SF-26 | Fatura ao Consumidor Final | `TaxRegistrationNumber` vazio (não `000000000`) |

---

## Manuais

| Id | Passo | Espera-se |
|----|-------|-----------|
| SF-50 | UI: `FiscalPanel` → "Exportar SAF-T (Vendas)" → período do mês → gravar | Ficheiro `.xml` criado; abre em editor/navegador sem erros |
| SF-51 | Validar contra a **XSD oficial da AT-MZ** vigente | Lista de divergências de nomes/cardinalidade a fechar antes de submissão certificada |
| SF-52 | Conferir totais do XML com o **Apuramento IVA** do mesmo mês (`/api/fiscal/iva-summary`) | Base e IVA das vendas coincidem |

---

## Critério de aceitação

- SF-01..SF-26 verdes em `mvn test`.
- SF-50/SF-52 executados uma vez com dados reais.
- SF-51 documentado: a **certificação** contra a XSD oficial é trabalho explícito e separado; este
  harness garante a estrutura e a integridade dos dados, não a conformidade legal certificada.
</content>
