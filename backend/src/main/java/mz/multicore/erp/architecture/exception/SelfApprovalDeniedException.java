package mz.multicore.erp.architecture.exception;

/** The user tried to approve a document they created (HTTP 403). */
public class SelfApprovalDeniedException extends PermissionDeniedException {

    private static final String MESSAGE = "Sem permissão. Não pode aprovar um documento que criou. "
            + "Peça a outro Gestor ou a um Administrador.";

    public SelfApprovalDeniedException() {
        super(MESSAGE);
    }
}
