package mz.multicore.erp.desktop.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Contract test of the HTTP layer shared by ALL typed desktop clients
 * ({@link DesktopApiClient}). It neither starts Spring nor uses the network — the {@link HttpClient} is mocked.
 * See DESKTOP_THIN_CLIENT_HARNESS (TC-01..05).
 */
class DesktopApiClientTest {

    private HttpClient httpClient;
    private DesktopApiClient client;      // with an active session (token + company)
    private DesktopApiClient anonymous;   // sem sessão (fluxo de login)

    @BeforeEach
    void setUp() {
        httpClient = mock(HttpClient.class);
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        DesktopApiConfig config = new DesktopApiConfig("https://test.local");

        DesktopSession session = new DesktopSession("tok-123", Instant.now().plusSeconds(3600),
                "ana", "Ana", false, List.of(new DesktopSession.CompanyAccess(7L, "ACME", "ADMIN")));
        session.selectCompany(7L);

        client = new DesktopApiClient(config, session, httpClient, mapper);
        anonymous = new DesktopApiClient(config, null, httpClient, mapper);
    }

    @SuppressWarnings("unchecked")
    private void stubResponse(int status, String body) throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
    }

    private HttpRequest captureRequest() throws Exception {
        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());
        return captor.getValue();
    }

    // TC-01 — GET carries token + company in the headers and parses the body.
    @Test
    void get_sendsAuthAndCompanyHeaders_andParsesBody() throws Exception {
        stubResponse(200, "{\"id\":1,\"name\":\"Ana\"}");

        Sample result = client.get("/api/x/1", Sample.class);

        assertEquals(1, result.id());
        assertEquals("Ana", result.name());
        HttpRequest req = captureRequest();
        assertEquals("https://test.local/api/x/1", req.uri().toString());
        assertEquals("GET", req.method());
        assertEquals("Bearer tok-123", req.headers().firstValue("Authorization").orElse(null));
        assertEquals("7", req.headers().firstValue("X-Company-Id").orElse(null));
    }

    // TC-02 — getList parseia um array JSON.
    @Test
    void getList_parsesJsonArray() throws Exception {
        stubResponse(200, "[{\"id\":1,\"name\":\"A\"},{\"id\":2,\"name\":\"B\"}]");

        List<Sample> result = client.getList("/api/x", Sample.class);

        assertEquals(2, result.size());
        assertEquals("B", result.get(1).name());
    }

    // TC-03 — POST usa o método POST e Content-Type JSON, e parseia a resposta.
    @Test
    void post_usesPostMethod_andParsesResponse() throws Exception {
        stubResponse(200, "{\"id\":9,\"name\":\"Nova\"}");

        Sample result = client.post("/api/x", new Sample(0, "Nova"), Sample.class);

        assertEquals(9, result.id());
        HttpRequest req = captureRequest();
        assertEquals("POST", req.method());
        assertEquals("application/json", req.headers().firstValue("Content-Type").orElse(null));
    }

    // TC-04 — a non-2xx response becomes ApiClientException with the server's message.
    @Test
    void nonSuccess_throwsApiClientExceptionWithServerMessage() throws Exception {
        stubResponse(400, "{\"message\":\"Regra de negócio violada.\"}");

        ApiClientException ex = assertThrows(ApiClientException.class,
                () -> client.get("/api/x/1", Sample.class));
        assertTrue(ex.getMessage().contains("Regra de negócio violada."));
        assertEquals(400, ex.getStatusCode());
    }

    // TC-05 — without a session (login) no Authorization header is sent.
    @Test
    void noSession_omitsAuthorizationHeader() throws Exception {
        stubResponse(200, "{\"id\":1,\"name\":\"X\"}");

        anonymous.get("/api/public", Sample.class);

        HttpRequest req = captureRequest();
        assertTrue(req.headers().firstValue("Authorization").isEmpty());
    }

    // TC-06 — the production bundle needs the JSR-310 module to interpret the login expiry.
    @Test
    void get_parsesJavaTimeInstant_usedByLoginResponse() throws Exception {
        stubResponse(200, "{\"expiresAt\":\"2026-08-29T03:34:43.054107300Z\"}");

        LoginExpiry result = anonymous.get("/api/auth/sample", LoginExpiry.class);

        assertEquals(Instant.parse("2026-08-29T03:34:43.054107300Z"), result.expiresAt());
    }

    @SuppressWarnings("unchecked")
    private void stubBytes(int status, byte[] body) throws Exception {
        HttpResponse<byte[]> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
    }

    // TC-07 — postForList parseia um array JSON devolvido por um POST.
    @Test
    void postForList_parsesJsonArray_fromPost() throws Exception {
        stubResponse(200, "[{\"id\":1,\"name\":\"A\"},{\"id\":2,\"name\":\"B\"}]");

        List<Sample> result = client.postForList("/api/x/process", null, Sample.class);

        assertEquals(2, result.size());
        assertEquals("POST", captureRequest().method());
    }

    // TC-08 — getBytes devolve o corpo binário (PDF) e pede Accept: application/pdf.
    @Test
    void getBytes_returnsBinaryBody_withPdfAccept() throws Exception {
        byte[] pdf = {0x25, 0x50, 0x44, 0x46}; // "%PDF"
        stubBytes(200, pdf);

        byte[] result = client.getBytes("/api/print/payslip/9");

        assertArrayEquals(pdf, result);
        HttpRequest req = captureRequest();
        assertEquals("GET", req.method());
        assertTrue(req.headers().allValues("Accept").contains("application/pdf"));
    }

    // SE-01/SE-02 — 401 with a session: session-ended message and a single notice per token.
    @Test
    void unauthorizedWithSession_reportsExpiryOnce_andExplains() throws Exception {
        java.util.concurrent.atomic.AtomicInteger notices = new java.util.concurrent.atomic.AtomicInteger();
        SessionExpiry.onExpired(notices::incrementAndGet);
        try {
            stubResponse(401, "{\"status\":401,\"error\":\"Unauthorized\"}");

            ApiClientException first = assertThrows(ApiClientException.class, () -> client.get("/api/a", Sample.class));
            assertThrows(ApiClientException.class, () -> client.getList("/api/b", Sample.class));

            assertEquals(401, first.getStatusCode());
            assertEquals(SessionExpiry.MESSAGE, first.getMessage());
            assertEquals(1, notices.get(), "vários pedidos falhados não podem abrir vários avisos");
        } finally {
            SessionExpiry.onExpired(null);
        }
    }

    // SE-03 — 401 without a session (login) keeps the server's message and does not force logout.
    @Test
    void unauthorizedWithoutSession_keepsServerMessage() throws Exception {
        java.util.concurrent.atomic.AtomicInteger notices = new java.util.concurrent.atomic.AtomicInteger();
        SessionExpiry.onExpired(notices::incrementAndGet);
        try {
            stubResponse(401, "{\"message\":\"Utilizador ou senha inválidos.\"}");

            ApiClientException ex = assertThrows(ApiClientException.class,
                    () -> anonymous.post("/api/auth/login", null, Sample.class));

            assertEquals("Utilizador ou senha inválidos.", ex.getMessage());
            assertEquals(0, notices.get());
        } finally {
            SessionExpiry.onExpired(null);
        }
    }

    // A document request that fails shows the server's message, not a generic one.
    @Test
    void getBytes_failure_showsServerMessage() throws Exception {
        stubBytes(400, "{\"message\":\"Sessão de caixa não encontrada.\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        ApiClientException ex = assertThrows(ApiClientException.class, () -> client.getBytes("/api/print/pos-z-report/0"));

        assertEquals("Sessão de caixa não encontrada.", ex.getMessage());
        assertEquals(400, ex.getStatusCode());
    }

    // Without a JSON body (for example a proxy error page) the generic document message stays.
    @Test
    void postForBytes_failureWithoutJson_keepsGenericMessage() throws Exception {
        stubBytes(502, "<html>Bad Gateway</html>".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        ApiClientException ex = assertThrows(ApiClientException.class, () -> client.postForBytes("/api/print/x", null));

        assertEquals("O servidor recusou o pedido de documento.", ex.getMessage());
    }

    record Sample(long id, String name) {}
    record LoginExpiry(Instant expiresAt) {}
}
