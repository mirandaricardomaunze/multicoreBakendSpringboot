package mz.multicore.erp.desktop.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Flow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Login sequence of the desktop against a scripted server. A TOTP code is spent once accepted (SC-25, SC-26), so the
 * client must never send the same code to a second login: after the setup or a password change it asks for the next.
 * See docs/SEGURANCA_CONTAS_E_SEGREDOS_SPEC.md, SC-36.
 */
class AuthApiClientTest {

    private static final String CHALLENGE = "{\"username\":\"admin\",\"companies\":[],\"twoFactorRequired\":true}";
    private static final String FULL = "{\"token\":\"full\",\"expiresAt\":\"2030-01-01T00:00:00Z\",\"username\":\"admin\","
            + "\"displayName\":\"Admin\",\"companies\":[{\"id\":7,\"name\":\"Teste\",\"role\":\"ADMIN\"}]}";

    private final List<String> requests = new ArrayList<>();
    private final Deque<String> answers = new ArrayDeque<>();

    @Test
    @DisplayName("SC-36: Primeiro login de administrador pede o código seguinte depois da configuração")
    void firstAdminLoginAsksForTheNextCodeAfterTheSetup() throws Exception {
        script("{\"token\":\"restricted\",\"username\":\"admin\",\"companies\":[],\"twoFactorSetupRequired\":true}",
                "{\"secret\":\"ABC\",\"otpauthUri\":\"otpauth://totp/x\"}", "", CHALLENGE, FULL);

        DesktopSession session = client().login("admin", "senha", prompts("111111", null, "222222"));

        assertEquals("full", session.token());
        assertEquals(List.of("/api/auth/login", "/api/auth/2fa/setup", "/api/auth/2fa/confirm{\"code\":\"111111\"}",
                "/api/auth/login", "/api/auth/login"), paths());
        assertFalse(logins().stream().anyMatch(body -> body.contains("111111")), "setup code reused at login");
        assertTrue(logins().get(2).contains("\"totpCode\":\"222222\""));
    }

    @Test
    @DisplayName("SC-36: Troca de senha com 2FA pede o código seguinte")
    void passwordChangeWithTwoFactorAsksForTheNextCode() throws Exception {
        script(CHALLENGE, "{\"token\":\"restricted\",\"username\":\"admin\",\"companies\":[],\"passwordChangeRequired\":true}", "",
                CHALLENGE, FULL);

        DesktopSession session = client().login("admin", "senha", prompts(null, "nova-senha-longa", "111111", "222222"));

        assertEquals("full", session.token());
        List<String> logins = logins();
        assertEquals(4, logins.size());
        assertEquals(1, logins.stream().filter(body -> body.contains("111111")).count(), "code sent twice");
        assertTrue(logins.get(3).contains("\"password\":\"nova-senha-longa\""));
        assertTrue(logins.get(3).contains("\"totpCode\":\"222222\""));
    }

    private AuthApiClient client() throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.send(any(HttpRequest.class), any())).thenAnswer(call -> {
            HttpRequest request = call.getArgument(0);
            requests.add(request.uri().getPath() + body(request));
            return response(answers.removeFirst());
        });
        DesktopApiConfig config = new DesktopApiConfig("https://test.local");
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        return new AuthApiClient(config, session -> new DesktopApiClient(config, session, http, mapper));
    }

    private void script(String... bodies) {
        answers.addAll(List.of(bodies));
    }

    private List<String> paths() {
        return requests.stream()
                .map(r -> r.startsWith("/api/auth/2fa/confirm") ? r : r.replaceAll("(\\{.*|null)$", ""))
                .toList();
    }

    private List<String> logins() {
        return requests.stream().filter(r -> r.startsWith("/api/auth/login")).toList();
    }

    /** @param codes what the phone shows at each code prompt, in order: every prompt reads a new one */
    private static AuthApiClient.SecurityPrompts prompts(String setupCode, String newPassword, String... codes) {
        Deque<String> phone = new ArrayDeque<>(List.of(codes));
        return new AuthApiClient.SecurityPrompts() {
            @Override public String twoFactorCode() { return phone.removeFirst(); }
            @Override public String newPassword() { return newPassword; }
            @Override public String setupCode(String secret) { return setupCode; }
        };
    }

    @SuppressWarnings("unchecked")
    private static HttpResponse<String> response(String body) {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(body);
        return response;
    }

    private static String body(HttpRequest request) {
        return request.bodyPublisher().map(publisher -> {
            StringBuilder out = new StringBuilder();
            publisher.subscribe(new Flow.Subscriber<>() {
                @Override public void onSubscribe(Flow.Subscription s) { s.request(Long.MAX_VALUE); }
                @Override public void onNext(ByteBuffer item) { out.append(StandardCharsets.UTF_8.decode(item)); }
                @Override public void onError(Throwable throwable) { }
                @Override public void onComplete() { }
            });
            return out.toString();
        }).orElse("");
    }
}
