package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.approvals.service.ApprovalCallback;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

/**
 * Callback of the central approvals workflow for stock transfer notes.
 * Lets a Manager or Administrator approve or reject transfers directly
 * in the ApprovalsPanel (Approvals Center), moving the stock via FEFO.
 */
@Component
public class StockTransferApprovalCallback implements ApprovalCallback {

    private final StockTransferService stockTransferService;

    public StockTransferApprovalCallback(@Lazy StockTransferService stockTransferService) {
        this.stockTransferService = stockTransferService;
    }

    @Override
    public boolean supports(String documentType) {
        return "STOCK_TRANSFER".equalsIgnoreCase(documentType) || "TRANSFER".equalsIgnoreCase(documentType);
    }

    @Override
    public void onApproved(Long documentId) {
        stockTransferService.approveFromWorkflow(documentId);
    }

    @Override
    public void onRejected(Long documentId, String reason) {
        stockTransferService.rejectFromWorkflow(documentId, reason);
    }
}
