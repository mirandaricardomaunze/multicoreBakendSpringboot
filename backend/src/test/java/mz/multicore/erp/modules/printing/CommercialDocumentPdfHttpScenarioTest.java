package mz.multicore.erp.modules.printing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The commercial documents as the customer receives them, generated through the print endpoints from documents issued
 * through the API: a 60-line invoice that spills onto several pages, its thermal copy, the delivery guide, a cancelled
 * invoice, a credit note and a debit note on it, the receipt (and its cancellation) and a quotation. The PDF text is
 * extracted and compared with the values the API reports.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pdf-scenario;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommercialDocumentPdfHttpScenarioTest {

    private static final String LONG_NAME = "Argamassa de reparação estrutural com fibras, cimento e aditivo hidrófugo";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;
    @Autowired private CompanyRepository companies;

    private record Ctx(String token, String companyId, long warehouseId) {}

    private record Pdf(List<String> pages) {
        String all() { return String.join("\n", pages); }
    }

    @Test
    void longInvoiceKeepsHeaderAndTotalsAcrossPages() throws Exception {
        Ctx c = context();
        String tag = UUID.randomUUID().toString().substring(0, 6);
        String nuit = nuit(tag);
        long client = client(c, "Construções São João & Irmãos " + tag, nuit);
        List<Long> products = new ArrayList<>();
        for (int i = 1; i <= 60; i++) products.add(product(c, "PD-" + tag + "-" + i, LONG_NAME + " nº " + i, "1234.56"));
        JsonNode invoice = invoice(c, client, products, 2);
        String number = invoice.get("invoiceNumber").asText();

        Pdf pdf = pdf("/api/print/invoice/" + invoice.get("id").asLong(), c);
        assertThat(pdf.pages().size()).as("60 lines do not fit one page per copy").isGreaterThan(4);
        for (int p = 0; p < pdf.pages().size(); p++) {
            assertThat(pdf.pages().get(p)).as("page " + (p + 1) + " identifies the document").contains(number);
        }
        String text = pdf.all();
        assertThat(text).contains("reparação estrutural", "hidrófugo", "Construções São João");
        assertThat(text).contains(LONG_NAME.substring(0, 20) + "").contains("nº 60");
        assertThat(text).contains(nuit);
        String companyNuit = companies.findById(Long.valueOf(c.companyId())).orElseThrow().getTaxId();
        if (companyNuit != null && !companyNuit.isBlank()) assertThat(text).contains(companyNuit);
        assertThat(text).contains(LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        assertThat(text).contains(money(invoice, "totalAmount"), money(invoice, "taxAmount"), money(invoice, "totalBeforeTax"));
        // 60 x 2 x 1 234,56 = 148 147,20 net: the thousands separator is '.' and the decimal ','.
        assertThat(money(invoice, "totalBeforeTax")).isEqualTo("148.147,20");

        // A second print of the same invoice is a reprint (needs authorisation), so the thermal copy is of another sale.
        JsonNode counter = invoice(c, client, products.subList(0, 3), 1);
        Pdf thermal = pdf("/api/print/invoice/" + counter.get("id").asLong() + "/thermal", c);
        assertThat(thermal.all()).contains(counter.get("invoiceNumber").asText(), money(counter, "totalAmount"), "reparação");

        Pdf guide = pdf("/api/print/guide/" + invoice.get("id").asLong(), c);
        assertThat(guide.all()).contains("nº 60");
    }

    @Test
    void notesReceiptsAndQuotationShowTheirValues() throws Exception {
        Ctx c = context();
        String tag = UUID.randomUUID().toString().substring(0, 6);
        String nuit = nuit(tag);
        long client = client(c, "Padaria Conceição " + tag, nuit);
        long product = product(c, "PN-" + tag, "Pão de açúcar e côco", "1500");
        JsonNode invoice = invoice(c, client, List.of(product), 3);
        String number = invoice.get("invoiceNumber").asText();

        // Credit note on the invoice: shows its own number, the invoice it corrects and its totals.
        JsonNode credit = json(send(post("/api/credit-notes"), c, """
                {"invoiceId":%d,"reason":"DISCOUNT","description":"Desconto comercial",
                 "lines":[{"invoiceLineId":%d,"quantity":1}]}"""
                .formatted(invoice.get("id").asLong(), invoice.get("lines").get(0).get("id").asLong())));
        credit = json(send(post("/api/credit-notes/" + credit.get("id").asLong() + "/approve"), c, "{}"));
        String creditText = pdf("/api/print/credit-note/" + credit.get("id").asLong(), c).all();
        assertThat(creditText).contains(credit.get("noteNumber").asText(), number, nuit, money(credit, "totalAmount"));

        JsonNode debit = json(send(post("/api/debit-notes"), c, """
                {"invoiceId":%d,"reason":"FREIGHT","description":"Transporte para a obra",
                 "lines":[{"description":"Frete Maputo – Matola","amount":2500,"taxRate":0.16}]}"""
                .formatted(invoice.get("id").asLong())));
        String debitText = pdf("/api/print/debit-note/" + debit.get("id").asLong(), c).all();
        assertThat(debitText).contains(debit.get("noteNumber").asText(), number, "Frete Maputo", money(debit, "totalAmount"));

        // Receipt for what is left to pay, then cancelled: the reprint says so.
        long account = getJson("/api/finance/accounts", c).get(0).get("id").asLong();
        BigDecimal due = new BigDecimal(invoice.get("totalAmount").asText())
                .subtract(new BigDecimal(credit.get("totalAmount").asText()));
        json(send(post("/api/comercial/receipts"), c, """
                {"invoiceId":%d,"treasuryAccountId":%d,"paymentMethod":"CASH","amountPaid":%s}"""
                .formatted(invoice.get("id").asLong(), account, due)));
        JsonNode receipt = null;
        for (JsonNode r : getJson("/api/comercial/receipts?companyId=" + c.companyId(), c)) {
            if (number.equals(r.get("invoiceNumber").asText())) receipt = r;
        }
        assertThat(receipt).isNotNull();
        String receiptText = pdf("/api/print/receipt/document/" + receipt.get("id").asLong(), c).all();
        assertThat(receiptText).contains(receipt.get("receiptNumber").asText(), number, DisplayNumbers.money(due));
        send(post("/api/comercial/receipts/" + receipt.get("id").asLong() + "/cancel"), c, "{\"reason\":\"Valor errado\"}")
                .andExpect(status().isNoContent());
        assertThat(pdf("/api/print/receipt/document/" + receipt.get("id").asLong(), c).all()).contains("ANULADO", "Valor errado");

        JsonNode quotation = json(send(post("/api/comercial/quotations"), c, """
                {"clientId":%d,"companyId":%s,"warehouseId":%d,"validityDays":15,
                 "lines":[{"productId":%d,"quantity":4,"discountPercentage":0}]}"""
                .formatted(client, c.companyId(), c.warehouseId(), product)));
        String quotationText = pdf("/api/print/quotation/" + quotation.get("id").asLong(), c).all();
        assertThat(quotationText).contains(quotation.get("quotationNumber").asText(), "Pão de açúcar", money(quotation, "totalAmount"));
    }

    @Test
    void cancelledInvoiceIsMarkedOnThePrint() throws Exception {
        Ctx c = context();
        String tag = UUID.randomUUID().toString().substring(0, 6);
        long client = client(c, "Cliente anulação " + tag, nuit(tag));
        JsonNode invoice = invoice(c, client, List.of(product(c, "PC-" + tag, "Tinta acrílica", "800")), 1);
        send(post("/api/comercial/invoices/" + invoice.get("id").asLong() + "/cancel"), c, "{\"reason\":\"Emitida por engano\"}")
                .andExpect(status().isNoContent());
        String text = pdf("/api/print/invoice/" + invoice.get("id").asLong(), c).all();
        assertThat(text).contains(invoice.get("invoiceNumber").asText()).containsIgnoringCase("anulad");
    }

    @Test
    void longPurchaseOrderRepeatsTheColumnTitlesOnEveryPage() throws Exception {
        Ctx c = context();
        String tag = UUID.randomUUID().toString().substring(0, 6);
        long supplier = getJson("/api/purchases/suppliers?companyId=" + c.companyId(), c).get(0).get("id").asLong();
        StringBuilder lines = new StringBuilder();
        for (int i = 1; i <= 60; i++) {
            long p = product(c, "PO-" + tag + "-" + i, LONG_NAME + " nº " + i, "100");
            if (!lines.isEmpty()) lines.append(',');
            lines.append("{\"productId\":%d,\"quantity\":10,\"unitPrice\":123.45,\"taxRate\":0.16}".formatted(p));
        }
        JsonNode order = json(send(post("/api/purchases/orders"), c, """
                {"supplierId":%d,"warehouseId":%d,"companyId":%s,"lines":[%s]}"""
                .formatted(supplier, c.warehouseId(), c.companyId(), lines)));
        Pdf pdf = pdf("/api/print/purchase-order/" + order.get("id").asLong(), c);
        assertThat(pdf.pages().size()).isGreaterThan(1);
        assertThat(pdf.pages().get(0)).contains(order.get("orderNumber").asText());
        // DOCUMENTOS_PAGINACAO_SPEC: only the A4 invoice repeats its number on continuation pages; the others repeat
        // the column titles.
        for (int p = 0; p < pdf.pages().size(); p++) {
            assertThat(pdf.pages().get(p)).as("page " + (p + 1)).contains("Artigo", "Qtd.");
        }
        // 60 x 10 x 123,45 = 74 070,00 before VAT.
        assertThat(pdf.all()).contains("nº 60", "hidrófugo", "74.070,00");
    }

    private static String money(JsonNode dto, String field) {
        return DisplayNumbers.money(new BigDecimal(dto.get(field).asText()));
    }

    private static String nuit(String tag) {
        return "4" + String.format("%08d", Math.abs(tag.hashCode()) % 100_000_000);
    }

    private Pdf pdf(String path, Ctx c) throws Exception {
        byte[] bytes = mockMvc.perform(auth(get(path), c)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(bytes, 0, 4)).as(path).isEqualTo("%PDF");
        PdfReader reader = new PdfReader(bytes);
        try {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            List<String> pages = new ArrayList<>();
            for (int p = 1; p <= reader.getNumberOfPages(); p++) pages.add(extractor.getTextFromPage(p));
            return new Pdf(pages);
        } finally {
            reader.close();
        }
    }

    private long client(Ctx c, String name, String nuit) throws Exception {
        return json(send(post("/api/comercial/clients"), c, """
                {"name":"%s","taxId":"%s","paymentTermsDays":30}""".formatted(name, nuit))).get("id").asLong();
    }

    private long product(Ctx c, String sku, String name, String price) throws Exception {
        long id = json(send(post("/api/comercial/products"), c, """
                {"sku":"%s","name":"%s","unitPrice":%s,"purchasePrice":1,"minStock":0,"unitsPerBox":1,
                 "saleType":"UNIT","stockTracked":true}""".formatted(sku, name, price))).get("id").asLong();
        send(post("/api/inventory/movements"), c, """
                {"productId":%d,"warehouseId":%d,"quantity":100,"movementType":"ENTRY"}""".formatted(id, c.warehouseId()))
                .andExpect(status().isOk());
        return id;
    }

    private JsonNode invoice(Ctx c, long clientId, List<Long> products, int qty) throws Exception {
        StringBuilder lines = new StringBuilder();
        for (long p : products) {
            if (!lines.isEmpty()) lines.append(',');
            lines.append("{\"productId\":%d,\"quantity\":%d,\"taxRate\":0,\"discountPercentage\":0}".formatted(p, qty));
        }
        return json(send(post("/api/comercial/invoices"), c, """
                {"clientId":%d,"companyId":%s,"warehouseId":%d,"lines":[%s]}"""
                .formatted(clientId, c.companyId(), c.warehouseId(), lines)));
    }

    private Ctx context() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String token = login.get("token").asText();
        for (JsonNode company : login.get("companies")) {
            String companyId = company.get("id").asText();
            JsonNode warehouses = getJson("/api/inventory/warehouses/sales?companyId=" + companyId, new Ctx(token, companyId, 0));
            if (!warehouses.isEmpty()) return new Ctx(token, companyId, warehouses.get(0).get("id").asLong());
        }
        throw new IllegalStateException("No company with a sales warehouse in the seed.");
    }

    private JsonNode json(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        int code = result.andReturn().getResponse().getStatus();
        if (code != 200) throw new AssertionError("HTTP " + code + ": " + body);
        return read(body);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, Ctx c) {
        return req.header("Authorization", "Bearer " + c.token()).header("X-Company-Id", c.companyId());
    }

    private JsonNode getJson(String path, Ctx c) throws Exception {
        return json(mockMvc.perform(auth(get(path), c)));
    }

    private ResultActions send(MockHttpServletRequestBuilder req, Ctx c, String body) throws Exception {
        return mockMvc.perform(auth(req, c).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode read(String body) {
        try {
            return om.readTree(body);
        } catch (Exception e) {
            throw new IllegalStateException(body, e);
        }
    }
}
