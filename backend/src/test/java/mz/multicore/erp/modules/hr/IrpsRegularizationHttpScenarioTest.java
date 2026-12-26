package mz.multicore.erp.modules.hr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.hr.repository.PayslipRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * IRPS withheld with the old configuration (annual brackets / 12): the report shows the excess against the art. 65-A
 * table, nothing changes until it is approved, the refund goes on the employee's next payslip (freed again if that
 * payslip is cancelled), and the paid payslip posts a balanced entry that debits the IRPS account.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:irps-regularization;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IrpsRegularizationHttpScenarioTest {

    private static final String OLD_CONFIG = "MZ IRPS/INSS - Configuração Inicial";
    private static final BigDecimal EXCESS = new BigDecimal("1234.56");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;
    @Autowired private PayslipRepository payslips;

    private record Ctx(String token, String companyId) {}

    @Test
    void excessIsRefundedOnTheNextPayslipOnlyAfterApproval() throws Exception {
        Ctx c = context();
        long employee = activeEmployee(c);

        // A payslip of 2026 issued with the old configuration: withheld EXCESS above the art. 65-A table.
        JsonNode origin = payslip(c, employee, 2026, 3);
        Payslip old = payslips.findById(origin.get("id").asLong()).orElseThrow();
        BigDecimal due = old.getIrpsDeduction();
        old.setTaxConfigName(OLD_CONFIG);
        old.setIrpsDeduction(due.add(EXCESS));
        old.setStatus("APPROVED");
        payslips.save(old);

        JsonNode row = row(c, old.getId());
        assertThat(row).as("affected payslip in the report").isNotNull();
        assertThat(new BigDecimal(row.get("due").asText())).isEqualByComparingTo(due);
        assertThat(new BigDecimal(row.get("difference").asText())).isEqualByComparingTo(EXCESS);
        assertThat(row.get("status").asText()).isEqualTo("TO_APPROVE");

        // Nothing is refunded before approval.
        JsonNode april = payslip(c, employee, 2026, 4);
        assertThat(new BigDecimal(april.get("irpsRefund").asText())).isZero();
        cancel(c, april);

        json(send(post("/api/hr/irps-regularization/approve"), c, "{\"payslipIds\":[" + old.getId() + "]}"));
        assertThat(row(c, old.getId()).get("status").asText()).isEqualTo("APPROVED");
        var again = send(post("/api/hr/irps-regularization/approve"), c, "{\"payslipIds\":[" + old.getId() + "]}")
                .andReturn().getResponse();
        assertThat(again.getStatus()).as("the same excess is approved once").isEqualTo(400);

        // The next payslip returns it, on top of the net pay; cancelling that payslip frees it again.
        JsonNode may = payslip(c, employee, 2026, 5);
        assertThat(new BigDecimal(may.get("irpsRefund").asText())).isEqualByComparingTo(EXCESS);
        BigDecimal expectedNet = new BigDecimal(may.get("grossPay").asText())
                .subtract(new BigDecimal(may.get("totalDeductions").asText())).add(EXCESS);
        assertThat(new BigDecimal(may.get("netPay").asText())).isEqualByComparingTo(expectedNet);
        assertThat(row(c, old.getId()).get("status").asText()).isEqualTo("APPLIED");
        assertThat(row(c, old.getId()).get("refundPayslipNumber").asText()).isEqualTo(may.get("payslipNumber").asText());

        cancel(c, may);
        assertThat(row(c, old.getId()).get("status").asText()).isEqualTo("APPROVED");

        // Paid: the entry balances (the journal refuses an unbalanced one) and debits the IRPS account.
        JsonNode june = payslip(c, employee, 2026, 6);
        assertThat(new BigDecimal(june.get("irpsRefund").asText())).isEqualByComparingTo(EXCESS);
        BigDecimal irpsBefore = ledgerDebits(c);
        json(send(post("/api/hr/payslips/" + june.get("id").asLong() + "/approve"), c, "{}"));
        json(send(post("/api/hr/payslips/" + june.get("id").asLong() + "/mark-paid"), c, "{}"));
        assertThat(ledgerDebits(c).subtract(irpsBefore)).as("IRPS account debited by the refund").isEqualByComparingTo(EXCESS);
        assertThat(row(c, old.getId()).get("status").asText()).isEqualTo("APPLIED");
    }

    private JsonNode row(Ctx c, long payslipId) throws Exception {
        for (JsonNode r : getJson("/api/hr/irps-regularization", c)) {
            if (r.get("payslipId").asLong() == payslipId) return r;
        }
        return null;
    }

    private JsonNode payslip(Ctx c, long employee, int year, int month) throws Exception {
        return json(send(post("/api/hr/payslips"), c, """
                {"employeeId":%d,"year":%d,"month":%d,"allowances":0,"overtime":0,"otherDeductions":0}"""
                .formatted(employee, year, month)));
    }

    private void cancel(Ctx c, JsonNode payslip) throws Exception {
        json(send(post("/api/hr/payslips/" + payslip.get("id").asLong() + "/cancel"), c, "{}"));
    }

    private BigDecimal ledgerDebits(Ctx c) throws Exception {
        JsonNode ledger = getJson("/api/accounting/ledger/2421?from=2000-01-01&to=2100-12-31", c);
        return new BigDecimal(ledger.path("totalDebit").asText("0"));
    }

    private long activeEmployee(Ctx c) throws Exception {
        for (JsonNode e : getJson("/api/hr/employees", c)) {
            if ("ACTIVE".equals(e.path("status").asText())) {
                long id = e.get("id").asLong();
                boolean free = true;
                for (JsonNode p : getJson("/api/hr/payslips", c)) {
                    if (p.get("employeeId").asLong() == id && p.get("year").asInt() == 2026
                            && p.get("month").asInt() >= 3 && p.get("month").asInt() <= 6) free = false;
                }
                if (free) return id;
            }
        }
        throw new IllegalStateException("No active employee without 2026 payslips in the seed.");
    }

    private Ctx context() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"ana\",\"password\":\"password\"}")).andReturn().getResponse().getContentAsString());
        return new Ctx(login.get("token").asText(), login.get("companies").get(0).get("id").asText());
    }

    private JsonNode json(ResultActions result) throws Exception {
        var response = result.andReturn().getResponse();
        if (response.getStatus() != 200) throw new AssertionError("HTTP " + response.getStatus() + ": " + response.getContentAsString());
        return read(response.getContentAsString());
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
