package mz.multicore.erp.architecture.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.pos.dto.MobilePaymentProvider;
import mz.multicore.erp.modules.pos.model.MobilePaymentTransaction;
import mz.multicore.erp.modules.pos.repository.MobilePaymentRepository;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Validates end to end, through the HTTP API, the three security layers of spec §9:
 * token required (401), company validated by access (403) and role in the Service for
 * sensitive operations (invoicing requires MANAGER/ADMIN). Closes the harness item "login, tenant and
 * roles tested through the API".
 *
 * Seeded users (DataLoader): maria=EMPLOYEE (PT only), joao=MANAGER (PT),
 * ana=ADMIN (PT+MZ). Password "password".
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:security-api;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "management.endpoints.web.exposure.include=health,info,metrics,prometheus"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityApiIntegrationTest {

    private static final String PT_TAX_ID = "401982736"; // Multicore Matola Lda (demo)
    private static final String MZ_TAX_ID = "400123456";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private MobilePaymentRepository mobilePaymentRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void ensureSeller() {
        var company = companyRepository.findAll().stream()
                .filter(c -> PT_TAX_ID.equals(c.getTaxId()))
                .findFirst().orElseThrow();
        AppUser seller = appUserRepository.findByUsername("vendedor-api").orElseGet(AppUser::new);
        seller.setUsername("vendedor-api");
        seller.setName("Vendedor API");
        seller.setPassword(passwordEncoder.encode("password"));
        seller.setRole("SELLER");
        seller.setActive(true);
        seller.grantCompany(company, "SELLER");
        appUserRepository.save(seller);
    }

    @Test
    void endpointProtegido_semToken_retorna401() throws Exception {
        mockMvc.perform(get("/api/comercial/clients"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void actuatorHealthRemainsPublicButMetricsRejectRemoteRequests() throws Exception {
        String token = login("ana");
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/actuator/metrics")
                        .with(request -> {
                            request.setRemoteAddr("127.0.0.1");
                            return request;
                        }))
                .andExpect(status().isOk());
        mockMvc.perform(get("/actuator/metrics")
                        .header("Authorization", "Bearer " + token)
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.50");
                            return request;
                        }))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/prometheus")
                        .header("Authorization", "Bearer " + token)
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.50");
                            return request;
                        }))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownRoutesRejectRequests() throws Exception {
        mockMvc.perform(get("/unclassified-route"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/unclassified-route")
                        .header("Authorization", "Bearer " + login("ana")))
                .andExpect(status().isForbidden());
    }

    @Test
    void empresaSemAcesso_retorna403() throws Exception {
        String token = login("maria"); // maria only has access to the PT company
        mockMvc.perform(get("/api/comercial/clients")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId(MZ_TAX_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void employee_aoFaturar_eBloqueadoPelaPermissao() throws Exception {
        String token = login("maria"); // EMPLOYEE
        mockMvc.perform(post("/api/comercial/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId(PT_TAX_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invoiceBody(companyId(PT_TAX_ID))))
                .andExpect(status().isForbidden());
    }

    @Test
    void employee_naoAcedeAreaFinanceira() throws Exception {
        String token = login("maria");
        mockMvc.perform(get("/api/finance/accounts")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId(PT_TAX_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void seller_acedeClientesMasNaoFinancas() throws Exception {
        String token = login("vendedor-api");
        String companyId = companyId(PT_TAX_ID);
        mockMvc.perform(get("/api/comercial/clients")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/finance/accounts")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isForbidden());
    }

    @Test
    void manager_acedeAreaFinanceiraMasNaoGereUtilizadores() throws Exception {
        String token = login("joao");
        String companyId = companyId(PT_TAX_ID);
        mockMvc.perform(get("/api/finance/accounts")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_aoFaturar_passaAPermissao() throws Exception {
        String token = login("ana"); // ADMIN — passa a guarda de role
        // Nonexistent data: fails further on ("Cliente não encontrado"), NOT because of permission.
        mockMvc.perform(post("/api/comercial/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId(PT_TAX_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invoiceBody(companyId(PT_TAX_ID))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", not(containsString("perfil"))))
                .andExpect(jsonPath("$.message", containsString("Cliente")));
    }

    @Test
    void tenantDaQueryDiferenteDoCabecalho_eBloqueado() throws Exception {
        String token = login("ana");
        mockMvc.perform(get("/api/comercial/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId(PT_TAX_ID))
                        .param("companyId", companyId(MZ_TAX_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void mobilePaymentStatusWithoutCompanyParameterCannotReadAnotherTenant() throws Exception {
        MobilePaymentTransaction transaction = new MobilePaymentTransaction();
        transaction.setCompanyId(Long.valueOf(companyId(MZ_TAX_ID)));
        transaction.setTransactionId("TX-EMOLA-CROSS-TENANT-TEST");
        transaction.setProvider(MobilePaymentProvider.EMOLA);
        transaction.setPhoneNumber("861234567");
        transaction.setAmount(new BigDecimal("25.00"));
        mobilePaymentRepository.saveAndFlush(transaction);

        String token = login("ana");
        mockMvc.perform(get("/api/pos/mobile-payment/TX-EMOLA-CROSS-TENANT-TEST/status")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId(PT_TAX_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("não encontrada")));
    }

    @Test
    void tenantDoCorpoDiferenteDoCabecalho_eBloqueadoAntesDoService() throws Exception {
        String token = login("ana");
        mockMvc.perform(post("/api/comercial/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId(PT_TAX_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invoiceBody(companyId(MZ_TAX_ID))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("outra empresa")));
    }

    @Test
    void campoJsonDesconhecido_eRejeitado() throws Exception {
        String token = login("ana");
        String body = invoiceBody(companyId(PT_TAX_ID)).replace(
                "\"warehouseId\": 999999,",
                "\"warehouseId\": 999999, \"status\": \"PAID\",");
        mockMvc.perform(post("/api/comercial/invoices")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Company-Id", companyId(PT_TAX_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("corpo do pedido")));
    }

    // ────────────────────────── helpers ──────────────────────────

    private String invoiceBody(String companyId) {
        return String.format("""
                {
                  "clientId": 999999,
                  "companyId": %s,
                  "warehouseId": 999999,
                  "lines": [ { "productId": 999999, "quantity": 1, "taxRate": 0.16 } ]
                }
                """, companyId);
    }

    private String login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"username\":\"%s\",\"password\":\"password\"}", username)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(body);
        return node.get("token").asText();
    }

    private String companyId(String taxId) {
        return companyRepository.findAll().stream()
                .filter(c -> taxId.equals(c.getTaxId()))
                .findFirst()
                .orElseThrow()
                .getId()
                .toString();
    }
}
