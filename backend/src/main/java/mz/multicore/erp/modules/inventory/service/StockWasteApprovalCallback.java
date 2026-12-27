package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.security.ApprovableDocument;
import mz.multicore.erp.modules.approvals.service.ApprovalCallback;
import mz.multicore.erp.modules.inventory.dto.ApproveWasteRequest;
import mz.multicore.erp.modules.inventory.repository.StockWasteRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Callback of the central approvals workflow for stock breakage and waste.
 */
@Component
public class StockWasteApprovalCallback implements ApprovalCallback {

    private final StockWasteService stockWasteService;
    private final StockWasteRepository wasteRepository;

    public StockWasteApprovalCallback(@Lazy StockWasteService stockWasteService, StockWasteRepository wasteRepository) {
        this.stockWasteService = stockWasteService;
        this.wasteRepository = wasteRepository;
    }

    @Override
    public Optional<ApprovableDocument> findApprovable(Long documentId) {
        return wasteRepository.findById(documentId).map(ApprovableDocument.class::cast);
    }

    @Override
    public boolean supports(String documentType) {
        return "STOCK_WASTE".equalsIgnoreCase(documentType) || "WASTE".equalsIgnoreCase(documentType);
    }

    @Override
    public void onApproved(Long documentId) {
        stockWasteService.approveWaste(documentId, new ApproveWasteRequest(true, "Aprovado via Central de Aprovações."));
    }

    @Override
    public void onRejected(Long documentId, String reason) {
        stockWasteService.approveWaste(documentId, new ApproveWasteRequest(false, reason != null ? reason : "Rejeitado via Central de Aprovações."));
    }
}
