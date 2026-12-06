package mz.multicore.erp.modules.licensing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Decision 2026-12-03: the license applies to the API too. Until a manager accepts the license in force, the
 * company's API is refused; the license itself can still be read and accepted.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:license-gate;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "license.enforce-api=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LicenseApiGateHttpIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper om;

    @Test
    void apiIsRefusedUntilTheLicenseIsAccepted() throws Exception {
        JsonNode login = om.readTree(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"password\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String token = login.get("token").asText();
        String companyId = login.get("companies").get(0).get("id").asText();

        mockMvc.perform(auth(get("/api/comercial/clients"), token, companyId)).andExpect(status().isForbidden());

        JsonNode terms = om.readTree(mockMvc.perform(auth(get("/api/license/current"), token, companyId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        mockMvc.perform(auth(post("/api/license/accept"), token, companyId).contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(java.util.Map.of("version", terms.get("version").asText(),
                                "sha256", terms.get("sha256").asText(), "authorizedRepresentative", true,
                                "declaration", "Declaro que tenho poderes para representar a empresa."))))
                .andExpect(status().isOk());

        mockMvc.perform(auth(get("/api/comercial/clients"), token, companyId)).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, String token, String companyId) {
        return req.header("Authorization", "Bearer " + token).header("X-Company-Id", companyId);
    }
}
