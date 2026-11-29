package mz.multicore.erp.modules.pickup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import mz.multicore.erp.modules.pickup.PickupContingencyFixture.Account;
import mz.multicore.erp.modules.pickup.PickupContingencyFixture.Ctx;
import mz.multicore.erp.modules.pickup.repository.MaterialPickupRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static mz.multicore.erp.modules.pickup.PickupContingencyFixture.provisionalKey;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Management resolves a "Para rever" provisional pickup slip ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.4,
 * harness LC2-08): accept only with balance, charge the difference over two accounts, void with a note; only
 * ADMIN/MANAGER, never twice, audited.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pickupContingencyIncident;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PickupContingencyIncidentTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;
    @Autowired private MaterialPickupRepository pickupRepository;
    @Autowired private AuditLogRepository auditLogRepository;

    private PickupContingencyFixture fx;

    @BeforeEach
    void fixture() {
        fx = new PickupContingencyFixture(mockMvc, om);
    }

    /** LC2-08: accepting issues the LV now against the same account once the current balance covers it. */
    @Test
    void lc208_acceptIssuesLvWhenTheCurrentBalanceCoversIt() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Cimento (teste resolver)", 10);
        long online = fx.read(fx.sync(c, account, "8", UUID.randomUUID().toString(), null, null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusHours(3).truncatedTo(ChronoUnit.SECONDS);
        fx.sync(c, account, "5", key, offlineAt, "fiel.estaleiro").andExpect(status().isBadRequest());
        fx.send(post("/api/pickups/slips/" + online + "/cancel"), c, """
                {"companyId":%s,"reason":"Talão com ligação emitido por engano"}""".formatted(c.companyId()))
                .andExpect(status().isOk());

        JsonNode resolved = fx.read(resolve(c, fx.reviewIncident(c, key), "ACCEPTED", "Material saiu, conferido no portão", null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(resolved.get("status").asText()).isEqualTo("RESOLVED");
        assertThat(resolved.get("resolution").asText()).isEqualTo("ACCEPTED");
        assertThat(resolved.get("resolutionLabel").asText()).isEqualTo("Aceite");
        assertThat(resolved.get("resolutionNote").asText()).isEqualTo("Material saiu, conferido no portão");
        assertThat(resolved.get("resolvedBy").asText()).isEqualTo("ana");
        assertThat(resolved.get("resolvedAt").isNull()).isFalse();
        assertThat(resolved.get("resolutionSlips").asText()).startsWith("LV-");
        assertThat(fx.balance(c, account.id())).isEqualByComparingTo("5");
        var slip = pickupRepository.findAll().stream().filter(p -> key.equals(p.getRequestKey())).findFirst().orElseThrow();
        assertThat(slip.getNumber()).isEqualTo(resolved.get("resolutionSlips").asText());
        assertThat(slip.getOfflineIssuedAt()).as("real offline time kept").isEqualTo(offlineAt);
        assertThat(fx.reviewIncident(c, key)).as("no longer waiting for review").isNull();
        assertThat(auditLogRepository.findAll()).anySatisfy(log -> {
            assertThat(log.getAction()).isEqualTo("PICKUP_INCIDENT_RESOLVE");
            assertThat(log.getDetails()).contains(key).contains("Aceite").contains("conferido no portão");
        });
    }

    /** LC2-08: accepting without enough balance is refused with the balance message; the incident stays open. */
    @Test
    void lc208_acceptWithoutBalanceIsRefusedAndTheIncidentStaysOpen() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Brita (teste resolver)", 5);
        String key = refusedSlip(c, account, "8");

        String error = resolve(c, fx.reviewIncident(c, key), "ACCEPTED", "Tentar aceitar", null)
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

        assertThat(fx.read(error).get("message").asText()).isNotBlank();
        assertThat(fx.balance(c, account.id())).as("balance never negative").isEqualByComparingTo("5");
        assertThat(fx.reviewIncident(c, key)).as("still Para rever").isNotNull();
    }

    /** LC2-08: charging the difference splits the slip: what the original balance covers there, the rest on the new invoice. */
    @Test
    void lc208_chargeDifferenceSplitsTheSlipOverBothAccounts() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Varão 10mm (teste resolver)", 10);
        String key = refusedSlip(c, account, "15");
        long newInvoice = fx.paidInvoice(c, account.productId(), 5);

        JsonNode resolved = fx.read(resolve(c, fx.reviewIncident(c, key), "CHARGED_DIFFERENCE",
                "Cliente pagou as 5 a mais na fatura nova", newInvoice)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(resolved.get("resolution").asText()).isEqualTo("CHARGED_DIFFERENCE");
        assertThat(resolved.get("resolutionSlips").asText().split(", ")).hasSize(2);
        assertThat(fx.balance(c, account.id())).isEqualByComparingTo("0");
        var original = pickupRepository.findAll().stream().filter(p -> key.equals(p.getRequestKey())).findFirst().orElseThrow();
        var difference = pickupRepository.findAll().stream().filter(p -> (key + "-DIF").equals(p.getRequestKey()))
                .findFirst().orElseThrow();
        assertThat(original.getAccount().getId()).isEqualTo(account.id());
        assertThat(difference.getAccount().getId()).as("account of the new invoice").isNotEqualTo(account.id());
        assertThat(fx.balance(c, difference.getAccount().getId())).as("its 5 collected").isEqualByComparingTo("0");
    }

    /** LC2-08: charging the difference needs an invoice, and both invoices together must cover everything. */
    @Test
    void lc208_chargeDifferenceRefusedWhenTheInvoicesDoNotCoverEverything() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Bloco 20 (teste resolver)", 10);
        String key = refusedSlip(c, account, "15");
        JsonNode incident = fx.reviewIncident(c, key);
        long smallInvoice = fx.paidInvoice(c, account.productId(), 2);

        resolve(c, incident, "CHARGED_DIFFERENCE", "Sem fatura", null).andExpect(status().isBadRequest());
        String error = resolve(c, incident, "CHARGED_DIFFERENCE", "Fatura curta", smallInvoice)
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

        assertThat(fx.read(error).get("message").asText()).contains("não cobrem");
        assertThat(fx.balance(c, account.id())).isEqualByComparingTo("10");
        assertThat(pickupRepository.findAll().stream().anyMatch(p -> p.getRequestKey() != null
                && p.getRequestKey().startsWith(key))).isFalse();
        assertThat(fx.reviewIncident(c, key)).isNotNull();
    }

    /** LC2-08: voiding needs a note, issues no slip, and an incident can never be resolved twice. */
    @Test
    void lc208_voidNeedsANoteIssuesNoSlipAndCannotBeResolvedTwice() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Areia (teste resolver)", 4);
        String key = refusedSlip(c, account, "6");
        JsonNode incident = fx.reviewIncident(c, key);

        resolve(c, incident, "VOIDED", "  ", null).andExpect(status().isBadRequest());
        JsonNode voided = fx.read(resolve(c, incident, "VOIDED", "Material não saiu do estaleiro", null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String again = resolve(c, incident, "ACCEPTED", "Segunda decisão", null)
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

        assertThat(voided.get("resolution").asText()).isEqualTo("VOIDED");
        assertThat(voided.get("resolutionSlips").isNull()).isTrue();
        assertThat(fx.read(again).get("message").asText()).contains("já foi resolvido");
        assertThat(fx.balance(c, account.id())).isEqualByComparingTo("4");
        assertThat(pickupRepository.findAll().stream().anyMatch(p -> key.equals(p.getRequestKey()))).isFalse();
    }

    /** LC2-08: only ADMIN/MANAGER resolve; another profile is refused and the incident stays open. */
    @Test
    void lc208_onlyManagementResolves() throws Exception {
        Ctx admin = fx.context();
        Account account = fx.paidAccount(admin, "Telha (teste resolver)", 3);
        String key = refusedSlip(admin, account, "5");
        JsonNode incident = fx.reviewIncident(admin, key);

        resolve(fx.as("maria", admin), incident, "VOIDED", "Sem perfil", null).andExpect(status().is4xxClientError());

        assertThat(fx.reviewIncident(admin, key)).isNotNull();
        resolve(fx.as("joao", admin), incident, "VOIDED", "Gerente anula", null).andExpect(status().isOk());
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    private String refusedSlip(Ctx c, Account account, String qty) throws Exception {
        String key = provisionalKey();
        fx.sync(c, account, qty, key, LocalDateTime.now().minusHours(1).truncatedTo(ChronoUnit.SECONDS), "fiel.estaleiro")
                .andExpect(status().isBadRequest());
        return key;
    }

    private ResultActions resolve(Ctx c, JsonNode incident, String decision, String note, Long invoiceId) throws Exception {
        return fx.send(post("/api/pickups/incidents/" + incident.get("id").asLong() + "/resolve"), c, """
                {"companyId":%s,"decision":"%s","note":"%s"%s}"""
                .formatted(c.companyId(), decision, note, invoiceId == null ? "" : ",\"invoiceId\":" + invoiceId));
    }
}
