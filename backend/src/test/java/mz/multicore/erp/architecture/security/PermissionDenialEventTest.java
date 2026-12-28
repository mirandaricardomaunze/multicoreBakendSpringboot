package mz.multicore.erp.architecture.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.architecture.events.PermissionDeniedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Harness AR-01 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4): every request refused for lack of permission publishes
 * exactly one {@link PermissionDeniedEvent}, wherever the refusal is decided; other errors publish none.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:permission-denial-event;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
class PermissionDenialEventTest {

    private static final String OWN_COMPANY = "Multicore Matola Lda";
    private static final String OTHER_COMPANY = "Multicore Moçambique Lda";
    private static final String EMPLOYEE = "maria";
    private static final String MANAGER = "joao";
    private static final String STOCK_LOCK = "/api/inventory/stock-count-lock";
    private static final String WASTE = "/api/inventory/waste";
    private static final String CLIENT_IP = "203.0.113.7";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ApplicationEvents events;

    @Test
    void theRoutePolicyPublishesWhoWhatWhereAndWhen() throws Exception {
        OffsetDateTime before = OffsetDateTime.now();

        MvcResult refused = send(get("/api/finance/accounts").queryParam("phone", "841234567"), EMPLOYEE, ownCompany());

        PermissionDeniedEvent event = onlyDenial(refused, 403);
        assertThat(event.username()).isEqualTo(EMPLOYEE);
        assertThat(event.role()).isEqualTo("EMPLOYEE");
        assertThat(event.companyId()).isEqualTo(ownCompany());
        assertThat(event.method()).isEqualTo("GET");
        assertThat(event.path()).isEqualTo("/api/finance/accounts");
        assertThat(event.clientIp()).isEqualTo(CLIENT_IP);
        assertThat(event.occurredAt()).isBetween(before, OffsetDateTime.now());
    }

    @Test
    void thePermissionGuardPublishes() throws Exception {
        MvcResult refused = send(post(STOCK_LOCK).queryParam("companyId", String.valueOf(ownCompany()))
                .queryParam("locked", "true"), MANAGER, ownCompany());

        PermissionDeniedEvent event = onlyDenial(refused, 403);
        assertThat(event.username()).isEqualTo(MANAGER);
        assertThat(event.role()).isEqualTo("MANAGER");
        assertThat(event.companyId()).isEqualTo(ownCompany());
        assertThat(event.method()).isEqualTo("POST");
        assertThat(event.path()).isEqualTo(STOCK_LOCK);
    }

    @Test
    void segregationOfDutiesPublishes() throws Exception {
        MvcResult created = send(json(post(WASTE), wasteFor(ownCompany())), MANAGER, ownCompany());
        assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(200);
        String approval = WASTE + "/" + objectMapper.readTree(body(created)).get("id").asLong() + "/approve";

        MvcResult refused = send(json(post(approval), "{\"approved\":true,\"notes\":\"Conferido\"}"), MANAGER, ownCompany());

        PermissionDeniedEvent event = onlyDenial(refused, 403);
        assertThat(event.path()).isEqualTo(approval);
        assertThat(event.reason()).contains("Não pode aprovar um documento que criou");
    }

    /** The user has no profile there, so the role is empty and the company is the one they tried to enter. */
    @Test
    void enteringAnotherCompanyPublishes() throws Exception {
        MvcResult refused = send(get("/api/comercial/clients"), MANAGER, otherCompany());

        PermissionDeniedEvent event = onlyDenial(refused, 403);
        assertThat(event.username()).isEqualTo(MANAGER);
        assertThat(event.role()).isEmpty();
        assertThat(event.companyId()).isEqualTo(otherCompany());
    }

    @Test
    void namingAnotherCompanyInTheUrlPublishes() throws Exception {
        MvcResult refused = send(get("/api/comercial/clients").queryParam("companyId", String.valueOf(otherCompany())),
                MANAGER, ownCompany());

        PermissionDeniedEvent event = onlyDenial(refused, 403);
        assertThat(event.role()).isEqualTo("MANAGER");
        assertThat(event.companyId()).isEqualTo(ownCompany());
    }

    @Test
    void namingAnotherCompanyInTheBodyPublishes() throws Exception {
        MvcResult refused = send(json(post(WASTE), wasteFor(otherCompany())), MANAGER, ownCompany());

        assertThat(onlyDenial(refused, 400).path()).isEqualTo(WASTE);
    }

    @Test
    void openingADocumentOfAnotherCompanyPublishes() throws Exception {
        jdbc.update("insert into support_tickets (company_id, subject, status, priority, created_at) "
                + "values (?, 'Alheio', 'OPEN', 'NORMAL', current_timestamp)", otherCompany());
        long ticketId = jdbc.queryForObject("select max(id) from support_tickets", Long.class);

        MvcResult refused = send(get("/api/support/tickets/" + ticketId + "/messages"), MANAGER, ownCompany());

        assertThat(onlyDenial(refused, 400).reason()).isEqualTo("O pedido pertence a outra empresa.");
    }

    @Test
    void platformAndMonitoringRoutesPublish() throws Exception {
        MvcResult platform = send(get("/api/platform/companies"), MANAGER, null);
        PermissionDeniedEvent event = onlyDenial(platform, 403);
        assertThat(event.username()).isEqualTo(MANAGER);
        assertThat(event.companyId()).isNull();
        events.clear();

        MvcResult monitoring = send(get("/api/monitoring/tenants-health"), MANAGER, ownCompany());
        assertThat(onlyDenial(monitoring, 403).role()).isEqualTo("MANAGER");
    }

    @Test
    void acceptedRequestsAndOtherErrorsPublishNothing() throws Exception {
        assertThat(send(get("/api/comercial/clients"), MANAGER, ownCompany()).getResponse().getStatus()).isEqualTo(200);
        MvcResult blankSubject = send(json(post("/api/support/tickets"), "{\"subject\":\"\"}"), MANAGER, ownCompany());
        assertThat(blankSubject.getResponse().getStatus()).isEqualTo(400);
        MvcResult noCompany = send(get("/api/comercial/clients"), MANAGER, null);
        assertThat(noCompany.getResponse().getStatus()).isEqualTo(400);

        assertThat(denials()).isEmpty();
    }

    @Test
    void aFailingListenerDoesNotReachTheCaller() {
        PermissionDenialPublisher publisher = new PermissionDenialPublisher(event -> {
            throw new IllegalStateException("listener down");
        }, new ClientIpResolver(""));

        assertThatCode(() -> publisher.publish(new MockHttpServletRequest("GET", "/api/hr"), "Sem permissão."))
                .doesNotThrowAnyException();
    }

    private PermissionDeniedEvent onlyDenial(MvcResult refused, int status) throws Exception {
        assertThat(refused.getResponse().getStatus()).as(body(refused)).isEqualTo(status);
        assertThat(denials()).hasSize(1);
        PermissionDeniedEvent event = denials().get(0);
        assertThat(event.reason()).isEqualTo(objectMapper.readTree(body(refused)).get("message").asText());
        return event;
    }

    private List<PermissionDeniedEvent> denials() {
        return events.stream(PermissionDeniedEvent.class).toList();
    }

    /** Above the amount that is approved automatically, so it stays pending. */
    private String wasteFor(long companyId) {
        long warehouseId = jdbc.queryForObject("select min(id) from warehouses where company_id = ?", Long.class, ownCompany());
        long productId = jdbc.queryForObject("select id from products where sku = 'MER-ARROZ-5KG'", Long.class);
        return "{\"companyId\":%d,\"warehouseId\":%d,\"productId\":%d,\"quantity\":10,\"reason\":\"DAMAGED\",\"notes\":\"Sacos rasgados\"}"
                .formatted(companyId, warehouseId, productId);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String json) {
        return request.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private MvcResult send(MockHttpServletRequestBuilder request, String username, Long companyId) throws Exception {
        request.header("Authorization", "Bearer " + login(username)).with(http -> {
            http.setRemoteAddr(CLIENT_IP);
            return http;
        });
        if (companyId != null) {
            request.header("X-Company-Id", companyId.toString());
        }
        return mockMvc.perform(request).andReturn();
    }

    private String login(String username) throws Exception {
        PortalTwoFactorFixture.disable(jdbc, username);
        JsonNode session = objectMapper.readTree(body(mockMvc.perform(json(post("/api/auth/login"),
                "{\"username\":\"%s\",\"password\":\"password\"}".formatted(username))).andReturn()));
        return session.get("token").asText();
    }

    private static String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private long ownCompany() {
        return companyId(OWN_COMPANY);
    }

    private long otherCompany() {
        return companyId(OTHER_COMPANY);
    }

    private long companyId(String name) {
        return jdbc.queryForObject("select id from companies where name = ?", Long.class, name);
    }
}
