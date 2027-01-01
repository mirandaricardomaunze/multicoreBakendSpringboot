package mz.multicore.erp.modules.recurring;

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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Recurring contracts as the tester runs them (test report 2026-12-26): billing dates stay on the contract day at
 * the end of the month, a re-run never bills twice, suspended, cancelled and ended contracts are not billed, and the
 * invoices reach the client account and the ledger.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:recurring-scenario;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "recurring.auto-billing.enabled=false"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecurringContractHttpScenarioTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    private record Ctx(String token, String companyId) {}

    @Test
    void monthlyOnThe31stFollowsTheEndOfEachMonthWithoutDrift() throws Exception {
        Ctx c = context();
        long client = client(c);
        JsonNode contract = contract(c, client, "MONTHLY", 31, "1000.00", "2027-01-01", null, true);
        assertThat(contract.get("nextBillingDate").asText()).isEqualTo("2027-01-31");

        List<String> dates = new ArrayList<>();
        for (String ref : List.of("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30")) {
            JsonNode run = batch(c, ref);
            assertThat(run.get("errors")).as(run.toString()).isEmpty();
            dates.add(contract(c, contract.get("id").asLong()).get("lastBilledDate").asText());
        }
        assertThat(dates).containsExactly("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30");
        assertThat(contract(c, contract.get("id").asLong()).get("nextBillingDate").asText()).isEqualTo("2027-05-31");

        JsonNode leap = contract(c, client, "MONTHLY", 31, "1000.00", "2028-01-15", null, true);
        batch(c, "2028-03-01");
        assertThat(contract(c, leap.get("id").asLong()).get("lastBilledDate").asText()).isEqualTo("2028-02-29");
        assertThat(contract(c, leap.get("id").asLong()).get("nextBillingDate").asText()).isEqualTo("2028-03-31");
    }

    @Test
    void quarterlyAndAnnualKeepTheContractDay() throws Exception {
        Ctx c = context();
        long client = client(c);
        JsonNode quarterly = contract(c, client, "QUARTERLY", 31, "3000.00", "2026-11-10", null, true);
        assertThat(quarterly.get("nextBillingDate").asText()).isEqualTo("2026-11-30");
        JsonNode run = batch(c, "2027-08-31");
        assertThat(run.get("errors")).as(run.toString()).isEmpty();
        JsonNode q = contract(c, quarterly.get("id").asLong());
        // 30 Nov, 28 Feb, 31 May, 31 Aug: four periods.
        assertThat(q.get("lastBilledDate").asText()).isEqualTo("2027-08-31");
        assertThat(q.get("nextBillingDate").asText()).isEqualTo("2027-11-30");
        assertThat(invoicesOf(c, client)).isEqualTo(4);

        long other = client(c);
        JsonNode annual = contract(c, other, "ANNUAL", 29, "12000.00", "2028-02-01", null, true);
        assertThat(annual.get("nextBillingDate").asText()).isEqualTo("2028-02-29");
        batch(c, "2029-03-01");
        JsonNode a = contract(c, annual.get("id").asLong());
        assertThat(a.get("lastBilledDate").asText()).isEqualTo("2029-02-28");
        assertThat(a.get("nextBillingDate").asText()).isEqualTo("2030-02-28");
        assertThat(invoicesOf(c, other)).isEqualTo(2);
    }

    @Test
    void invoicesCarryVatReachTheClientAccountAndTheLedgerOnce() throws Exception {
        Ctx c = context();
        long client = client(c);
        BigDecimal clients = ledger(c, "2101");
        BigDecimal vat = ledger(c, "2431");
        contract(c, client, "MONTHLY", 5, "2500.00", "2026-10-01", null, true);

        JsonNode run = batch(c, "2026-12-10");
        assertThat(run.get("errors")).as(run.toString()).isEmpty();
        // 5 Oct, 5 Nov, 5 Dec: 3 x (2 500 + 16% VAT) = 8 700.
        assertThat(invoicesOf(c, client)).isEqualTo(3);
        for (JsonNode invoice : getJson("/api/comercial/invoices", c)) {
            if (invoice.path("clientId").asLong() != client) continue;
            assertThat(invoice.get("invoiceNumber").asText()).startsWith("FT");
            assertThat(new BigDecimal(invoice.get("totalBeforeTax").asText())).isEqualByComparingTo("2500");
            assertThat(new BigDecimal(invoice.get("totalAmount").asText())).isEqualByComparingTo("2900");
        }
        // The run may also bill due contracts of the other tests: the ledger moves by what the run billed.
        BigDecimal billed = new BigDecimal(run.get("totalBilledAmount").asText());
        assertThat(billed).isGreaterThanOrEqualTo(new BigDecimal("8700"));
        assertThat(ledger(c, "2101").subtract(clients)).isEqualByComparingTo(billed);
        assertThat(ledger(c, "2431").subtract(vat).abs().multiply(new BigDecimal("116")))
                .isEqualByComparingTo(billed.multiply(new BigDecimal("16")));
        assertThat(statement(c, client)).isEqualByComparingTo("8700");

        // A retry of the same run, and a run for an earlier day, bill nothing.
        assertThat(batch(c, "2026-12-10").get("invoicesGenerated").asInt()).isZero();
        assertThat(batch(c, "2026-11-30").get("invoicesGenerated").asInt()).isZero();
        assertThat(invoicesOf(c, client)).isEqualTo(3);
        assertThat(statement(c, client)).isEqualByComparingTo("8700");
    }

    @Test
    void suspendedAndCancelledContractsAreNotBilled() throws Exception {
        Ctx c = context();
        long suspendedClient = client(c);
        long cancelledClient = client(c);
        JsonNode suspended = contract(c, suspendedClient, "MONTHLY", 1, "500.00", "2026-01-01", null, true);
        JsonNode cancelled = contract(c, cancelledClient, "MONTHLY", 1, "500.00", "2026-01-01", null, true);
        setStatus(c, suspended.get("id").asLong(), "SUSPENDED");
        setStatus(c, cancelled.get("id").asLong(), "CANCELLED");
        batch(c, "2026-03-15");
        assertThat(invoicesOf(c, suspendedClient)).isZero();
        assertThat(invoicesOf(c, cancelledClient)).isZero();
        assertThat(contract(c, suspended.get("id").asLong()).get("nextBillingDate").asText()).isEqualTo("2026-01-01");
    }

    @Test
    void theEndDateIsRespected() throws Exception {
        Ctx c = context();
        long client = client(c);
        JsonNode ending = contract(c, client, "MONTHLY", 10, "800.00", "2026-01-01", "2026-03-15", false);
        batch(c, "2026-06-30");
        // 10 Jan, 10 Feb, 10 Mar; 10 Apr is after the end.
        assertThat(invoicesOf(c, client)).isEqualTo(3);
        JsonNode after = contract(c, ending.get("id").asLong());
        assertThat(after.get("status").asText()).isEqualTo("EXPIRED");
        assertThat(after.get("lastBilledDate").asText()).isEqualTo("2026-03-10");

        // A contract that ends before its first billing day has nothing to bill.
        long shortClient = client(c);
        JsonNode shortOne = contract(c, shortClient, "MONTHLY", 15, "800.00", "2026-01-20", "2026-01-31", false);
        assertThat(shortOne.get("nextBillingDate").asText()).isEqualTo("2026-02-15");
        batch(c, "2026-06-30");
        assertThat(invoicesOf(c, shortClient)).as("billed after the end date").isZero();
        assertThat(contract(c, shortOne.get("id").asLong()).get("status").asText()).isEqualTo("EXPIRED");
    }

    @Test
    void expiredAndCancelledContractsCannotBeReopened() throws Exception {
        Ctx c = context();
        JsonNode ending = contract(c, client(c), "MONTHLY", 10, "800.00", "2026-01-01", "2026-02-15", false);
        batch(c, "2026-06-30");
        long expired = ending.get("id").asLong();
        assertThat(contract(c, expired).get("status").asText()).isEqualTo("EXPIRED");
        JsonNode cancelled = contract(c, client(c), "MONTHLY", 1, "500.00", "2026-01-01", null, true);
        setStatus(c, cancelled.get("id").asLong(), "CANCELLED");

        for (long id : new long[]{expired, cancelled.get("id").asLong()}) {
            for (String target : new String[]{"ACTIVE", "SUSPENDED"}) {
                var response = mockMvc.perform(auth(patch("/api/recurring-contracts/" + id + "/status?status=" + target), c))
                        .andReturn().getResponse();
                assertThat(response.getStatus()).as("reopen " + id + " as " + target).isEqualTo(400);
                assertThat(response.getContentAsString()).contains("Renovar");
            }
        }
        assertThat(contract(c, expired).get("status").asText()).isEqualTo("EXPIRED");
        assertThat(contract(c, cancelled.get("id").asLong()).get("status").asText()).isEqualTo("CANCELLED");
    }

    @Test
    void reactivatingDoesNotBillTheSuspendedMonthsUnlessAsked() throws Exception {
        Ctx c = context();
        LocalDate today = LocalDate.now();
        String start = today.minusMonths(3).withDayOfMonth(1).toString();
        // The batch runs the day before: on the billing day itself the period starting today is due, not a missed one.
        String batchDay = today.minusDays(1).toString();

        long skipClient = client(c);
        long skipId = contract(c, skipClient, "MONTHLY", 1, "500.00", start, null, true).get("id").asLong();
        setStatus(c, skipId, "SUSPENDED");
        List<String> missed = new ArrayList<>();
        getJson("/api/recurring-contracts/" + skipId + "/missed-periods", c).forEach(d -> missed.add(d.asText()));
        assertThat(missed).hasSizeGreaterThanOrEqualTo(3).allMatch(d -> LocalDate.parse(d).isBefore(today));
        setStatus(c, skipId, "ACTIVE");
        batch(c, batchDay);
        assertThat(invoicesOf(c, skipClient)).as("suspended months billed on reactivation").isZero();
        assertThat(LocalDate.parse(contract(c, skipId).get("nextBillingDate").asText())).isAfterOrEqualTo(today);

        long billClient = client(c);
        long billId = contract(c, billClient, "MONTHLY", 1, "500.00", start, null, true).get("id").asLong();
        setStatus(c, billId, "SUSPENDED");
        json(mockMvc.perform(auth(patch("/api/recurring-contracts/" + billId + "/status?status=ACTIVE&billMissedPeriods=true"), c)));
        batch(c, batchDay);
        assertThat(invoicesOf(c, billClient)).as("missed months billed when asked").isEqualTo(missed.size());
    }

    private JsonNode contract(Ctx c, long clientId, String frequency, int day, String amount, String start, String end,
                              boolean autoRenew) throws Exception {
        return json(send(post("/api/recurring-contracts"), c, """
                {"contractNumber":"AV-%s","customerId":%d,"description":"Avença TESTE","frequency":"%s","billingDayOfMonth":%d,
                 "fixedAmount":%s,"startDate":"%s","endDate":%s,"autoRenew":%s}"""
                .formatted(UUID.randomUUID().toString().substring(0, 8), clientId, frequency, day, amount, start,
                        end == null ? "null" : "\"" + end + "\"", autoRenew)));
    }

    private JsonNode contract(Ctx c, long id) throws Exception {
        return getJson("/api/recurring-contracts/" + id, c);
    }

    private void setStatus(Ctx c, long id, String status) throws Exception {
        json(mockMvc.perform(auth(patch("/api/recurring-contracts/" + id + "/status?status=" + status), c)));
    }

    private JsonNode batch(Ctx c, String referenceDate) throws Exception {
        return json(send(post("/api/recurring-contracts/batch-billing?referenceDate=" + referenceDate), c, "{}"));
    }

    private int invoicesOf(Ctx c, long clientId) throws Exception {
        int n = 0;
        for (JsonNode invoice : getJson("/api/comercial/invoices", c)) if (invoice.path("clientId").asLong() == clientId) n++;
        return n;
    }

    private BigDecimal statement(Ctx c, long clientId) throws Exception {
        return new BigDecimal(getJson("/api/comercial/statements/customer?clientId=" + clientId
                + "&startDate=2000-01-01&endDate=" + LocalDate.now().plusDays(1), c).get("closingBalance").asText());
    }

    private BigDecimal ledger(Ctx c, String account) throws Exception {
        return new BigDecimal(getJson("/api/accounting/ledger/" + account + "?from=2000-01-01&to=" + LocalDate.now().plusDays(1), c)
                .get("closingBalance").asText());
    }

    private long client(Ctx c) throws Exception {
        String nuit = String.valueOf(ThreadLocalRandom.current().nextInt(400000000, 499999999));
        return json(send(post("/api/comercial/clients"), c, """
                {"name":"Cliente Avença TESTE %s","taxId":"%s","email":"av%s@exemplo.co.mz","address":"Maputo","paymentTermsDays":30}"""
                .formatted(nuit, nuit, nuit))).get("id").asLong();
    }

    private Ctx context() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        return new Ctx(login.get("token").asText(), login.get("companies").get(0).get("id").asText());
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
