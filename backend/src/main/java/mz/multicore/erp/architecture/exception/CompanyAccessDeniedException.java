package mz.multicore.erp.architecture.exception;

/**
 * The request names a company the user cannot access, or a record of another company. It keeps the HTTP status of any
 * other business rule; the type only lets security tell this refusal apart
 * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4.1).
 */
public class CompanyAccessDeniedException extends BusinessRuleException {

    public CompanyAccessDeniedException(String message) {
        super(message);
    }
}
