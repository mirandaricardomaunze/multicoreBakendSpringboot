package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.inventory.dto.CreateStockTransferRequest;
import mz.multicore.erp.modules.inventory.dto.StockTransferDTO;
import mz.multicore.erp.modules.inventory.dto.UpdateStockTransferRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/** Cliente HTTP para transferências entre armazéns ({@code /api/inventory/transfers}). */
@Component
@Profile("desktop")
public class StockTransferApiClient {

    private final DesktopClientFactory clientFactory;

    public StockTransferApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    public List<StockTransferDTO> findByCompany(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/inventory/transfers?companyId=" + companyId, StockTransferDTO.class);
    }

    public StockTransferDTO findById(Long id) {
        return clientFactory.authenticatedClient()
                .get("/api/inventory/transfers/" + id, StockTransferDTO.class);
    }

    public StockTransferDTO create(CreateStockTransferRequest request) {
        return clientFactory.authenticatedClient()
                .post("/api/inventory/transfers", request, StockTransferDTO.class);
    }

    public StockTransferDTO update(Long id, UpdateStockTransferRequest request) {
        return clientFactory.authenticatedClient()
                .put("/api/inventory/transfers/" + id, request, StockTransferDTO.class);
    }

    public StockTransferDTO submit(Long id) {
        return clientFactory.authenticatedClient()
                .post("/api/inventory/transfers/" + id + "/submit", null, StockTransferDTO.class);
    }

    public StockTransferDTO approve(Long id) {
        return clientFactory.authenticatedClient()
                .post("/api/inventory/transfers/" + id + "/approve", null, StockTransferDTO.class);
    }

    public StockTransferDTO reject(Long id, String reason) {
        return clientFactory.authenticatedClient()
                .post("/api/inventory/transfers/" + id + "/reject", new RejectRequest(reason), StockTransferDTO.class);
    }

    public StockTransferDTO cancel(Long id) {
        return clientFactory.authenticatedClient()
                .post("/api/inventory/transfers/" + id + "/cancel", null, StockTransferDTO.class);
    }

    /** The destination warehouse confirms receipt of an in-transit guide. */
    public StockTransferDTO receive(Long id, String notes) {
        return receive(id, notes, List.of());
    }

    /** Checked receipt: lines with received quantity and reason; the difference returns to the origin. */
    public StockTransferDTO receive(Long id, String notes,
                                    List<mz.multicore.erp.modules.inventory.dto.ReceiveStockTransferRequest.ReceiveLine> lines) {
        return clientFactory.authenticatedClient().post("/api/inventory/transfers/" + id + "/receive",
                new mz.multicore.erp.modules.inventory.dto.ReceiveStockTransferRequest(
                        notes, lines, "RECV-" + java.util.UUID.randomUUID()), StockTransferDTO.class);
    }

    /** Guias despachadas e ainda por confirmar; {@code destinationWarehouseId} nulo = todas. */
    public List<StockTransferDTO> findInTransit(Long companyId, Long destinationWarehouseId) {
        String query = "?companyId=" + companyId
                + (destinationWarehouseId != null ? "&destinationWarehouseId=" + destinationWarehouseId : "");
        return clientFactory.authenticatedClient()
                .getList("/api/inventory/transfers/in-transit" + query, StockTransferDTO.class);
    }

    /** PDF da guia de transferência ({@code /api/print/stock-transfer/{id}}). */
    /**
     * Records the replenishment order for the shortfall from an already approved transfer.
     * It is a record, not a commitment: the goods have already changed warehouse and nothing moves here.
     * See docs/REPOSICAO_INTERNA_SPEC.md §5.
     */
    public mz.multicore.erp.modules.comercial.dto.OrderDTO recordOrder(Long transferId) {
        return clientFactory.authenticatedClient().post(
                "/api/inventory/transfers/" + transferId + "/order", null,
                mz.multicore.erp.modules.comercial.dto.OrderDTO.class);
    }

    public StockTransferDTO completeSeparation(Long id) {
        return clientFactory.authenticatedClient()
                .post("/api/inventory/transfers/" + id + "/complete-separation", null, StockTransferDTO.class);
    }

    public byte[] renderTransfer(Long transferId) {
        return clientFactory.authenticatedClient().getBytes("/api/print/stock-transfer/" + transferId);
    }

    /** PDF of the transfer picking guide ({@code /api/print/stock-transfer/{id}/picking}). */
    public byte[] renderPickingSheet(Long transferId) {
        return clientFactory.authenticatedClient().getBytes("/api/print/stock-transfer/" + transferId + "/picking");
    }

    record RejectRequest(String rejectionReason) {}
}
