package mz.multicore.erp.modules.pickup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.pickup.PickupContingencyFixture.Account;
import mz.multicore.erp.modules.pickup.PickupContingencyFixture.Ctx;
import mz.multicore.erp.modules.pickup.repository.PickupContingencyIncidentRepository;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static mz.multicore.erp.modules.pickup.PickupContingencyFixture.provisionalKey;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Provisional pickup slip endpoints over HTTP ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.5, harness LC2-09):
 * the profiles that issue an LV synchronise (any of them in the same company, not only who issued offline), only
 * ADMIN/MANAGER see and resolve incidents, and everything stays inside the active company.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pickupContingencyHttp;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PickupContingencyHttpIntegrationTest {

    private static final String SELLER = "fiel-contingencia";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private PickupContingencyIncidentRepository incidentRepository;

    private PickupContingencyFixture fx;

    @BeforeEach
    void fixture() {
        fx = new PickupContingencyFixture(mockMvc, om);
    }

    /** LC2-09: a seller of the same company synchronises a slip another user issued offline; the real issuer is kept. */
    @Test
    void lc209_sellerOfTheSameCompanySyncsSlipIssuedOfflineByAnotherUser() throws Exception {
        Ctx admin = fx.context();
        Account account = fx.paidAccount(admin, "Cimento (teste perfis)", 10);
        Ctx seller = fx.as(seller(admin), admin);
        String key = provisionalKey();
        LocalDateTime offlineAt = LocalDateTime.now().minusHours(2).truncatedTo(ChronoUnit.SECONDS);

        JsonNode slip = fx.read(fx.sync(seller, account, "4", key, offlineAt, "ana")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(slip.get("number").asText()).startsWith("LV-");
        assertThat(slip.get("requestKey").asText()).isEqualTo(key);
        assertThat(slip.get("offlineIssuedBy").asText()).as("who issued offline, not who synchronised").isEqualTo("ana");
        assertThat(fx.balance(admin, account.id())).isEqualByComparingTo("6");
    }

    /** LC2-09: a profile that cannot issue an LV cannot synchronise either, and no incident is created. */
    @Test
    void lc209_profileWithoutLvPermissionCannotSyncAndCreatesNoIncident() throws Exception {
        Ctx admin = fx.context();
        Account account = fx.paidAccount(admin, "Areia (teste perfis)", 10);
        String key = provisionalKey();

        fx.sync(fx.as("maria", admin), account, "4", key, LocalDateTime.now().minusHours(1).truncatedTo(ChronoUnit.SECONDS),
                "maria").andExpect(status().isForbidden());

        assertThat(fx.balance(admin, account.id())).isEqualByComparingTo("10");
        assertThat(fx.reviewIncident(admin, key)).as("permission refusal is not a business refusal").isNull();
    }

    /** LC2-09: only ADMIN/MANAGER list and resolve incidents; a seller who synchronises cannot. */
    @Test
    void lc209_onlyManagementSeesAndResolvesIncidents() throws Exception {
        Ctx admin = fx.context();
        Account account = fx.paidAccount(admin, "Telha (teste perfis)", 3);
        Ctx seller = fx.as(seller(admin), admin);
        String key = provisionalKey();
        fx.sync(seller, account, "5", key, LocalDateTime.now().minusHours(1).truncatedTo(ChronoUnit.SECONDS), SELLER)
                .andExpect(status().isBadRequest());
        JsonNode incident = fx.reviewIncident(admin, key);
        assertThat(incident).as("the seller's refused slip waits for management").isNotNull();

        mockMvc.perform(fx.auth(get("/api/pickups/incidents/review-needed?companyId=" + admin.companyId()), seller))
                .andExpect(status().isForbidden());
        resolve(seller, incident, admin.companyId()).andExpect(status().isForbidden());
        assertThat(fx.reviewIncident(admin, key)).isNotNull();

        Ctx manager = fx.as("joao", admin);
        assertThat(fx.reviewIncident(manager, key)).as("MANAGER sees it").isNotNull();
        resolve(manager, incident, manager.companyId()).andExpect(status().isOk());
    }

    /** LC2-09: synchronising, listing and resolving for a company other than the active one is refused. */
    @Test
    void lc209_everythingStaysInsideTheActiveCompany() throws Exception {
        Ctx admin = fx.context();
        Account account = fx.paidAccount(admin, "Bloco (teste empresa)", 3);
        String refusedKey = provisionalKey();
        fx.sync(admin, account, "5", refusedKey, LocalDateTime.now().minusHours(1).truncatedTo(ChronoUnit.SECONDS), "ana")
                .andExpect(status().isBadRequest());
        JsonNode incident = fx.reviewIncident(admin, refusedKey);
        long incidentsBefore = incidentRepository.count();
        String otherCompany = otherCompanyId(admin);

        String foreignKey = provisionalKey();
        fx.send(post("/api/pickups/slips"), admin, """
                {"companyId":%s,"accountId":%d,"collectorName":"João Motorista","requestKey":"%s",
                 "offlineIssuedAt":"%s","offlineIssuedBy":"ana","lines":[{"invoiceLineId":%d,"quantity":1}]}"""
                .formatted(otherCompany, account.id(), foreignKey,
                        LocalDateTime.now().minusHours(1).truncatedTo(ChronoUnit.SECONDS), account.lineId()))
                .andExpect(status().is4xxClientError());
        assertThat(fx.balance(admin, account.id())).isEqualByComparingTo("3");
        assertThat(incidentRepository.count()).as("company refusal creates no incident").isEqualTo(incidentsBefore);

        mockMvc.perform(fx.auth(get("/api/pickups/incidents/review-needed?companyId=" + otherCompany), admin))
                .andExpect(status().is4xxClientError());
        resolve(admin, incident, otherCompany).andExpect(status().is4xxClientError());
        assertThat(fx.reviewIncident(admin, refusedKey)).as("still Para rever in its own company").isNotNull();
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    private ResultActions resolve(Ctx c, JsonNode incident, String companyId) throws Exception {
        return fx.send(post("/api/pickups/incidents/" + incident.get("id").asLong() + "/resolve"), c, """
                {"companyId":%s,"decision":"VOIDED","note":"Material não saiu"}""".formatted(companyId));
    }

    /** A SELLER of the context's company (the profile that issues LV slips at the yard counter). */
    private String seller(Ctx c) {
        new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            var company = companyRepository.findById(Long.valueOf(c.companyId())).orElseThrow();
            AppUser seller = appUserRepository.findByUsername(SELLER).orElseGet(AppUser::new);
            seller.setUsername(SELLER);
            seller.setName("Fiel do Estaleiro");
            seller.setPassword(passwordEncoder.encode("password"));
            seller.setRole("SELLER");
            seller.setActive(true);
            seller.grantCompany(company, "SELLER");
            appUserRepository.save(seller);
        });
        return SELLER;
    }

    private String otherCompanyId(Ctx c) {
        return companyRepository.findAll().stream().map(co -> String.valueOf(co.getId()))
                .filter(id -> !id.equals(c.companyId())).findFirst().orElse("987654321");
    }
}
