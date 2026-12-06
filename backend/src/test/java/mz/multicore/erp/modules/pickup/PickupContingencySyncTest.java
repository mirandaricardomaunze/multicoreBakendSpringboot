package mz.multicore.erp.modules.pickup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static mz.multicore.erp.modules.pickup.PickupContingencyFixture.provisionalKey;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Server side of the provisional pickup slip printed without connection
 * ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.3, harness {@code LEVANTAMENTO_CONTINGENCIA_HARNESS.md}).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pickupContingencySync;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PickupContingencySyncTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;
    @Autowired private MaterialPickupRepository pickupRepository;

    private PickupContingencyFixture fx;

    @BeforeEach
    void fixture() {
        fx = new PickupContingencyFixture(mockMvc, om);
    }

    /** LC2-05: a synchronised provisional slip becomes a normal LV slip keeping its key and real offline time. */
    @Test
    void lc205_syncedProvisionalSlipBecomesNormalLvKeepingKeyAndOfflineTime() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Cimento (teste sincronização)", 50);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusHours(2).truncatedTo(ChronoUnit.SECONDS);

        JsonNode slip = fx.read(fx.sync(c, account, "12", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(slip.get("number").asText()).as("normal LV series").startsWith("LV-");
        assertThat(slip.get("status").asText()).isEqualTo("ISSUED");
        assertThat(slip.get("requestKey").asText()).isEqualTo(key);
        assertThat(LocalDateTime.parse(slip.get("offlineIssuedAt").asText())).isEqualTo(offlineAt);
        assertThat(slip.get("offlineIssuedBy").asText()).isEqualTo("fiel.estaleiro");
        assertThat(fx.balance(c, account.id())).isEqualByComparingTo("38");
    }

    /** LC2-05: sending the same key again (lost answer, second desktop) returns the same slip, never a second one. */
    @Test
    void lc205_resendingTheSameKeyReturnsTheSameSlipWithoutDuplicating() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Varão 12mm (teste sincronização)", 30);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusMinutes(30).truncatedTo(ChronoUnit.SECONDS);

        JsonNode first = fx.read(fx.sync(c, account, "10", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode again = fx.read(fx.sync(c, account, "10", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(again.get("id").asLong()).isEqualTo(first.get("id").asLong());
        assertThat(again.get("number").asText()).isEqualTo(first.get("number").asText());
        assertThat(fx.balance(c, account.id())).as("only one slip counted").isEqualByComparingTo("20");
        long withKey = pickupRepository.findAll().stream().filter(p -> key.equals(p.getRequestKey())).count();
        assertThat(withKey).isEqualTo(1);
    }

    /** LC2-05: offline fields only make sense together with the provisional key, time and issuer. */
    @Test
    void lc205_offlineFieldsWithoutKeyAreRejected() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Bloco 15 (teste sincronização)", 20);
        fx.sync(c, account, "5", null, LocalDateTime.now().minusMinutes(5), "fiel.estaleiro")
                .andExpect(status().isBadRequest());
        fx.sync(c, account, "5", provisionalKey(), LocalDateTime.now().minusMinutes(5), null)
                .andExpect(status().isBadRequest());
        assertThat(fx.balance(c, account.id())).isEqualByComparingTo("20");
    }

    /** LC2-05: an online slip keeps working and carries no offline data. */
    @Test
    void lc205_onlineSlipHasNoOfflineData() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Areia (teste sincronização)", 10);
        JsonNode slip = fx.read(fx.sync(c, account, "3", UUID.randomUUID().toString(), null, null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(slip.get("offlineIssuedAt").isNull()).isTrue();
        assertThat(slip.get("offlineIssuedBy").isNull()).isTrue();
    }

    /** LC2-06: a provisional slip refused by a business rule becomes a "Para rever" incident and no LV slip. */
    @Test
    void lc206_refusedProvisionalSlipBecomesReviewIncidentWithoutIssuingLv() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Brita (teste incidente)", 10);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusHours(1).truncatedTo(ChronoUnit.SECONDS);

        String error = fx.sync(c, account, "15", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

        assertThat(fx.read(error).get("message").asText()).contains(key).contains("Para rever");
        assertThat(fx.balance(c, account.id())).as("no LV slip issued").isEqualByComparingTo("10");
        assertThat(pickupRepository.findAll().stream().anyMatch(p -> key.equals(p.getRequestKey()))).isFalse();

        JsonNode incident = fx.reviewIncident(c, key);
        assertThat(incident).as("incident for " + key).isNotNull();
        assertThat(incident.get("status").asText()).isEqualTo("REVIEW_NEEDED");
        assertThat(incident.get("statusLabel").asText()).isEqualTo("Para rever");
        assertThat(incident.get("accountId").asLong()).isEqualTo(account.id());
        assertThat(incident.get("invoiceNumber").asText()).isNotBlank();
        assertThat(incident.get("collectorName").asText()).isEqualTo("João Motorista");
        assertThat(incident.get("vehiclePlate").asText()).isEqualTo("ABC-123-MP");
        assertThat(LocalDateTime.parse(incident.get("offlineIssuedAt").asText())).isEqualTo(offlineAt);
        assertThat(incident.get("offlineIssuedBy").asText()).isEqualTo("fiel.estaleiro");
        assertThat(incident.get("reason").asText()).as("refusal reason kept").isNotBlank().doesNotContain("Para rever");
        assertThat(incident.get("lines")).hasSize(1);
        assertThat(incident.get("lines").get(0).get("invoiceLineId").asLong()).isEqualTo(account.lineId());
        assertThat(new BigDecimal(incident.get("lines").get(0).get("quantity").asText())).isEqualByComparingTo("15");
        assertThat(incident.get("lines").get(0).get("productName").asText()).isEqualTo("Brita (teste incidente)");
    }

    /** LC2-06: resending a refused key answers the same refusal and never creates a second incident. */
    @Test
    void lc206_resendingARefusedKeyDoesNotDuplicateTheIncident() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Tijolo (teste incidente)", 5);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusMinutes(20).truncatedTo(ChronoUnit.SECONDS);

        fx.sync(c, account, "8", key, offlineAt, "fiel.estaleiro").andExpect(status().isBadRequest());
        String again = fx.sync(c, account, "8", key, offlineAt, "fiel.estaleiro")
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

        assertThat(fx.read(again).get("message").asText()).contains(key).contains("Para rever");
        long incidents = 0;
        for (JsonNode incident : fx.getJson("/api/pickups/incidents/review-needed?companyId=" + c.companyId(), c)) {
            if (key.equals(incident.get("requestKey").asText())) incidents++;
        }
        assertThat(incidents).isEqualTo(1);
        assertThat(fx.balance(c, account.id())).isEqualByComparingTo("5");
    }

    /** LC2-06: a completed account (everything already collected online) also sends the slip to review. */
    @Test
    void lc206_provisionalSlipOnCompletedAccountGoesToReview() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Telha (teste incidente)", 4);
        fx.sync(c, account, "4", UUID.randomUUID().toString(), null, null).andExpect(status().isOk());
        String key = provisionalKey();

        fx.sync(c, account, "2", key, LocalDateTime.now().minusMinutes(10).truncatedTo(ChronoUnit.SECONDS), "fiel.estaleiro")
                .andExpect(status().isBadRequest());

        JsonNode incident = fx.reviewIncident(c, key);
        assertThat(incident).isNotNull();
        assertThat(incident.get("reason").asText()).contains("já foi levantado");
    }

    /** LC2-06: refusals of an online slip and incomplete offline data never create incidents. */
    @Test
    void lc206_onlineRefusalAndIncompleteOfflineDataCreateNoIncident() throws Exception {
        Ctx c = fx.context();
        Account account = fx.paidAccount(c, "Cal (teste incidente)", 3);
        String onlineKey = UUID.randomUUID().toString();
        fx.sync(c, account, "9", onlineKey, null, null).andExpect(status().isBadRequest());
        String incompleteKey = provisionalKey();
        fx.sync(c, account, "9", incompleteKey, LocalDateTime.now().minusMinutes(5), null).andExpect(status().isBadRequest());

        assertThat(fx.reviewIncident(c, onlineKey)).isNull();
        assertThat(fx.reviewIncident(c, incompleteKey)).isNull();
    }
}
