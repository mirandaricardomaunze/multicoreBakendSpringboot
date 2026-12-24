package mz.multicore.erp.desktop.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

public class DesktopApiClient {

    /** Without the server address: whoever is at the counter does not need to see it, and it should not be exposed. */
    public static final String UNREACHABLE_MESSAGE =
            "Não foi possível ligar ao servidor. Verifique a ligação à internet e tente novamente.";

    private final DesktopApiConfig config;
    private final DesktopSession session;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public DesktopApiClient(DesktopApiConfig config, DesktopSession session) {
        this(config, session, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
                new ObjectMapper().findAndRegisterModules());
    }

    DesktopApiClient(DesktopApiConfig config, DesktopSession session, HttpClient httpClient,
                     ObjectMapper objectMapper) {
        this.config = config;
        this.session = session;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public <T> T get(String path, Class<T> responseType) {
        return send(request(path).GET().build(), responseType);
    }

    public <T> List<T> getList(String path, Class<T> elementType) {
        try {
            HttpResponse<String> response = sendRaw(request(path).GET().build());
            return objectMapper.readValue(response.body(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, elementType));
        } catch (IOException ex) {
            throw new ApiClientException("O servidor devolveu dados num formato inválido.", ex);
        }
    }

    /**
     * GET of a generic response with a type parameter — the case of
     * {@code PageResponse<XxxDTO>}, which {@code Class<T>} cannot express (type erasure:
     * Jackson would deserialise the elements into {@code LinkedHashMap}).
     */
    public <T> T getGeneric(String path, Class<?> rawType, Class<?> elementType) {
        try {
            HttpResponse<String> response = sendRaw(request(path).GET().build());
            return objectMapper.readValue(response.body(),
                    objectMapper.getTypeFactory().constructParametricType(rawType, elementType));
        } catch (IOException ex) {
            throw new ApiClientException("O servidor devolveu dados num formato inválido.", ex);
        }
    }

    public <T> T post(String path, Object body, Class<T> responseType) {
        return send(request(path)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(writeJson(body)))
                .build(), responseType);
    }

    public void post(String path, Object body) {
        post(path, body, Void.class);
    }

    public <T> T put(String path, Object body, Class<T> responseType) {
        return send(request(path)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(writeJson(body)))
                .build(), responseType);
    }

    public <T> T patch(String path, Object body, Class<T> responseType) {
        return send(request(path)
                .header("Content-Type", "application/json")
                .method("PATCH", body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(writeJson(body)))
                .build(), responseType);
    }

    public void delete(String path) {
        send(request(path).DELETE().build(), Void.class);
    }

    public <T> List<T> postForList(String path, Object body, Class<T> elementType) {
        try {
            HttpResponse<String> response = sendRaw(request(path)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(writeJson(body)))
                    .build());
            return objectMapper.readValue(response.body(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, elementType));
        } catch (IOException ex) {
            throw new ApiClientException("O servidor devolveu dados num formato inválido.", ex);
        }
    }

    /** POST de bytes crus (ex.: imagem de produto) como application/octet-stream. */
    public void postBytes(String path, byte[] body) {
        sendRaw(request(path)
                .header("Content-Type", "application/octet-stream")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build());
    }

    /** POST de bytes crus (ex.: um ficheiro CSV) com resposta JSON. */
    public <T> T postBytes(String path, byte[] body, Class<T> responseType) {
        return send(request(path)
                .header("Content-Type", "application/octet-stream")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build(), responseType);
    }

    /** GET que devolve bytes — ex.: os PDFs de {@code /api/print/**}. */
    public byte[] getBytes(String path) {
        return getBytes(path, "application/pdf");
    }

    /** GET that returns bytes of the type given in {@code accept} (e.g. {@code text/csv}). */
    public byte[] getBytes(String path, String accept) {
        HttpRequest httpRequest = request(path).header("Accept", accept).GET().build();
        try {
            HttpResponse<byte[]> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 401) {
                throw sessionExpired("O servidor recusou o pedido de documento.");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ApiClientException(response.statusCode(), documentErrorMessage(response.body()));
            }
            return response.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiClientException("A comunicação com o servidor foi interrompida.", ex);
        } catch (IOException ex) {
            throw new ApiClientException("Não foi possível obter o documento do servidor.", ex);
        }
    }

    public byte[] postForBytes(String path, Object body) {
        HttpRequest httpRequest = request(path).header("Accept", "application/pdf")
                .header("Content-Type", "application/json")
                .POST(body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(writeJson(body))).build();
        try {
            HttpResponse<byte[]> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 401) {
                throw sessionExpired("O servidor recusou o pedido de documento.");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ApiClientException(response.statusCode(), documentErrorMessage(response.body()));
            }
            return response.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiClientException("A comunicação com o servidor foi interrompida.", ex);
        } catch (IOException ex) {
            throw new ApiClientException("Não foi possível obter o documento do servidor.", ex);
        }
    }

    private HttpRequest.Builder request(String path) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(config.baseUrl() + normalizePath(path)))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                // It identifies itself on ALL requests: that is what lets the server say
                // "update the program" instead of returning an error nobody can explain.
                .header("X-Client-Version",
                        mz.multicore.erp.architecture.version.ClientVersion.current());
        if (session != null && session.token() != null) {
            builder.header("Authorization", "Bearer " + session.token());
            if (session.activeCompanyId() != null) {
                builder.header("X-Company-Id", String.valueOf(session.activeCompanyId()));
            }
        }
        return builder;
    }

    private <T> T send(HttpRequest request, Class<T> responseType) {
        try {
            HttpResponse<String> response = sendRaw(request);
            if (responseType == Void.class || response.body() == null || response.body().isBlank()) {
                return null;
            }
            return objectMapper.readValue(response.body(), responseType);
        } catch (IOException ex) {
            throw new ApiClientException("O servidor devolveu dados num formato inválido.", ex);
        }
    }

    private HttpResponse<String> sendRaw(HttpRequest request) {
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 426) {
                // The server refused because this version of the program is too old. It is worth
                // having its own message: without it the operator saw a technical error and nobody
                // percebia que bastava actualizar.
                throw new ApiClientException(426, upgradeMessage(response.body()));
            }
            if (response.statusCode() == 401) {
                throw sessionExpired(errorMessage(response.body()));
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ApiClientException(response.statusCode(), errorMessage(response.body()));
            }
            OperationWarningRelay.relay(response.headers());
            return response;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiClientException("A comunicação com o servidor foi interrompida.", ex);
        } catch (IOException | IllegalArgumentException ex) {
            throw new ApiClientException(UNREACHABLE_MESSAGE, ex);
        }
    }

    /**
     * 401 with a token means the session ended (8 hours, or revoked): tell the launcher once so it returns to the login
     * screen. Without a token (the login flow itself) the server's own message is kept.
     */
    private ApiClientException sessionExpired(String serverMessage) {
        if (session == null || session.token() == null) {
            return new ApiClientException(401, serverMessage);
        }
        SessionExpiry.report(session.token());
        return new ApiClientException(401, SessionExpiry.MESSAGE);
    }

    private String writeJson(Object body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (IOException ex) {
            throw new ApiClientException("Não foi possível preparar o pedido para o servidor.", ex);
        }
    }

    /**
     * Error of a document request (PDF, CSV): the server's own message ("Sessão de caixa não encontrada.",
     * "Sem permissão") when it sent JSON, otherwise a generic one.
     */
    private String documentErrorMessage(byte[] body) {
        String message = body == null ? "" : errorMessage(new String(body, java.nio.charset.StandardCharsets.UTF_8));
        return "O servidor recusou o pedido.".equals(message) ? "O servidor recusou o pedido de documento." : message;
    }

    private String errorMessage(String body) {
        try {
            JsonNode json = objectMapper.readTree(body);
            if (json.hasNonNull("message")) {
                return json.get("message").asText();
            }
        } catch (Exception ignored) {
            // Fall back to a stable user-facing message when the server did not return JSON.
        }
        return "O servidor recusou o pedido.";
    }

    /**
     * Outdated-version message. Uses what the server explained (it knows the minimum
     * version) and only invents text when the server said nothing — but it always states <b>which</b> is
     * the installed version, because that is the first question from whoever gives support to the store.
     */
    private String upgradeMessage(String body) {
        String fromServer = errorMessage(body);
        String detail = fromServer.isBlank() || "O servidor recusou o pedido.".equals(fromServer)
                ? "Esta versão do programa já não é aceite pelo servidor."
                : fromServer;
        return detail + " (versão instalada: "
                + mz.multicore.erp.architecture.version.ClientVersion.current() + ")";
    }

    private String normalizePath(String path) {
        return path.startsWith("/") ? path : "/" + path;
    }
}
