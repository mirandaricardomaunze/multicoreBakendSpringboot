package mz.multicore.erp.modules.fiscal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A month of sales as an accountant would export it (FISCAL_SAFT_EXPORT_SPEC §3): customers with and without NUIT,
 * a 16% product and an exempt one, a paid invoice, a credited invoice, a cancelled invoice. The XML is parsed and
 * checked against the documents the API reports, not against values written into the test.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:saft-scenario;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SaftExportHttpScenarioTest {

    private static final Pattern MONEY = Pattern.compile("-?\\d+\\.\\d{2}");
    private static final Set<String> ISSUED = Set.of("APPROVED", "PAID", "PARTIALLY_PAID", "CANCELLED");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;
    @Autowired private CompanyRepository companies;

    private record Ctx(String token, String companyId, long warehouseId) {}

    @Test
    void monthExportMatchesTheIssuedDocuments() throws Exception {
        Ctx c = context();
        String tag = UUID.randomUUID().toString().substring(0, 6);
        long taxed = product(c, "SF-T-" + tag, "Cimento Portland & Cal <50kg>", "1000", rateId(c, "IVA16"));
        long exempt = product(c, "SF-E-" + tag, "Livro escolar isento", "250", rateId(c, "IVAEXMT"));
        long withNuit = json(send(post("/api/comercial/clients"), c, """
                {"name":"Construções Maçã & Filhos %s","taxId":"4%08d","paymentTermsDays":30}"""
                .formatted(tag, Math.abs(tag.hashCode()) % 100_000_000))).get("id").asLong();

        JsonNode paid = invoice(c, withNuit, taxed, 2, exempt, 4);
        JsonNode credited = invoice(c, withNuit, taxed, 3, exempt, 0);
        JsonNode walkIn = invoice(c, null, exempt, 1, taxed, 1);
        JsonNode cancelled = invoice(c, withNuit, taxed, 1, exempt, 0);

        long account = getJson("/api/finance/accounts", c).get(0).get("id").asLong();
        json(send(post("/api/comercial/receipts"), c, """
                {"invoiceId":%d,"treasuryAccountId":%d,"paymentMethod":"CASH","amountPaid":%s}"""
                .formatted(paid.get("id").asLong(), account, paid.get("totalAmount").asText())));
        JsonNode note = json(send(post("/api/credit-notes"), c, """
                {"invoiceId":%d,"reason":"DISCOUNT","description":"Desconto comercial",
                 "lines":[{"invoiceLineId":%d,"quantity":1}]}"""
                .formatted(credited.get("id").asLong(), credited.get("lines").get(0).get("id").asLong())));
        json(send(post("/api/credit-notes/" + note.get("id").asLong() + "/approve"), c, "{}"));
        send(post("/api/comercial/invoices/" + cancelled.get("id").asLong() + "/cancel"), c, "{\"reason\":\"Emitida por engano\"}")
                .andExpect(status().isNoContent());

        LocalDate today = LocalDate.now();
        String xml = saft(c, today.withDayOfMonth(1), today);
        Document doc = parse(xml);

        // Header.
        String companyNuit = companies.findById(Long.valueOf(c.companyId())).orElseThrow().getTaxId();
        Element header = child(doc.getDocumentElement(), "Header");
        assertThat(text(header, "TaxRegistrationNumber")).isEqualTo(companyNuit == null ? "" : companyNuit);
        assertThat(text(header, "StartDate")).isEqualTo(today.withDayOfMonth(1).toString());
        assertThat(text(header, "EndDate")).isEqualTo(today.toString());
        assertThat(text(header, "CurrencyCode")).isEqualTo("MZN");
        assertThat(text(header, "FiscalYear")).isEqualTo(String.valueOf(today.getYear()));

        // Every issued sale of the company in the period, as the API reports them.
        Map<String, JsonNode> expected = new HashMap<>();
        for (JsonNode inv : getJson("/api/comercial/invoices?companyId=" + c.companyId(), c)) {
            LocalDate date = LocalDate.parse(inv.get("createdAt").asText().substring(0, 10));
            if (ISSUED.contains(inv.get("status").asText()) && !date.isBefore(today.withDayOfMonth(1)) && !date.isAfter(today)
                    && !inv.get("invoiceNumber").asText().startsWith("SI")) {
                expected.put(inv.get("invoiceNumber").asText(), inv);
            }
        }
        for (JsonNode mine : List.of(paid, credited, walkIn, cancelled)) {
            assertThat(expected).containsKey(mine.get("invoiceNumber").asText());
        }

        Element sales = child(child(doc.getDocumentElement(), "SourceDocuments"), "SalesInvoices");
        List<Element> invoices = children(sales, "Invoice");
        assertThat(Integer.parseInt(text(sales, "NumberOfEntries"))).isEqualTo(invoices.size());
        assertThat(invoices).extracting(e -> text(e, "InvoiceNo")).containsExactlyInAnyOrderElementsOf(expected.keySet());

        BigDecimal totalCredit = BigDecimal.ZERO;
        Set<String> referencedCustomers = new HashSet<>();
        Set<String> linePercentages = new HashSet<>();
        for (Element inv : invoices) {
            JsonNode api = expected.get(text(inv, "InvoiceNo"));
            assertThat(text(inv, "InvoiceStatus")).isEqualTo(api.get("status").asText());
            assertThat(text(inv, "InvoiceDate")).isEqualTo(api.get("createdAt").asText().substring(0, 10));
            Element totals = child(inv, "DocumentTotals");
            assertMoney(text(totals, "NetTotal"), api.get("totalBeforeTax"));
            assertMoney(text(totals, "TaxPayable"), api.get("taxAmount"));
            assertMoney(text(totals, "GrossTotal"), api.get("totalAmount"));
            BigDecimal lines = BigDecimal.ZERO;
            for (Element line : children(inv, "Line")) {
                assertThat(text(line, "UnitPrice")).matches(MONEY);
                assertThat(text(line, "TaxPercentage")).matches(MONEY);
                lines = lines.add(new BigDecimal(text(line, "CreditAmount")));
                linePercentages.add(text(line, "TaxPercentage"));
            }
            // CreditAmount is InvoiceLine.lineTotal, VAT included; whether it should be the net amount is an open
            // format question (the spec does not say). The lines must at least add up to the document.
            assertThat(lines).as("lines of " + text(inv, "InvoiceNo")).isEqualByComparingTo(text(totals, "GrossTotal"));
            if (!"CANCELLED".equals(text(inv, "InvoiceStatus"))) totalCredit = totalCredit.add(new BigDecimal(text(totals, "NetTotal")));
            if (!text(inv, "CustomerID").isEmpty()) referencedCustomers.add(text(inv, "CustomerID"));
        }
        assertThat(text(sales, "TotalDebit")).isEqualTo("0.00");
        assertThat(text(sales, "TotalCredit")).matches(MONEY);
        assertThat(new BigDecimal(text(sales, "TotalCredit"))).as("TotalCredit excludes the cancelled invoice")
                .isEqualByComparingTo(totalCredit);

        Element cancelledXml = invoices.stream()
                .filter(e -> text(e, "InvoiceNo").equals(cancelled.get("invoiceNumber").asText())).findFirst().orElseThrow();
        assertThat(text(cancelledXml, "InvoiceStatus")).isEqualTo("CANCELLED");

        // Master files: exactly the customers and rates the documents use.
        Element master = child(doc.getDocumentElement(), "MasterFiles");
        Map<String, String> customerNuit = new HashMap<>();
        for (Element customer : children(master, "Customer")) {
            customerNuit.put(text(customer, "CustomerID"), text(customer, "TaxRegistrationNumber"));
        }
        assertThat(customerNuit.keySet()).containsExactlyInAnyOrderElementsOf(referencedCustomers);
        assertThat(customerNuit.get(String.valueOf(withNuit))).isEqualTo(paid.get("clientTaxId").asText());
        assertThat(children(master, "TaxTableEntry")).extracting(e -> text(e, "TaxPercentage"))
                .containsExactlyInAnyOrderElementsOf(linePercentages).contains("16.00", "0.00");
        // The spec has no product master file: lines carry only the product code. Customer names are escaped.
        assertThat(xml).contains("Ma\u00e7\u00e3 &amp; Filhos").doesNotContain("Cimento Portland");

        // No other company's customers.
        for (JsonNode other : otherCompanies(c)) {
            Ctx o = new Ctx(c.token(), other.get("id").asText(), 0);
            for (JsonNode client : getJson("/api/comercial/clients", o)) {
                if (client.get("id").asLong() != walkIn.path("clientId").asLong()) {
                    assertThat(customerNuit).doesNotContainKey(client.get("id").asText());
                }
            }
        }

        // Inclusive range: a period that ends yesterday or starts tomorrow does not carry today's documents.
        assertThat(saft(c, today.minusDays(1), today.minusDays(1))).doesNotContain(paid.get("invoiceNumber").asText() + "<");
        assertThat(saft(c, today.plusDays(1), today.plusDays(1))).doesNotContain(paid.get("invoiceNumber").asText() + "<");
        assertThat(saft(c, today, today)).contains("<InvoiceNo>" + paid.get("invoiceNumber").asText() + "</InvoiceNo>");

        // Export DTO totals agree with the XML.
        JsonNode dto = getJson("/api/fiscal/saft/export?companyId=" + c.companyId() + "&from=" + today.withDayOfMonth(1)
                + "&to=" + today, c);
        assertThat(dto.get("numberOfInvoices").asInt()).isEqualTo(invoices.size());
        assertThat(new BigDecimal(dto.get("totalNet").asText())).isEqualByComparingTo(totalCredit);
        assertThat(new BigDecimal(dto.get("totalNet").asText()).add(new BigDecimal(dto.get("totalTax").asText())))
                .isEqualByComparingTo(dto.get("totalGross").asText());
    }

    private static void assertMoney(String xmlValue, JsonNode apiValue) {
        assertThat(xmlValue).matches(MONEY);
        assertThat(new BigDecimal(xmlValue)).isEqualByComparingTo(apiValue.asText());
    }

    private String saft(Ctx c, LocalDate from, LocalDate to) throws Exception {
        var response = mockMvc.perform(auth(get("/api/fiscal/saft?companyId=" + c.companyId() + "&from=" + from + "&to=" + to), c))
                .andExpect(status().isOk()).andReturn().getResponse();
        return new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static Document parse(String xml) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private static List<Element> children(Element parent, String name) {
        List<Element> out = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node n = nodes.item(i);
            if (n instanceof Element e && e.getTagName().equals(name)) out.add(e);
        }
        return out;
    }

    private static Element child(Element parent, String name) {
        List<Element> found = children(parent, name);
        assertThat(found).as(name + " under " + parent.getTagName()).hasSize(1);
        return found.get(0);
    }

    private static String text(Element parent, String name) {
        return child(parent, name).getTextContent();
    }

    private long rateId(Ctx c, String code) throws Exception {
        for (JsonNode r : getJson("/api/fiscal/tax-rates", c)) {
            if (code.equals(r.get("code").asText())) return r.get("id").asLong();
        }
        throw new IllegalStateException("Tax rate " + code + " not seeded.");
    }

    private long product(Ctx c, String sku, String name, String price, long taxRateId) throws Exception {
        long id = json(send(post("/api/comercial/products"), c, """
                {"sku":"%s","name":"%s","unitPrice":%s,"purchasePrice":1,"minStock":0,"unitsPerBox":1,
                 "saleType":"UNIT","stockTracked":true,"taxRateId":%d}""".formatted(sku, name, price, taxRateId)))
                .get("id").asLong();
        send(post("/api/inventory/movements"), c, """
                {"productId":%d,"warehouseId":%d,"quantity":100,"movementType":"ENTRY"}""".formatted(id, c.warehouseId()))
                .andExpect(status().isOk());
        return id;
    }

    private JsonNode invoice(Ctx c, Long clientId, long first, int firstQty, long second, int secondQty) throws Exception {
        String lines = "{\"productId\":%d,\"quantity\":%d,\"taxRate\":0,\"discountPercentage\":0}".formatted(first, firstQty);
        if (secondQty > 0) lines += ",{\"productId\":%d,\"quantity\":%d,\"taxRate\":0,\"discountPercentage\":0}".formatted(second, secondQty);
        return json(send(post("/api/comercial/invoices"), c, """
                {"clientId":%s,"companyId":%s,"warehouseId":%d,"lines":[%s]}"""
                .formatted(clientId, c.companyId(), c.warehouseId(), lines)));
    }

    private List<JsonNode> otherCompanies(Ctx c) throws Exception {
        List<JsonNode> out = new ArrayList<>();
        for (JsonNode company : login().get("companies")) {
            if (!company.get("id").asText().equals(c.companyId())) out.add(company);
        }
        return out;
    }

    private JsonNode login() throws Exception {
        return read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private Ctx context() throws Exception {
        JsonNode login = login();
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
