package mz.multicore.erp.architecture.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** JSON {@code {code, message}} refusals written by the security filters, before any controller runs. */
public final class JsonErrorResponses {

    private JsonErrorResponses() {
    }

    /** {@code message} is a fixed PT-MZ text of the filter, never user input. */
    static void write(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }

    /**
     * A refusal whose message reaches the screen. {@code sendError} lost it: Spring Boot does not include the message
     * in the error body, so the web and the desktop could only say "O servidor recusou o pedido."
     */
    public static void refuse(HttpServletResponse response, int status, String message) throws IOException {
        String code = switch (status) {
            case HttpServletResponse.SC_UNAUTHORIZED -> "UNAUTHORIZED";
            case HttpServletResponse.SC_BAD_REQUEST -> "BAD_REQUEST";
            default -> "FORBIDDEN";
        };
        String text = message == null || message.isBlank() ? "Pedido recusado." : message;
        write(response, status, code, text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " "));
    }

    /** 429 {@code RATE_LIMIT_EXCEEDED} with {@code Retry-After} in seconds. */
    static void tooManyRequests(HttpServletResponse response, long retryAfterSeconds, String message)
            throws IOException {
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        write(response, 429, "RATE_LIMIT_EXCEEDED", message);
    }
}
