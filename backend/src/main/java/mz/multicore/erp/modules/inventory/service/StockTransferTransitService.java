package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.inventory.dto.ReceiveStockTransferRequest;
import mz.multicore.erp.modules.inventory.dto.StockTransferDTO;
import mz.multicore.erp.modules.inventory.model.StockTransfer;
import mz.multicore.erp.modules.inventory.model.TransferStatus;
import mz.multicore.erp.modules.inventory.repository.StockMovementRepository;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import mz.multicore.erp.modules.inventory.repository.StockTransferRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * In-transit stock: 2-step transfer (dispatch at the source, receipt at the destination).
 * See {@code docs/STOCK_IN_TRANSIT_SPEC.md} and
 * {@code docs/STOCK_TRANSFER_TRANSIT_SERVICE_DECOMPOSITION_SPEC.md}.
 *
 * <p>Invariant: {@code outflow from source = inflow at destination + in transit}. Dispatch only takes from the
 * source; receipt only puts into the destination. Separate collaborator from {@link StockTransferService}, which
 * only invokes it when approving notes with {@code requiresReceipt}. This class is a facade that
 * delegates to {@link StockTransferDispatchService} and {@link StockTransferReceiptService}.
 */
@Service
public class StockTransferTransitService {

    private final StockTransferRepository transferRepository;
    private final StockTransferDispatchService dispatchService;
    private final StockTransferReceiptService receiptService;

    @Autowired
    public StockTransferTransitService(
            StockTransferRepository transferRepository,
            StockTransferDispatchService dispatchService,
            StockTransferReceiptService receiptService) {
        this.transferRepository = transferRepository;
        this.dispatchService = dispatchService;
        this.receiptService = receiptService;
    }

    /** Construtor retrocompatível (testes legados de trânsito e divergência). */
    public StockTransferTransitService(
            StockTransferRepository transferRepository,
            StockRepository stockRepository,
            StockMovementRepository stockMovementRepository,
            ProductBatchService productBatchService,
            AuditLogService auditLogService) {
        this(transferRepository, new StockTransitLedger(stockRepository, stockMovementRepository),
                productBatchService, auditLogService);
    }

    private StockTransferTransitService(StockTransferRepository transferRepository, StockTransitLedger ledger,
                                        ProductBatchService productBatchService, AuditLogService auditLogService) {
        this(transferRepository,
                new StockTransferDispatchService(productBatchService, ledger, auditLogService),
                new StockTransferReceiptService(transferRepository, productBatchService, ledger, auditLogService, null));
    }

    /**
     * Removes stock from the source (FEFO) and sets the note to {@code IN_TRANSIT}. Does not touch the destination.
     * Called by the approval; role and state validation is done by the caller.
     */
    @Transactional
    public void dispatch(StockTransfer transfer, String dispatcher) {
        dispatchService.dispatch(transfer, dispatcher);
    }

    /** The destination warehouse confirms full receipt; only now does the stock enter the destination. */
    @Transactional
    public StockTransferDTO receive(Long id, String notes) {
        return receive(id, notes, List.of());
    }

    /** Verified receipt at the destination; lines not listed are received in full. */
    @Transactional
    public StockTransferDTO receive(Long id, String notes, List<ReceiveStockTransferRequest.ReceiveLine> receiptLines) {
        return receive(id, notes, receiptLines, null);
    }

    @Transactional
    public StockTransferDTO receive(Long id, String notes,
                                    List<ReceiveStockTransferRequest.ReceiveLine> receiptLines,
                                    String idempotencyKey) {
        return receiptService.receive(id, notes, receiptLines, idempotencyKey);
    }

    @Transactional(readOnly = true)
    public List<StockTransferDTO> findInTransit(Long companyId, Long destinationWarehouseId) {
        CurrentUserContext.requireCompany(companyId);
        return transferRepository.findByCompanyIdAndStatus(companyId, TransferStatus.IN_TRANSIT).stream()
                .filter(t -> destinationWarehouseId == null
                        || destinationWarehouseId.equals(t.getDestinationWarehouse().getId()))
                .map(StockTransferDtoMapper::toDTO)
                .toList();
    }
}
