package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.modules.pos.model.TillMovement;
import mz.multicore.erp.modules.pos.model.TillSession;
import mz.multicore.erp.modules.pos.repository.TillMovementRepository;
import mz.multicore.erp.modules.pos.repository.TillSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read port for POS cash sessions (and their movements) for the other modules
 * (docs/MODULE_DECOUPLING_SPEC.md §2). Opening, closing and movements go through
 * {@link PosSessionAndShiftService}. The returned entities are for use inside the backend only.
 */
@Service
@Transactional(readOnly = true)
public class TillSessionLookup {

    private final TillSessionRepository sessionRepository;
    private final TillMovementRepository movementRepository;

    public TillSessionLookup(TillSessionRepository sessionRepository, TillMovementRepository movementRepository) {
        this.sessionRepository = sessionRepository;
        this.movementRepository = movementRepository;
    }

    /** All company cash sessions. */
    public List<TillSession> listForCompany(Long companyId) {
        return sessionRepository.findByCompanyId(companyId);
    }

    /** Company cash movements dated within the interval [from, to]. */
    public List<TillMovement> listMovementsForCompany(Long companyId, LocalDateTime from, LocalDateTime to) {
        return movementRepository.findByTillSessionCompanyIdAndMovementDateBetween(companyId, from, to);
    }
}
