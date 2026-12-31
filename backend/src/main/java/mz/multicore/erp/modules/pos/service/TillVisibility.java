package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.OwnDocumentsGuard;
import mz.multicore.erp.architecture.security.OwnDocumentsScope;
import mz.multicore.erp.modules.pos.model.TillMovement;
import mz.multicore.erp.modules.pos.model.TillSession;
import mz.multicore.erp.modules.pos.repository.ShiftReconciliationRepository;
import mz.multicore.erp.modules.pos.repository.TillSessionRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Which tills the current user sees (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7.4): a seller sees the ones they opened,
 * operate now, or received or handed over at a shift change. Any other answers like a till that does not exist.
 */
@Component
public class TillVisibility {

    private final TillSessionRepository sessions;
    private final ShiftReconciliationRepository handovers;

    public TillVisibility(TillSessionRepository sessions, ShiftReconciliationRepository handovers) {
        this.sessions = sessions;
        this.handovers = handovers;
    }

    /** Till of the active company that the current user may see. */
    public TillSession require(Long sessionId) {
        TillSession session = sessions.findById(sessionId).orElseThrow(TillVisibility::notFound);
        CurrentUserContext.requireCompany(session.getCompany().getId());
        if (!isVisible(session)) {
            throw notFound();
        }
        return session;
    }

    /** Locks the till of the active company for a change; one the current user may not see is as good as missing. */
    public TillSession lock(Long sessionId) {
        return sessions.lockByIdAndCompanyId(sessionId, CurrentUserContext.requireCurrentCompanyId())
                .filter(this::isVisible).orElseThrow(TillVisibility::notFound);
    }

    /** A till that does not exist has no movements, so one the current user may not see answers the same. */
    public List<TillMovement> movements(List<TillMovement> movements) {
        if (movements.isEmpty()) return movements;
        TillSession session = movements.getFirst().getTillSession();
        CurrentUserContext.requireCompany(session.getCompany().getId());
        return isVisible(session) ? movements : List.of();
    }

    public boolean isVisible(Long sessionId) {
        return OwnDocumentsGuard.scope().includesEverything()
                || sessions.findById(sessionId).filter(this::isVisible).isPresent();
    }

    public boolean isVisible(TillSession session) {
        OwnDocumentsScope scope = OwnDocumentsGuard.scope();
        return operates(scope, session) || handedOver(scope, session.getCompany().getId()).contains(session.getId());
    }

    /** The visible tills among these, all of one company; the handovers are read once for the whole list. */
    public List<TillSession> visible(Long companyId, List<TillSession> tills) {
        OwnDocumentsScope scope = OwnDocumentsGuard.scope();
        if (scope.includesEverything()) {
            return tills;
        }
        Set<Long> handedOver = handedOver(scope, companyId);
        return tills.stream().filter(till -> operates(scope, till) || handedOver.contains(till.getId())).toList();
    }

    static BusinessRuleException notFound() {
        return new BusinessRuleException("Sessão de caixa não encontrada.");
    }

    private static boolean operates(OwnDocumentsScope scope, TillSession session) {
        return scope.includes(session.getOperator()) || scope.includes(session.getCurrentOperator());
    }

    private Set<Long> handedOver(OwnDocumentsScope scope, Long companyId) {
        return handovers == null ? Set.of() : handovers.findSessionIdsByOperator(companyId, scope.ownCreator());
    }
}
