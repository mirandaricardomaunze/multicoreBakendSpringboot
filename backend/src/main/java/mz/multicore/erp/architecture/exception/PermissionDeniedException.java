package mz.multicore.erp.architecture.exception;

/**
 * The user's profile may not do the operation (HTTP 403). The message says what was refused and whom to ask:
 * "Sem permissão. O seu perfil não pode X. Peça a um Gestor ou Administrador."
 */
public class PermissionDeniedException extends BusinessRuleException {

    public PermissionDeniedException(String operation, String whomToAsk) {
        super(message(operation, whomToAsk));
    }

    /** For refusals that do not depend on the profile and carry their own full message. */
    protected PermissionDeniedException(String fullMessage) {
        super(fullMessage);
    }

    public static String message(String operation, String whomToAsk) {
        String what = operation == null || operation.isBlank() ? "fazer esta operação" : operation.trim();
        return "Sem permissão. O seu perfil não pode " + what + ". Peça a " + whomToAsk + ".";
    }
}
