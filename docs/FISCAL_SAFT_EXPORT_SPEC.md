# Exportação Fiscal de Vendas (SAF-T) — Especificação

> Fonte de verdade sobre a **exportação fiscal de documentos de venda** para auditoria/AT.
> Lê este ficheiro antes de mexer em `modules/fiscal/` na parte de exportação. Harness em
> [FISCAL_SAFT_EXPORT_HARNESS.md](FISCAL_SAFT_EXPORT_HARNESS.md).

**Última actualização:** 2026-12-26

---

## 1. Problema

O sistema já calcula o **apuramento de IVA mensal** (`FiscalSummaryService.computeMonth`) mas
**não exporta um ficheiro estruturado de auditoria** dos documentos de venda. Um auditor da
Autoridade Tributária (ou um contabilista) precisa de um ficheiro processável por máquina, por
período, com: cabeçalho da empresa, clientes, tabela de taxas e cada fatura com as suas linhas e
totais. Hoje isso só existe em PDF/écran.

---

## 2. Decisão e âmbito honesto

Cria-se um `FiscalSalesExportService` que produz um **ficheiro XML alinhado com a estrutura
SAF-T** (`Header` / `MasterFiles` / `SourceDocuments` → `SalesInvoices`).

> ⚠️ **Limite declarado:** este export segue a *estrutura* SAF-T mas **não é certificado**. Antes
> de submissão oficial à AT-MZ tem de ser **validado contra a XSD oficial** vigente (nomes de
> elementos, cardinalidades e regras de assinatura podem diferir). É a fundação dos dados, não um
> ficheiro certificado. Esta honestidade está aqui de propósito — não inventar conformidade.

O que entrega já hoje, real e testável:
- Um XML determinístico e bem-formado, com escaping XML correcto.
- Dados reais das faturas existentes (sem campos fabricados).
- Totais conferíveis (nº de documentos, base, IVA, total) que **batem** com a soma das linhas.

---

## 3. `FiscalSalesExportService.exportSales(companyId, from, to)`

- **Permissão:** `MANAGER/ADMIN` (`PermissionGuard.requireManagerOrAdmin`).
- **Multi-tenant:** `CurrentUserContext.requireCompany(companyId)`.
- **Período:** `[from, to]` por data inclusiva; o dia final conta inteiro (limite exclusivo no início do dia seguinte).
  Data de cada documento: fatura `createdAt`, notas `issueDate`, recibo `receiptDate`.
- **Documentos incluídos** (`SaftDocumentCollector`, 2026-12-26):
  - **Faturas (FT)** emitidas: `APPROVED`, `PAID`, `PARTIALLY_PAID` e `CANCELLED` (anulada, estado `A`). Excluídas:
    `DRAFT`, `PENDING_APPROVAL`, `PENDING_DISCOUNT_APPROVAL`, `REJECTED` e o saldo inicial (série SI).
  - **Notas de crédito (NC) e de débito (ND)**: `APPROVED` (estado `N`); `CANCELLED` e `REJECTED` saem com estado `A`
    — já têm número, e a série não pode ter buracos — e não contam para nenhum total. `DRAFT`/`PENDING_APPROVAL`
    ainda não são documentos emitidos.
  - **Recibos (RC)**: todos; o anulado sai com estado `A` e não conta.
- **Devolve** `FiscalSalesExportDTO(xml, numberOfInvoices, totalNet, totalTax, totalGross, numberOfCreditNotes,
  numberOfDebitNotes, numberOfReceipts)`. Os totais são a **venda líquida** do período: FT + ND − NC, sem anulados.

### 3.1 Estrutura do XML

Segue a estrutura do SAF-T usada pela AT de Portugal (base do SAF-T (MZ) em preparação). Não há XSD moçambicana
publicada: a ATM entrega os requisitos aos produtores de software certificado (ver §2).

```
<AuditFile>
  <Header> CompanyName, TaxRegistrationNumber (NUIT), FiscalYear, StartDate, EndDate, CurrencyCode=MZN,
           DateCreated, ProductID </Header>
  <MasterFiles>
    <Customer>*      CustomerID, CompanyName, TaxRegistrationNumber (vazio no Consumidor Final)
    <Product>*       ProductType (P | S = sem stock), ProductCode, ProductDescription, ProductNumberCode
    <TaxTableEntry>* TaxType=IVA, TaxCountryRegion=MZ, TaxCode, Description, TaxPercentage
  </MasterFiles>
  <SourceDocuments>
    <SalesInvoices>
      NumberOfEntries (FT+ND+NC), TotalDebit (NC), TotalCredit (FT+ND)
      <Invoice>* InvoiceNo, InvoiceDate, InvoiceType (FT|ND|NC), InvoiceStatus (N|A), CustomerID
        <Line>* LineNumber, ProductCode, ProductDescription, Quantity, UnitPrice,
                References{Reference, Reason} (só NC/ND: a fatura corrigida e o motivo),
                CreditAmount (FT/ND) | DebitAmount (NC), Tax{TaxType, TaxCountryRegion, TaxCode, TaxPercentage},
                TaxExemptionReason (só linhas a 0%)
        <DocumentTotals> TaxPayable, NetTotal, GrossTotal
    </SalesInvoices>
    <Payments>
      NumberOfEntries, TotalDebit=0, TotalCredit (recibos não anulados)
      <Payment>* PaymentRefNo, TransactionDate, PaymentType=RC, PaymentStatus (N|A),
                 PaymentMethod{PaymentMechanism (NU numerário, TB transferência, CC cartão, CH cheque, OU outro),
                 PaymentAmount, PaymentDate}, CustomerID,
                 Line{LineNumber, SourceDocumentID{OriginatingON, InvoiceDate}, CreditAmount}, DocumentTotals{GrossTotal}
    </Payments>
  </SourceDocuments>
</AuditFile>
```

### 3.2 Regras de valores
- Dinheiro a **2 casas decimais**, separador `.`; `CurrencyCode` fixo `MZN`.
- Totais do documento vêm do documento gravado (`totalBeforeTax/taxAmount/totalAmount`); não se recalculam.
- **Valor da linha sem IVA**, depois do desconto da linha, pelo mesmo `LineCalculator` que fez o documento; as
  linhas somam o `NetTotal`. Na ND, o valor da linha é o `amount` (quantidade 1).
- **Classes de IVA (`TaxCode`):** `NOR` taxa normal, `RED` taxa reduzida, `ZER` taxa zero (produto com taxa do tipo
  `IVA_ZERO`, ex. exportação), `ISE` isento (qualquer outra linha a 0%). Taxa zero e isento são entradas separadas.
- **Motivo de isenção:** cada linha a 0% leva `TaxExemptionReason` com a base legal congelada na linha
  (`InvoiceLine.effectiveExemptionReason`); na NC vem da linha de fatura que corrige. Sem base legal, sai vazio.
- **Consumidor Final:** sem NUIT no ficheiro; o `000000000` guardado é um marcador, não um número fiscal.
- **Ordem:** por número, em ordem natural (`FT-2026/2` antes de `FT-2026/10`).

---

## 4. Regras / invariantes

1. **Sem dados fabricados.** Só sai o que existe nas entidades; campos ausentes saem vazios, não inventados.
2. **Bem-formado e escapado.** `& < > " '` escapados e caracteres de controlo proibidos removidos.
3. **Determinístico.** Mesma entrada → mesmo XML.
4. **Totais conferíveis.** Contagens e totais do DTO batem com o XML; as linhas batem com o `NetTotal`.
5. **Não recalcular impostos.** Reutiliza os valores gravados dos documentos.

---

## 5. Exposição

- **API:** `GET /api/fiscal/saft?companyId&from&to` → `application/xml` (corpo = XML).
- **UI:** botão "Exportar SAF-T (Vendas)" no `FiscalPanel` → escolhe período + grava ficheiro
  `saft_vendas_<de>_<ate>.xml` via `JFileChooser`.

---

## 6. Mapa de ficheiros

| Quero… | Ficheiro |
|--------|----------|
| Gerar a exportação | `modules/fiscal/service/FiscalSalesExportService.java` |
| Documentos do período | `modules/fiscal/service/SaftDocumentCollector.java` |
| Secções do XML | `FiscalSalesXmlBuilder` (cabeçalho), `SaftMasterFilesWriter`, `SaftSalesDocumentsWriter`, `SaftPaymentsWriter` |
| Linha, classe de IVA, ordem | `SaftLine`, `SaftTaxCode`, `SaftDocumentOrder` |
| Resultado (XML + totais) | `modules/fiscal/dto/FiscalSalesExportDTO.java` |
| Endpoint REST | `modules/fiscal/controller/FiscalController.java` |
| Botão na UI | `gui/FiscalPanel.java` |
| Cenários de validação | [FISCAL_SAFT_EXPORT_HARNESS.md](FISCAL_SAFT_EXPORT_HARNESS.md) |
| Apuramento IVA (relacionado) | `modules/fiscal/service/FiscalSummaryService.java` |
</content>
