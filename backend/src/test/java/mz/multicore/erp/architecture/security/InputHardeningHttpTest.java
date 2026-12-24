package mz.multicore.erp.architecture.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The global input limits answer before any business code: size, nesting, numbers and control characters. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:input-hardening;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InputHardeningHttpTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void oversizedSignInBodyIsRefusedWith413() throws Exception {
        String big = "a".repeat((int) RequestBodyLimitFilter.MAX_AUTH_BODY_BYTES);
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + big + "\",\"password\":\"x\"}"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"))
                .andExpect(jsonPath("$.message").value(containsString("64 KB")));
    }

    @Test
    void oversizedBodyElsewhereIsRefusedBeforeAuthentication() throws Exception {
        byte[] body = new byte[(int) RequestBodyLimitFilter.MAX_BODY_BYTES + 1];
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void controlCharactersAreRemovedFromText() throws Exception {
        // "ana" with a null byte and a bell inside still signs in as ana: the characters never reach the service.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"a\\u0000n\\u0007a\",\"password\":\"password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana"));
    }

    @Test
    void deeplyNestedJsonIsRefused() throws Exception {
        String nested = "[".repeat(200) + "]".repeat(200);
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":" + nested + ",\"password\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void absurdlyLongNumberIsRefused() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"x\",\"totpCode\":" + "9".repeat(500) + "}"))
                .andExpect(status().isBadRequest());
    }
}
