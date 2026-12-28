package mz.multicore.erp.modules.audit.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import mz.multicore.erp.architecture.events.PermissionDeniedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Harness AR-02, AR-03, AR-05 and AR-06 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4): a refused request ends up in the
 * audit trail with user, profile, company, method, path, reason, address and time, and without body, session or personal
 * data. The answer to the user is the same whether the record works or not. Only the administrator reads these entries.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:permission-denial-audit;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PermissionDenialAuditHttpScenarioTest {

    private static final String OWN_COMPANY = "Multicore Matola Lda";
    private static final String OTHER_COMPANY = "Multicore Moçambique Lda";
    private static final String EMPLOYEE = "maria";
    private static final String MANAGER = "joao";
    private static final String ADMIN = "ana";
    private static final String DENIALS = "/api/audit/permission-denials";
    private static final String ACCOUNTS = "/api/finance/accounts";
    private static final String CLIENT_IP = "203.0.113.7";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private PermissionDenialRecorder recorder;
    @Autowired private BreakableRecord breakableRecord;

    @BeforeEach
    void forgetEarlierRefusals() {
        breakableRecord.broken = false;
        recorder.recordRemaining();
        jdbc.update("delete from audit_logs where action = 'PERMISSION_DENIED'");
    }

    @Test
    @DisplayName("AR-02: a recusa fica na auditoria com utilizador, perfil, empresa, método, rota, motivo, IP e hora")
    void aRefusalIsRecordedWithWhoWhatWhereAndWhen() throws Exception {
        LocalDateTime before = LocalDateTime.now();
        String reason = refusalMessage(send(get(ACCOUNTS), EMPLOYEE, OWN_COMPANY));
        LocalDateTime after = LocalDateTime.now();
        assertThat(entries()).as("the minute is still counting").isEmpty();

        recorder.recordClosed(OffsetDateTime.now().plusMinutes(1));

        Map<String, Object> entry = onlyEntry();
        assertThat(entry.get("username")).isEqualTo(EMPLOYEE);
        assertThat(entry.get("company_id")).isEqualTo(companyId(OWN_COMPANY));
        assertThat(entry.get("ip_address")).isEqualTo(CLIENT_IP);
        assertThat(entry.get("details")).isEqualTo("GET " + ACCOUNTS + ". Perfil: Funcionário. Motivo: " + reason);
        assertThat(((Timestamp) entry.get("event_time")).toLocalDateTime())
                .isBetween(before.minusSeconds(1), after.plusSeconds(1));
    }

    @Test
    @DisplayName("AR-02: a mesma recusa repetida dá uma entrada com o número de repetições")
    void repetitionsAreRecordedInOneEntry() throws Exception {
        for (int i = 0; i < 3; i++) {
            send(get(ACCOUNTS), EMPLOYEE, OWN_COMPANY);
        }

        recorder.recordClosed(OffsetDateTime.now().plusMinutes(1));

        assertThat(onlyEntry().get("details").toString()).contains("Repetições no mesmo minuto: 2.");
    }

    @Test
    @DisplayName("AR-02: a tentativa de entrar noutra empresa fica no registo dessa empresa, sem perfil")
    void enteringAnotherCompanyIsRecordedInThatCompany() throws Exception {
        send(get("/api/comercial/clients"), MANAGER, OTHER_COMPANY);

        recorder.recordClosed(OffsetDateTime.now().plusMinutes(1));

        Map<String, Object> entry = onlyEntry();
        assertThat(entry.get("username")).isEqualTo(MANAGER);
        assertThat(entry.get("company_id")).isEqualTo(companyId(OTHER_COMPANY));
        assertThat(entry.get("details").toString()).contains("Perfil: sem perfil na empresa.");
    }

    @Test
    @DisplayName("AR-02: a hora gravada é a da primeira recusa e uma rota enorme não impede o registo")
    void theFirstTimeIsKeptAndALongPathStillFits() {
        OffsetDateTime first = OffsetDateTime.parse("2026-12-28T10:00:00+02:00");
        events.publishEvent(new PermissionDeniedEvent(EMPLOYEE, "SELLER", null, "GET", "/api/" + "x".repeat(3000),
                "Sem permissão.", CLIENT_IP, first));

        recorder.recordClosed(first.plusMinutes(1));

        Map<String, Object> entry = onlyEntry();
        assertThat(((Timestamp) entry.get("event_time")).toLocalDateTime())
                .isEqualTo(first.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime());
        assertThat(entry.get("details").toString()).endsWith("Perfil: Vendedor. Motivo: Sem permissão.");
    }

    @Test
    @DisplayName("AR-02: uma entrada que não se consegue gravar não faz perder as outras; ao encerrar grava as abertas")
    void aFailedEntryDoesNotLoseTheOthers() {
        OffsetDateTime now = OffsetDateTime.now();
        events.publishEvent(new PermissionDeniedEvent("x".repeat(300), "EMPLOYEE", null, "GET", ACCOUNTS,
                "Sem permissão.", CLIENT_IP, now));
        events.publishEvent(new PermissionDeniedEvent(EMPLOYEE, "EMPLOYEE", null, "GET", ACCOUNTS,
                "Sem permissão.", CLIENT_IP, now));

        recorder.recordRemaining();

        assertThat(onlyEntry().get("username")).isEqualTo(EMPLOYEE);
    }

    @Test
    @DisplayName("AR-03: não grava o corpo, os parâmetros, a sessão nem o utilizador indicado na rota")
    void bodyParametersTokenAndPersonalPathValuesAreNotRecorded() throws Exception {
        MvcResult refused = send(post("/api/users/carla.sitoe@exemplo.co.mz/reset-password").queryParam("phone", "841234567")
                .contentType(MediaType.APPLICATION_JSON).content("{\"newPassword\":\"Segredo#2026\"}"), MANAGER, OWN_COMPANY);
        refusalMessage(refused);

        recorder.recordClosed(OffsetDateTime.now().plusMinutes(1));

        String token = refused.getRequest().getHeader("Authorization").substring("Bearer ".length());
        assertThat(onlyEntry().values().toString()).contains("POST /api/users/{username}/reset-password.")
                .doesNotContain("carla", "exemplo.co.mz", "841234567", "phone", "Segredo", "newPassword", token);
    }

    @Test
    @DisplayName("AR-03: um código de vale na rota não é gravado")
    void codesInThePathAreNotRecorded() throws Exception {
        assertThat(recordedDetailsOf("/api/pos/vouchers/VALE-7K2M")).startsWith("GET /api/pos/vouchers/{code}.");
    }

    @Test
    @DisplayName("AR-03: o número interno do documento fica no registo")
    void numericIdentifiersAreKept() throws Exception {
        assertThat(recordedDetailsOf("/api/comercial/invoices/57")).startsWith("GET /api/comercial/invoices/57.");
    }

    @Test
    @DisplayName("AR-03: texto escrito no lugar do número do documento não é gravado")
    void textInPlaceOfAnIdentifierIsNotRecorded() throws Exception {
        assertThat(recordedDetailsOf("/api/comercial/invoices/carla-sitoe/installments"))
                .startsWith("GET /api/comercial/invoices/{invoiceId}/installments.");
    }

    @Test
    @DisplayName("AR-03: numa rota que não existe, o texto escrito no endereço não é gravado")
    void unknownRoutesAreRecordedWithoutTheirText() throws Exception {
        assertThat(recordedDetailsOf("/api/finance/carla.sitoe@exemplo.co.mz/841234567")).startsWith("GET /api/**.")
                .contains("a tesouraria").doesNotContain("carla", "841234567");
    }

    @Test
    @DisplayName("AR-05: a recusa pela rota responde o mesmo com o registo a funcionar ou avariado")
    void theRouteRefusalAnswerDoesNotChange() throws Exception {
        assertSameAnswer(() -> get(ACCOUNTS), EMPLOYEE, OWN_COMPANY, 403, """
                {"code":"PERMISSION_DENIED",
                 "message":"Sem permissão. O seu perfil não pode ver a tesouraria. Peça a um Gestor ou Administrador."}""");
    }

    @Test
    @DisplayName("AR-05: a recusa ao entrar noutra empresa ou na plataforma responde o mesmo")
    void theCompanyAndPlatformRefusalAnswersDoNotChange() throws Exception {
        assertSameAnswer(() -> get("/api/comercial/clients"), MANAGER, OTHER_COMPANY, 403, """
                {"code":"FORBIDDEN","message":"O utilizador não tem acesso à empresa seleccionada."}""");
        assertSameAnswer(() -> get("/api/platform/companies"), MANAGER, OWN_COMPANY, 403, """
                {"code":"FORBIDDEN","message":"Acesso restrito ao administrador da plataforma."}""");
    }

    @Test
    @DisplayName("AR-05: a recusa decidida no serviço responde o mesmo, com 403 pelo perfil e 400 por outra empresa")
    void theServiceRefusalAnswersDoNotChange() throws Exception {
        String ownCompanyId = companyId(OWN_COMPANY).toString();
        assertSameAnswer(() -> post("/api/inventory/stock-count-lock").queryParam("companyId", ownCompanyId)
                .queryParam("locked", "true"), MANAGER, OWN_COMPANY, 403, """
                {"status":403,"error":"Forbidden",
                 "message":"Sem permissão. O seu perfil não pode trancar o stock. Peça a um Administrador."}""");

        jdbc.update("insert into support_tickets (company_id, subject, status, priority, created_at) "
                + "values (?, 'Alheio', 'OPEN', 'NORMAL', current_timestamp)", companyId(OTHER_COMPANY));
        Long ticketId = jdbc.queryForObject("select max(id) from support_tickets", Long.class);
        assertSameAnswer(() -> get("/api/support/tickets/" + ticketId + "/messages"), MANAGER, OWN_COMPANY, 400, """
                {"status":400,"error":"Business Rule Violation","message":"O pedido pertence a outra empresa."}""");
    }

    @Test
    @DisplayName("AR-06: o Administrador consulta só as recusas da empresa activa, com pesquisa")
    void theAdministratorReadsTheRefusalsOfTheActiveCompany() throws Exception {
        insertEntry(OWN_COMPANY, "PERMISSION_DENIED", "GET /api/finance/accounts.");
        insertEntry(OTHER_COMPANY, "PERMISSION_DENIED", "GET /api/hr/employees.");

        assertThat(items(get(DENIALS), ADMIN)).singleElement().satisfies(entry -> {
            assertThat(entry.get("action").asText()).isEqualTo("PERMISSION_DENIED");
            assertThat(entry.get("details").asText()).contains(ACCOUNTS);
        });
        assertThat(items(get(DENIALS).param("q", "FINANCE"), ADMIN)).hasSize(1);
        assertThat(items(get(DENIALS).param("q", "employees"), ADMIN)).isEmpty();
    }

    @Test
    @DisplayName("AR-06: o Gestor não consulta as recusas e a mensagem diz a quem pedir")
    void theManagerCannotReadTheRefusals() throws Exception {
        assertThat(refusalMessage(send(get(DENIALS), MANAGER, OWN_COMPANY)))
                .isEqualTo("Sem permissão. O seu perfil não pode ver as recusas de permissão. Peça a um Administrador.");
    }

    @Test
    @DisplayName("AR-06: na auditoria geral o Gestor vê tudo menos as recusas; o Administrador vê também as recusas")
    void theGeneralTrailHidesTheRefusalsFromTheManager() throws Exception {
        insertEntry(OWN_COMPANY, "PERMISSION_DENIED", "GET /api/finance/accounts. FT-2099/1");
        insertEntry(OWN_COMPANY, "INVOICE_ISSUE", "Fatura FT-2099/1 emitida.");
        List<Supplier<MockHttpServletRequestBuilder>> readings = List.of(
                () -> get("/api/audit/logs"),
                () -> get("/api/audit/logs/page").param("q", "ft-2099/1"),
                () -> get("/api/audit/logs/reference").param("ref", "FT-2099/1"));

        for (Supplier<MockHttpServletRequestBuilder> reading : readings) {
            assertThat(items(reading.get(), MANAGER)).extracting(entry -> entry.get("action").asText())
                    .contains("INVOICE_ISSUE").doesNotContain("PERMISSION_DENIED");
            assertThat(items(reading.get(), ADMIN)).extracting(entry -> entry.get("action").asText())
                    .contains("INVOICE_ISSUE", "PERMISSION_DENIED");
        }
        JsonNode page = objectMapper.readTree(body(send(
                get("/api/audit/logs/page").param("q", "permission_denied"), MANAGER, OWN_COMPANY)));
        assertThat(page.get("totalElements").asLong()).as("the total must not reveal them either").isZero();
    }

    /** The entries of a plain list or of a page. */
    private List<JsonNode> items(MockHttpServletRequestBuilder request, String username) throws Exception {
        MvcResult result = send(request, username, OWN_COMPANY);
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        JsonNode answer = objectMapper.readTree(body(result));
        List<JsonNode> items = new ArrayList<>();
        (answer.isArray() ? answer : answer.get("items")).forEach(items::add);
        return items;
    }

    private void insertEntry(String company, String action, String details) {
        jdbc.update("insert into audit_logs (event_time, username, company_id, action, details) "
                + "values (current_timestamp, ?, ?, ?, ?)", EMPLOYEE, companyId(company), action, details);
    }

    /** The expected answers are written out, so a change of status, code or message fails even if both runs agree. */
    private void assertSameAnswer(Supplier<MockHttpServletRequestBuilder> request, String username, String company,
                                  int status, String expectedBody) throws Exception {
        for (boolean broken : new boolean[]{false, true}) {
            breakableRecord.broken = broken;
            MvcResult refused = send(request.get(), username, company);

            assertThat(refused.getResponse().getStatus()).as("record broken: %s", broken).isEqualTo(status);
            assertThat(refused.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
            ObjectNode answer = (ObjectNode) objectMapper.readTree(body(refused));
            answer.remove("timestamp");
            assertThat(answer).as("record broken: %s", broken).isEqualTo(objectMapper.readTree(expectedBody));
        }
    }

    private String recordedDetailsOf(String refusedPath) throws Exception {
        refusalMessage(send(get(refusedPath), EMPLOYEE, OWN_COMPANY));
        recorder.recordClosed(OffsetDateTime.now().plusMinutes(1));
        return onlyEntry().get("details").toString();
    }

    private Map<String, Object> onlyEntry() {
        List<Map<String, Object>> entries = entries();
        assertThat(entries).hasSize(1);
        return entries.get(0);
    }

    private List<Map<String, Object>> entries() {
        return jdbc.queryForList("select * from audit_logs where action = 'PERMISSION_DENIED'");
    }

    private String refusalMessage(MvcResult refused) throws Exception {
        assertThat(refused.getResponse().getStatus()).as(body(refused)).isEqualTo(403);
        return objectMapper.readTree(body(refused)).get("message").asText();
    }

    private MvcResult send(MockHttpServletRequestBuilder request, String username, String company) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + login(username))
                .header("X-Company-Id", companyId(company))
                .with(http -> {
                    http.setRemoteAddr(CLIENT_IP);
                    return http;
                })).andReturn();
    }

    private String login(String username) throws Exception {
        JsonNode session = objectMapper.readTree(body(mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"password\"}".formatted(username))).andReturn()));
        return session.get("token").asText();
    }

    private static String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private Long companyId(String name) {
        return jdbc.queryForObject("select id from companies where name = ?", Long.class, name);
    }

    /** Runs before the real recorder and, when broken, fails as a faulty audit trail would. */
    @TestConfiguration
    static class BreakableRecord {

        private volatile boolean broken;

        @EventListener
        @Order(Ordered.HIGHEST_PRECEDENCE)
        public void onDenied(PermissionDeniedEvent denial) {
            if (broken) {
                throw new IllegalStateException("audit trail down");
            }
        }
    }
}
