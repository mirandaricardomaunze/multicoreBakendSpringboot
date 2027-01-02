package mz.multicore.erp.modules.printing;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.model.SalesChannel;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.documents.dto.DocumentColumnsDTO;
import mz.multicore.erp.modules.pos.model.PaymentEntry;
import mz.multicore.erp.modules.pos.model.PaymentMethod;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** POS receipt on thermal paper: readable lines, one VAT line, paid then change, page as long as its content. */
class ReceiptReadabilityTest {

    private static final DocumentColumnsDTO QTY_AND_PRICE =
            new DocumentColumnsDTO(false, false, false, false, true, false, false, false, true, true, true, null);

    @Test
    void lineShowsQuantityPriceAndVatOnOneLine() {
        assertThat(ReceiptTexts.lineSummary(line("Arroz", "2", "116.00", "0.16"), QTY_AND_PRICE)).isEqualTo("2 x 116,00 + IVA 16%");
        assertThat(ReceiptTexts.lineSummary(line("Pão", "1", "10.00", "0"), QTY_AND_PRICE)).isEqualTo("1 x 10,00 · Isento de IVA");
    }

    @Test
    void cashWithChangeShowsAmountHandedOver() {
        assertThat(ReceiptTexts.paymentLine(payment(PaymentMethod.CASH, "385.12", "500.00", "114.88")))
                .isEqualTo("Entregue (Numerário): " + MoneyFormat.format(new BigDecimal("500.00")));
        assertThat(ReceiptTexts.paymentLine(payment(PaymentMethod.CARD, "385.12", null, "0")))
                .isEqualTo("Cartão: " + MoneyFormat.format(new BigDecimal("385.12")));
    }

    @Test
    void receiptFitsItsContentOnOnePage() throws Exception {
        byte[] pdf = new ReceiptDocumentRenderer(null).renderDocument(sale(), QTY_AND_PRICE,
                List.of(payment(PaymentMethod.CASH, "385.12", "500.00", "114.88")), null);
        PdfReader reader = new PdfReader(pdf);
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        float height = reader.getPageSize(1).getHeight();
        int pages = reader.getNumberOfPages();
        reader.close();

        assertThat(pages).isEqualTo(1);
        assertThat(height).as("no A4-length strip of blank paper").isLessThan(700f);
        assertThat(text).contains("2 x 116,00 + IVA 16%", "Troco", "Obrigado pela sua preferência!");
        assertThat(text).as("a single VAT line for a single rate").doesNotContain("IVA: ");
    }

    @Test
    void longReceiptStillOnOneStrip() throws Exception {
        Invoice sale = sale();
        for (int i = 0; i < 60; i++) sale.getLines().add(line("Artigo " + i, "1", "10.00", "0.16"));
        PdfReader reader = new PdfReader(new ReceiptDocumentRenderer(null).renderDocument(sale, QTY_AND_PRICE, List.of(), null));
        int pages = reader.getNumberOfPages();
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        reader.close();
        assertThat(pages).isEqualTo(1);
        assertThat(text).contains("Artigo 59", "TOTAL");
    }

    private static Invoice sale() {
        Company company = new Company();
        company.setName("Loja Teste");
        company.setTaxId("400999001");
        Invoice invoice = new Invoice();
        invoice.setCompany(company);
        invoice.setInvoiceNumber("FT-2027/1");
        invoice.setCreatedAt(LocalDateTime.of(2027, 1, 2, 10, 22));
        invoice.setSalesChannel(SalesChannel.POS);
        invoice.setLines(new ArrayList<>(List.of(line("TESTE Artigo", "2", "116.00", "0.16"), line("TESTE Arroz 1kg", "1", "100.00", "0.16"))));
        invoice.setTotalBeforeTax(new BigDecimal("332.00"));
        invoice.setTaxAmount(new BigDecimal("53.12"));
        invoice.setTotalAmount(new BigDecimal("385.12"));
        return invoice;
    }

    private static InvoiceLine line(String name, String qty, String price, String rate) {
        Product product = new Product();
        product.setName(name);
        InvoiceLine line = new InvoiceLine();
        line.setProduct(product);
        line.setQuantity(new BigDecimal(qty));
        line.setUnitPrice(new BigDecimal(price));
        line.setTaxRate(new BigDecimal(rate));
        line.setDiscountPercentage(BigDecimal.ZERO);
        line.setLineTotal(new BigDecimal(qty).multiply(new BigDecimal(price)).multiply(BigDecimal.ONE.add(new BigDecimal(rate))).setScale(2, java.math.RoundingMode.HALF_UP));
        return line;
    }

    private static PaymentEntry payment(PaymentMethod method, String amount, String tendered, String change) {
        PaymentEntry entry = new PaymentEntry();
        entry.setMethod(method);
        entry.setAmount(new BigDecimal(amount));
        entry.setTenderedAmount(tendered == null ? null : new BigDecimal(tendered));
        entry.setChangeGiven(new BigDecimal(change));
        return entry;
    }
}
