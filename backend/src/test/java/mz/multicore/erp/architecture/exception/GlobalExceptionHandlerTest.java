package mz.multicore.erp.architecture.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A path that does not exist is <b>404</b>, not 500.
 *
 * <p>Found while exercising HR end to end: a wrong address
 * ({@code /api/hr/payslips/1/pay}, when the endpoint is {@code mark-paid}) returned
 * <i>Internal Server Error</i> and wrote "Erro não tratado a processar pedido" to the log, with a stack
 * trace. Two consequences, neither visible when running the program:
 *
 * <ul>
 *   <li>Whoever monitors the server can no longer tell a <b>real failure</b> apart from a client
 *       knocking on the wrong door, and it is the count of 500s that usually triggers the alarm.
 *   <li>An old-version desktop calling an endpoint that no longer exists gets "the server is
 *       broken" instead of "that does not exist here", which is precisely the distinction that
 *       version compatibility depends on (§6 of the modules spec).
 * </ul>
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unknownPathIsNotFoundAndNotAServerError() {
        NoResourceFoundException missing =
                new NoResourceFoundException(HttpMethod.POST, "api/hr/payslips/1/pay");

        ResponseEntity<GlobalExceptionHandler.ErrorResponse> response = handler.handleNotFound(missing);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(404, response.getBody().status());
        assertEquals("Not Found", response.getBody().error());
    }

    /** The response must not echo the requested path: the existence of paths is not confirmed to probes. */
    @Test
    void theAnswerDoesNotEchoTheProbedPath() {
        ResponseEntity<GlobalExceptionHandler.ErrorResponse> response = handler.handleNotFound(
                new NoResourceFoundException(HttpMethod.GET, "api/interno/segredo"));

        assertFalse(response.getBody().message().contains("interno"));
        assertFalse(response.getBody().message().contains("segredo"));
    }

    /**
     * A missing required parameter is a caller error, not a server failure.
     *
     * <p>Found when calling {@code /api/inventory/warehouses} without {@code ?companyId=}: it came out as
     * <i>Internal Server Error</i>. It is the most frequent case of the family, more than a wrong
     * path, because it happens to everyone integrating against the API for the first time.
     */
    @Test
    void missingRequiredParameterIsBadRequestAndSaysWhichOne() {
        ResponseEntity<GlobalExceptionHandler.ErrorResponse> response = handler.handleMalformedRequest(
                new MissingServletRequestParameterException("companyId", "Long"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().message().contains("companyId"),
                "quem integra tem de descobrir o que falta sem acesso ao log do servidor");
    }

    /** A business rule is still a 400, with the reason in PT-MZ for the operator. */
    @Test
    void businessRuleStaysABadRequestWithItsOwnMessage() {
        ResponseEntity<GlobalExceptionHandler.ErrorResponse> response =
                handler.handleBusinessRule(new BusinessRuleException("Este exame já foi pago."));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Este exame já foi pago.", response.getBody().message());
    }

    /** And a real failure is still a 500, without exposing internals to the client. */
    @Test
    void genuineFailureStaysAServerErrorWithoutLeakingInternals() {
        ResponseEntity<GlobalExceptionHandler.ErrorResponse> response =
                handler.handleGeneric(new IllegalStateException("ORA-00942: table or view does not exist"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertFalse(response.getBody().message().contains("ORA-00942"),
                "o detalhe da avaria fica no log do servidor, não na resposta");
    }

    /** A wrong method is 405 and tells the operator to update the program (old desktop, new server). */
    @Test
    void wrongHttpMethodIsMethodNotAllowedAndAsksToUpdate() {
        var ex = new org.springframework.web.HttpRequestMethodNotSupportedException("GET", java.util.List.of("POST"));

        ResponseEntity<GlobalExceptionHandler.ErrorResponse> response = handler.handleMethodNotSupported(ex);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertTrue(response.getBody().message().contains("actualize"), response.getBody().message());
        assertTrue(response.getHeaders().getAllow().contains(HttpMethod.POST));
    }

}
