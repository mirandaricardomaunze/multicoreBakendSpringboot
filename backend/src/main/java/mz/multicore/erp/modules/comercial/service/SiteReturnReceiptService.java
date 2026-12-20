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
 * Reception at the warehouse of the on-site return (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3): when the truck arrives,
 * management receives the return and stock comes back with one {@code RETURN} movement per line, in the guide's warehouse and
 * with the line's batch. Separate from registration so that only reception depends on inventory. If the guide had already been
 * invoiced, it proposes the pending credit note ({@link SiteReturnCreditNoteProposer}).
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

    /** Management receives at the warehouse a return that is on its way; restores the stock. Receiving twice is refused. */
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
