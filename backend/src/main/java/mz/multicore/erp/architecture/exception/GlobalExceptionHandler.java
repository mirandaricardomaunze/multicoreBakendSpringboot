package mz.multicore.erp.architecture.exception;

import mz.multicore.erp.architecture.security.PublicApiRoutes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** The profile may not do it: 403, so the screens can tell "no permission" apart from a business rule. */
    @ExceptionHandler(PermissionDeniedException.class)
    public ResponseEntity<ErrorResponse> handlePermissionDenied(PermissionDeniedException ex) {
        ErrorResponse response = new ErrorResponse(LocalDateTime.now(), HttpStatus.FORBIDDEN.value(), "Forbidden", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ErrorResponse> handleBusinessRule(BusinessRuleException ex) {
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Business Rule Violation",
                ex.getMessage()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        // The DTO messages are already sentences in Portuguese ("Indique o nome."); the Java field name ("taxId")
        // means nothing to the person, so it only goes to the log.
        String readableMsg = ex.getBindingResult().getFieldErrors().stream()
                .map(ValidationMessages::readable)
                .distinct()
                .collect(java.util.stream.Collectors.joining(" "));
        if (readableMsg.isBlank()) readableMsg = "Os dados enviados são inválidos.";

        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = error instanceof FieldError fe ? fe.getField() : error.getObjectName();
            String errorMessage = error.getDefaultMessage() != null ? error.getDefaultMessage() : "valor inválido";
            errors.put(fieldName, errorMessage);
        });

        log.warn("Erro de validação de argumentos: {}", errors);

        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Validation Error",
                readableMsg
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(jakarta.validation.ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(jakarta.validation.ConstraintViolationException ex) {
        String detail = ex.getConstraintViolations().stream()
                .map(cv -> cv.getPropertyPath() + ": " + cv.getMessage())
                .collect(java.util.stream.Collectors.joining("; ", "Validação de restrição falhou: ", "."));
        log.warn("Violação de restrição Jakarta: {}", detail);
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Constraint Violation",
                detail
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(org.springframework.dao.DataIntegrityViolationException ex) {
        log.warn("Violação de integridade de dados na base de dados: {}", ex.getMessage());
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Data Integrity Violation",
                "Operação não permitida por conflito de integridade de dados (registo duplicado ou dependência activa)."
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler({org.springframework.orm.ObjectOptimisticLockingFailureException.class,
                       jakarta.persistence.OptimisticLockException.class})
    public ResponseEntity<ErrorResponse> handleOptimisticLock(Exception ex) {
        log.warn("Conflito de concorrência optimista (versão desactualizada): {}", ex.getMessage());
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                "Este registo foi alterado ou aprovado concorrentemente por outro utilizador. Por favor, actualize os dados antes de gravar."
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Argumento inválido: {}", ex.getMessage());
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                ex.getMessage() != null && !ex.getMessage().isBlank() ? ex.getMessage() : "Argumento ou parâmetro inválido."
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * A path that does not exist is <b>404</b>, not 500.
     *
     * <p>Without this handling, any wrong URL fell into {@code handleGeneric} and came out as
     * <i>Internal Server Error</i>, with an "Erro não tratado" line in the log. Two consequences, neither
     * obvious: whoever monitors the server can no longer tell a real failure apart from a
     * client knocking on the wrong door, and an old-version desktop calling an endpoint that no longer
     * exists gets "the server is broken" instead of "that does not exist here", which is
     * precisely the distinction that version compatibility (§6 of the modules spec)
     * depends on.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<?> notFound(NoResourceFoundException ex) {
        if (!isPublicApiRequest()) return handleNotFound(ex);
        log.warn("API pública: caminho inexistente: {}", ex.getResourcePath());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new PublicApiError("NOT_FOUND",
                "Este endereço não existe na API pública. Consulte a documentação em "
                        + PublicApiRoutes.PREFIX + "/v1/docs."));
    }

    public ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException ex) {
        log.warn("Caminho inexistente: {}", ex.getResourcePath());
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                "O endereço pedido não existe neste servidor."
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    /**
     * A malformed request is <b>400</b>, not 500.
     *
     * <p>Same family as the 404 above, and more frequent in practice: a missing required parameter
     * ({@code ?companyId=}), sending it with the wrong type, or sending an unreadable JSON body. These are
     * all errors by <b>the caller</b>, and none is a server failure, yet all came out
     * as <i>Internal Server Error</i> and wrote "Erro não tratado" to the log, with a stack trace.
     *
     * <p>The message says <b>what is missing</b>, because whoever integrates against the API must be able to
     * find out without access to the server log.
     */
    @ExceptionHandler({MissingServletRequestParameterException.class,
                       MethodArgumentTypeMismatchException.class,
                       HttpMessageNotReadableException.class})
    public ResponseEntity<ErrorResponse> handleMalformedRequest(Exception ex) {
        String detail = switch (ex) {
            case MissingServletRequestParameterException missing ->
                    "Falta o parâmetro obrigatório \"" + missing.getParameterName() + "\".";
            case MethodArgumentTypeMismatchException mismatch ->
                    "O parâmetro \"" + mismatch.getName() + "\" tem um valor inválido.";
            default -> "O corpo do pedido não pôde ser interpretado.";
        };
        log.warn("Pedido mal formado: {}", detail);
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(), HttpStatus.BAD_REQUEST.value(), "Bad Request", detail);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * A wrong HTTP method is <b>405</b>, not 500. It happens mostly with a desktop older than
     * the server (the A4 picking sheet changed from GET to POST): the operator must read "update the
     * program", not "internal error".
     */
    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<?> methodNotSupported(org.springframework.web.HttpRequestMethodNotSupportedException ex) {
        if (!isPublicApiRequest()) return handleMethodNotSupported(ex);
        log.warn("API pública: método não suportado: {}", ex.getMessage());
        return methodNotAllowed(ex).body(new PublicApiError("METHOD_NOT_ALLOWED",
                "Este endereço da API pública não aceita " + ex.getMethod() + "."));
    }

    public ResponseEntity<ErrorResponse> handleMethodNotSupported(org.springframework.web.HttpRequestMethodNotSupportedException ex) {
        log.warn("Método não suportado: {}", ex.getMessage());
        return methodNotAllowed(ex).body(new ErrorResponse(LocalDateTime.now(), HttpStatus.METHOD_NOT_ALLOWED.value(),
                "Method Not Allowed", "Este endereço não aceita " + ex.getMethod()
                + ". Se o erro aparece no programa, actualize-o: a versão instalada é anterior à do servidor."));
    }

    private static ResponseEntity.BodyBuilder methodNotAllowed(org.springframework.web.HttpRequestMethodNotSupportedException ex) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED);
        if (ex.getSupportedHttpMethods() != null) builder.allow(ex.getSupportedHttpMethods().toArray(new org.springframework.http.HttpMethod[0]));
        return builder;
    }

    /**
     * Unknown route or wrong method under {@code /api/public/**} fail before any public controller is chosen, so the
     * public API's own handler never sees them; they still answer its {@link PublicApiError} shape (§3.2.1, API-06).
     */
    private static boolean isPublicApiRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                && PublicApiRoutes.isPublicApi(attributes.getRequest());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        // The exception detail (message, stack, possible SQL) stays only in the server log;
        // the client receives a generic message so as not to expose internals.
        log.error("Erro não tratado a processar pedido", ex);
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Internal Server Error",
                "Ocorreu um erro interno. Contacte o suporte se persistir."
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    public record ErrorResponse(
            LocalDateTime timestamp,
            int status,
            String error,
            String message
    ) {}
}
