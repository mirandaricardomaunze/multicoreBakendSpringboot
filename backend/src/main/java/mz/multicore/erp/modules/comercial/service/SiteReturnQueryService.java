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
 * Leitura das devoluções na obra (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3), sempre na empresa activa: as de uma
 * guia (para o detalhe e as acções do desktop) e as recebidas sem nota de crédito (aviso no sino da gestão).
 */
@Service
public class SiteReturnQueryService {

    private final DeliveryGuideQueryService guideQueryService;
    private final SiteReturnRepository returnRepository;

    public SiteReturnQueryService(DeliveryGuideQueryService guideQueryService, SiteReturnRepository returnRepository) {
        this.guideQueryService = guideQueryService;
        this.returnRepository = returnRepository;
    }

    /** Devoluções da guia, a mais recente primeiro; guia de outra empresa → recusada. */
    @Transactional(readOnly = true)
    public List<SiteReturnDTO> findByGuide(Long guideId) {
        Long id = guideQueryService.load(guideId).getId();
        return returnRepository.findByGuideIdOrderByRegisteredAtDesc(id).stream()
                .map(SiteReturnService::toDTO)
                .toList();
    }

    /** Devoluções recebidas cuja nota de crédito ficou por criar, para a gestão tratar à mão. */
    @Transactional(readOnly = true)
    public List<SiteReturnDTO> creditNoteIssues() {
        PermissionGuard.requireManagerOrAdmin("ver as devoluções com nota de crédito por tratar");
        return returnRepository.findByGuideCompanyIdAndStatusAndCreditNoteIssueIsNotNullOrderByReceivedAtDesc(
                        CurrentUserContext.requireCurrentCompanyId(), SiteReturnStatus.RECEIVED).stream()
                .map(SiteReturnService::toDTO)
                .toList();
    }
}
