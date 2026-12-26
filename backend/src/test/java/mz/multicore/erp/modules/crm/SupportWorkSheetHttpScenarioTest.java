package mz.multicore.erp.modules.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CRM support desk as the tester runs it (test report 2026-12-26): support requests, their status lifecycle, work
 * sheets, the hourly rate and billing a sheet into a commercial invoice, checked against the invoice and the ledger.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:crm-scenario;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SupportWorkSheetHttpScenarioTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    private record Ctx(String token, String companyId, long warehouseId, String otherCompanyId) {}

    @Test
    void ticketLifecycleFromOpenToResolvedAndBack() throws Exception {
        Ctx c = context();
        long client = client(c);
        JsonNode t = json(send(post("/api/crm/tickets"), c, """
                {"clientId":%d,"subject":"Impressora não liga","description":"Não acende","priority":"high"}"""
                .formatted(client)));
        long id = t.get("id").asLong();
        assertThat(t.get("status").asText()).isEqualTo("OPEN");
        assertThat(t.get("priority").asText()).isEqualTo("HIGH");
        assertThat(t.get("assignedTechnician").isNull()).isTrue();

        JsonNode assigned = json(send(put("/api/crm/tickets/" + id), c, "{\"assignedTechnician\":\"Carlos\"}"));
        assertThat(assigned.get("assignedTechnician").asText()).isEqualTo("Carlos");
        assertThat(assigned.get("priority").asText()).as("priority kept when omitted").isEqualTo("HIGH");

        send(post("/api/crm/tickets/" + id + "/status"), c, "{\"status\":\"OPEN\"}").andExpect(status().is4xxClientError());
        send(post("/api/crm/tickets/" + id + "/status"), c, "{\"status\":\"BOGUS\"}").andExpect(status().is4xxClientError());
        send(put("/api/crm/tickets/" + id), c, "{\"priority\":\"BOGUS\"}").andExpect(status().is4xxClientError());

        JsonNode resolved = json(send(post("/api/crm/tickets/" + id + "/status"), c,
                "{\"status\":\"RESOLVED\",\"note\":\"Resolvido ao telefone\"}"));
        assertThat(resolved.get("resolvedAt").isNull()).isFalse();
        assertThat(resolved.get("closingNote").asText()).isEqualTo("Resolvido ao telefone");

        JsonNode reopened = json(send(post("/api/crm/tickets/" + id + "/status"), c, "{\"status\":\"OPEN\"}"));
        assertThat(reopened.get("resolvedAt").isNull()).isTrue();
        assertThat(reopened.get("closingNote").isNull()).isTrue();

        send(post("/api/crm/tickets/" + id + "/status"), c, "{\"status\":\"CANCELLED\"}").andExpect(status().is4xxClientError());
        json(send(post("/api/crm/tickets/" + id + "/status"), c, "{\"status\":\"CANCELLED\",\"note\":\"Duplicado\"}"));
        send(post("/api/crm/worksheets"), c, sheet(id, "1", "0", null)).andExpect(status().is4xxClientError());
    }

    @Test
    void billingASheetInvoicesHoursAtTheRateAndPartsAtValue() throws Exception {
        Ctx c = context();
        long client = client(c);
        BigDecimal rate = new BigDecimal(getJson("/api/crm/settings", c).get("hourlyRate").asText());
        long ticket = ticket(c, client);

        JsonNode ws = json(send(post("/api/crm/worksheets"), c, sheet(ticket, "2.5", "300", "Fusível")));
        BigDecimal expected = rate.multiply(new BigDecimal("2.5")).add(new BigDecimal("300"));
        assertThat(new BigDecimal(ws.get("totalValue").asText())).isEqualByComparingTo(expected);
        assertThat(new BigDecimal(ws.get("hourlyRate").asText())).isEqualByComparingTo(rate);
        assertThat(ticketStatus(c, ticket)).as("a sheet closes the request").isEqualTo("RESOLVED");

        BigDecimal receivables = ledger(c, "2101");
        long wsId = ws.get("id").asLong();
        send(post("/api/crm/worksheets/" + wsId + "/bill"), c, "").andExpect(status().isOk());

        JsonNode invoice = lastInvoiceOf(c, client);
        assertThat(new BigDecimal(invoice.get("totalBeforeTax").asText())).as("invoice net = sheet total")
                .isEqualByComparingTo(expected);
        assertThat(new BigDecimal(invoice.get("totalAmount").asText()))
                .isEqualByComparingTo(expected.multiply(new BigDecimal("1.16")));
        assertThat(ledger(c, "2101").subtract(receivables)).as("2101 debit = invoice total")
                .isEqualByComparingTo(new BigDecimal(invoice.get("totalAmount").asText()));

        JsonNode billed = sheetById(c, wsId);
        assertThat(billed.get("isBilled").asBoolean()).isTrue();
        send(post("/api/crm/worksheets/" + wsId + "/bill"), c, "").andExpect(status().is4xxClientError());
        send(put("/api/crm/worksheets/" + wsId), c, sheet(null, "1", "0", null)).andExpect(status().is4xxClientError());
        send(post("/api/crm/worksheets/" + wsId + "/void"), c, "{\"reason\":\"Erro\"}").andExpect(status().is4xxClientError());
    }

    @Test
    void anUnbilledSheetIsInvoicedAtTheRateOfTheWorkDate() throws Exception {
        Ctx c = context();
        long client = client(c);
        BigDecimal original = new BigDecimal(getJson("/api/crm/settings", c).get("hourlyRate").asText());
        long ticket = ticket(c, client);
        JsonNode ws = json(send(post("/api/crm/worksheets"), c, sheet(ticket, "2", "0", null)));
        assertThat(new BigDecimal(ws.get("hourlyRate").asText())).isEqualByComparingTo(original);

        // The work was done at the rate of its day: raising the rate before billing does not change the sheet or invoice.
        BigDecimal raised = original.add(new BigDecimal("15"));
        json(send(put("/api/crm/settings"), c, "{\"hourlyRate\":" + raised + "}"));
        try {
            send(post("/api/crm/worksheets/" + ws.get("id").asLong() + "/bill"), c, "").andExpect(status().isOk());
            JsonNode invoice = lastInvoiceOf(c, client);
            JsonNode billed = sheetById(c, ws.get("id").asLong());
            assertThat(new BigDecimal(billed.get("hourlyRate").asText())).isEqualByComparingTo(original);
            assertThat(new BigDecimal(invoice.get("totalBeforeTax").asText())).as("invoice net = billed sheet total")
                    .isEqualByComparingTo(new BigDecimal(billed.get("totalValue").asText()));
            assertThat(new BigDecimal(billed.get("totalValue").asText()))
                    .isEqualByComparingTo(original.multiply(new BigDecimal("2")));
            assertThat(new BigDecimal(invoice.get("lines").get(0).get("unitPrice").asText())).as("labour line price")
                    .isEqualByComparingTo(original);
        } finally {
            json(send(put("/api/crm/settings"), c, "{\"hourlyRate\":" + original + "}"));
        }
    }

    @Test
    void correctingAndVoidingSheets() throws Exception {
        Ctx c = context();
        long client = client(c);
        BigDecimal rate = new BigDecimal(getJson("/api/crm/settings", c).get("hourlyRate").asText());
        long ticket = ticket(c, client);
        JsonNode ws = json(send(post("/api/crm/worksheets"), c, sheet(ticket, "1", "0", null)));
        long wsId = ws.get("id").asLong();

        JsonNode fixed = json(send(put("/api/crm/worksheets/" + wsId), c, sheet(null, "3", "50", "Cabo")));
        assertThat(new BigDecimal(fixed.get("totalValue").asText()))
                .isEqualByComparingTo(rate.multiply(new BigDecimal("3")).add(new BigDecimal("50")));

        // A request with live work cannot be cancelled.
        send(post("/api/crm/tickets/" + ticket + "/status"), c, "{\"status\":\"CANCELLED\",\"note\":\"x\"}")
                .andExpect(status().is4xxClientError());
        send(post("/api/crm/worksheets/" + wsId + "/void"), c, "{\"reason\":\" \"}").andExpect(status().is4xxClientError());
        JsonNode voided = json(send(post("/api/crm/worksheets/" + wsId + "/void"), c, "{\"reason\":\"Pedido errado\"}"));
        assertThat(voided.get("voided").asBoolean()).isTrue();
        assertThat(ticketStatus(c, ticket)).as("the only sheet voided reopens the request").isEqualTo("OPEN");
        send(post("/api/crm/worksheets/" + wsId + "/bill"), c, "").andExpect(status().is4xxClientError());

        long empty = json(send(post("/api/crm/worksheets"), c, sheet(ticket, "0", "0", null))).get("id").asLong();
        send(post("/api/crm/worksheets/" + empty + "/bill"), c, "").andExpect(status().is4xxClientError());
    }

    @Test
    void invalidSheetsAreRefusedWithoutAServerError() throws Exception {
        Ctx c = context();
        long ticket = ticket(c, client(c));
        send(post("/api/crm/worksheets"), c, sheet(ticket, "-1", "0", null)).andExpect(status().isBadRequest());
        send(post("/api/crm/worksheets"), c, sheet(ticket, "1", "-5", null)).andExpect(status().isBadRequest());
        // The parts column holds 500 characters; the request must say so, not fail in the database.
        String tooLong = send(post("/api/crm/worksheets"), c, sheet(ticket, "1", "0", "p".repeat(600)))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        assertThat(tooLong).contains("500 caracteres");
        send(post("/api/crm/tickets"), c, "{\"clientId\":999999,\"subject\":\"x\",\"description\":\"y\"}")
                .andExpect(status().is4xxClientError());
        send(put("/api/crm/settings"), c, "{\"hourlyRate\":0}").andExpect(status().isBadRequest());
    }

    @Test
    void anotherCompanyDoesNotSeeOrTouchTheRequests() throws Exception {
        Ctx c = context();
        if (c.otherCompanyId() == null) return;
        long client = client(c);
        long ticket = ticket(c, client);
        long wsId = json(send(post("/api/crm/worksheets"), c, sheet(ticket, "1", "0", null))).get("id").asLong();
        Ctx other = new Ctx(c.token(), c.otherCompanyId(), 0, null);

        for (JsonNode t : getJson("/api/crm/tickets", other)) assertThat(t.get("id").asLong()).isNotEqualTo(ticket);
        for (JsonNode w : getJson("/api/crm/worksheets", other)) assertThat(w.get("id").asLong()).isNotEqualTo(wsId);
        send(post("/api/crm/tickets/" + ticket + "/status"), other, "{\"status\":\"OPEN\"}").andExpect(status().is4xxClientError());
        send(post("/api/crm/worksheets/" + wsId + "/bill"), other, "").andExpect(status().is4xxClientError());
        send(post("/api/crm/worksheets"), other, sheet(ticket, "1", "0", null)).andExpect(status().is4xxClientError());
        assertThat(sheetById(c, wsId).get("isBilled").asBoolean()).isFalse();
    }

    private String sheet(Long ticket, String hours, String partsCost, String parts) {
        String head = ticket == null ? "" : "\"ticketId\":" + ticket + ",";
        return "{" + head + "\"technicianName\":\"Carlos\",\"hoursWorked\":" + hours
                + ",\"description\":\"Reparação\",\"partsUsed\":" + (parts == null ? "null" : "\"" + parts + "\"")
                + ",\"partsCost\":" + partsCost + "}";
    }

    private long ticket(Ctx c, long client) throws Exception {
        return json(send(post("/api/crm/tickets"), c, """
                {"clientId":%d,"subject":"Avaria","description":"Equipamento parado"}""".formatted(client))).get("id").asLong();
    }

    private String ticketStatus(Ctx c, long id) throws Exception {
        for (JsonNode t : getJson("/api/crm/tickets", c)) if (t.get("id").asLong() == id) return t.get("status").asText();
        throw new AssertionError("ticket " + id + " not listed");
    }

    private JsonNode sheetById(Ctx c, long id) throws Exception {
        for (JsonNode w : getJson("/api/crm/worksheets", c)) if (w.get("id").asLong() == id) return w;
        throw new AssertionError("work sheet " + id + " not listed");
    }

    private JsonNode lastInvoiceOf(Ctx c, long client) throws Exception {
        JsonNode last = null;
        for (JsonNode i : getJson("/api/comercial/invoices?companyId=" + c.companyId(), c)) {
            if (i.path("clientId").asLong() == client && (last == null || i.get("id").asLong() > last.get("id").asLong())) last = i;
        }
        assertThat(last).as("invoice for client " + client).isNotNull();
        return last;
    }

    private long client(Ctx c) throws Exception {
        String nuit = String.valueOf(ThreadLocalRandom.current().nextInt(100_000_000, 999_999_999));
        return json(send(post("/api/comercial/clients"), c, """
                {"name":"Cliente CRM %s","taxId":"%s","paymentTermsDays":30}"""
                .formatted(UUID.randomUUID().toString().substring(0, 6), nuit))).get("id").asLong();
    }

    private BigDecimal ledger(Ctx c, String account) throws Exception {
        return new BigDecimal(getJson("/api/accounting/ledger/" + account + "?from=2000-01-01&to=" + LocalDate.now().plusDays(1), c)
                .get("closingBalance").asText());
    }

    private Ctx context() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String token = login.get("token").asText();
        Ctx found = null;
        String other = null;
        for (JsonNode company : login.get("companies")) {
            String companyId = company.get("id").asText();
            if (found == null) {
                JsonNode warehouses = getJson("/api/inventory/warehouses/sales?companyId=" + companyId, new Ctx(token, companyId, 0, null));
                if (!warehouses.isEmpty()) {
                    found = new Ctx(token, companyId, warehouses.get(0).get("id").asLong(), null);
                    continue;
                }
            }
            if (other == null) other = companyId;
        }
        if (found == null) throw new IllegalStateException("No company with a sales warehouse in the seed.");
        return new Ctx(token, found.companyId(), found.warehouseId(), other);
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
