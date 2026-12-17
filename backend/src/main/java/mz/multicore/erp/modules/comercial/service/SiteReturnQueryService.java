package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
import mz.multicore.erp.modules.comercial.model.SiteReturnStatus;
import mz.multicore.erp.modules.comercial.repository.SiteReturnRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Reading of on-site returns (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3), always in the active company: those of a
 * guide (for the detail and the desktop actions) and those received without a credit note (management bell notice).
 */
@Service
public class SiteReturnQueryService {

    private final DeliveryGuideQueryService guideQueryService;
    private final SiteReturnRepository returnRepository;

    public SiteReturnQueryService(DeliveryGuideQueryService guideQueryService, SiteReturnRepository returnRepository) {
        this.guideQueryService = guideQueryService;
        this.returnRepository = returnRepository;
    }

    /** Returns of the guide, most recent first; guide from another company -> refused. */
    @Transactional(readOnly = true)
    public List<SiteReturnDTO> findByGuide(Long guideId) {
        Long id = guideQueryService.load(guideId).getId();
        return returnRepository.findByGuideIdOrderByRegisteredAtDesc(id).stream()
                .map(SiteReturnService::toDTO)
                .toList();
    }

    /** Returns received whose credit note was left uncreated, for management to handle by hand. */
    @Transactional(readOnly = true)
    public List<SiteReturnDTO> creditNoteIssues() {
        PermissionGuard.requireManagerOrAdmin("ver as devoluções com nota de crédito por tratar");
        return returnRepository.findByGuideCompanyIdAndStatusAndCreditNoteIssueIsNotNullOrderByReceivedAtDesc(
                        CurrentUserContext.requireCurrentCompanyId(), SiteReturnStatus.RECEIVED).stream()
                .map(SiteReturnService::toDTO)
                .toList();
    }
}
