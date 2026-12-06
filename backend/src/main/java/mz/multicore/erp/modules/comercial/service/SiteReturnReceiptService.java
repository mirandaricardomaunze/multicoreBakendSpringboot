package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.format.DisplayCounts;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideLine;
import mz.multicore.erp.modules.comercial.model.SiteReturn;
import mz.multicore.erp.modules.comercial.model.SiteReturnLine;
import mz.multicore.erp.modules.comercial.model.SiteReturnStatus;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.SiteReturnRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Recepção no armazém da devolução na obra (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3): quando o camião chega,
 * a gestão recebe a devolução e o stock volta com um movimento {@code RETURN} por linha, no armazém da guia e
 * com o lote da linha. Separado do registo para que só a recepção dependa do inventário. Se a guia já estava
 * faturada, propõe a nota de crédito pendente ({@link SiteReturnCreditNoteProposer}).
 */
@Service
public class SiteReturnReceiptService {

    private static final String MOVEMENT_TYPE = "RETURN";

    private final DeliveryGuideRepository guideRepository;
    private final SiteReturnRepository returnRepository;
    private final InventoryService inventoryService;
    private final AuditLogService auditLogService;
    private final SiteReturnCreditNoteProposer creditNoteProposer;

    public SiteReturnReceiptService(DeliveryGuideRepository guideRepository, SiteReturnRepository returnRepository,
                                    InventoryService inventoryService, AuditLogService auditLogService,
                                    SiteReturnCreditNoteProposer creditNoteProposer) {
        this.guideRepository = guideRepository;
        this.returnRepository = returnRepository;
        this.inventoryService = inventoryService;
        this.auditLogService = auditLogService;
        this.creditNoteProposer = creditNoteProposer;
    }

    /** A gestão recebe no armazém uma devolução a caminho; repõe o stock. Receber duas vezes é recusado. */
    @Transactional
    public SiteReturnDTO receive(Long returnId) {
        PermissionGuard.requireManagerOrAdmin("receber devoluções na obra no armazém");
        SiteReturn siteReturn = SiteReturnService.lockPending(returnRepository, guideRepository, returnId, "recebem");
        DeliveryGuide guide = siteReturn.getGuide();

        String description = String.format("Devolução na obra Guia %s - Cliente %s",
                guide.getGuideNumber(), DeliveryGuideQueryService.clientLabel(guide));
        for (SiteReturnLine line : siteReturn.getLines()) {
            DeliveryGuideLine guideLine = line.getGuideLine();
            inventoryService.registerMovement(
                    guideLine.getProduct(),
                    guide.getWarehouse(),
                    line.getQuantity(),
                    MOVEMENT_TYPE,
                    guideLine.getBatchNumber(),
                    guideLine.getSerialNumber(),
                    description);
        }

        siteReturn.setStatus(SiteReturnStatus.RECEIVED);
        siteReturn.setReceivedAt(LocalDateTime.now());
        siteReturn.setReceivedBy(CurrentUserContext.getUsername());
        creditNoteProposer.proposeIfBilled(siteReturn);
        returnRepository.save(siteReturn);

        auditLogService.logCurrent("SITE_RETURN_RECEIVE", String.format(
                "Devolução na obra da guia %s recebida no armazém (%s) — stock reposto.",
                guide.getGuideNumber(), DisplayCounts.of(siteReturn.getLines().size(), "linha", "linhas")));
        return SiteReturnService.toDTO(siteReturn);
    }
}
