package mz.multicore.erp.modules.inventory.controller;

import mz.multicore.erp.modules.inventory.dto.CreateStockTransferRequest;
import mz.multicore.erp.modules.inventory.dto.StockTransferDTO;
import mz.multicore.erp.modules.inventory.dto.RejectStockTransferRequest;
import mz.multicore.erp.modules.inventory.dto.UpdateStockTransferRequest;
import mz.multicore.erp.modules.inventory.service.StockTransferService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inventory/transfers")
public class StockTransferController {

    private final StockTransferService stockTransferService;
    private final mz.multicore.erp.modules.comercial.service.InternalReplenishmentService replenishmentService;

    private final mz.multicore.erp.modules.inventory.service.StockTransferTransitService transitService;

    public StockTransferController(StockTransferService stockTransferService,
            mz.multicore.erp.modules.comercial.service.InternalReplenishmentService replenishmentService,
            mz.multicore.erp.modules.inventory.service.StockTransferTransitService transitService) {
        this.stockTransferService = stockTransferService;
        this.replenishmentService = replenishmentService;
        this.transitService = transitService;
    }

    /** Transfer notes that have been dispatched and are still awaiting confirmation at the destination. */
    @GetMapping("/in-transit")
    public ResponseEntity<List<StockTransferDTO>> inTransit(
            @RequestParam Long companyId,
            @RequestParam(required = false) Long destinationWarehouseId) {
        return ResponseEntity.ok(transitService.findInTransit(companyId, destinationWarehouseId));
    }

    /** The destination warehouse confirms receipt; only now does the stock enter the destination. */
    @PostMapping("/{id}/receive")
    public ResponseEntity<StockTransferDTO> receive(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid mz.multicore.erp.modules.inventory.dto.ReceiveStockTransferRequest body) {
        return ResponseEntity.ok(body == null
                ? transitService.receive(id, null)
                : transitService.receive(id, body.notes(), body.lines(), body.idempotencyKey()));
    }

    @GetMapping
    public ResponseEntity<List<StockTransferDTO>> list(@RequestParam Long companyId) {
        return ResponseEntity.ok(stockTransferService.findByCompany(companyId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<StockTransferDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(stockTransferService.findById(id));
    }

    @PostMapping
    public ResponseEntity<StockTransferDTO> create(@RequestBody @Valid CreateStockTransferRequest request) {
        return ResponseEntity.ok(stockTransferService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<StockTransferDTO> update(@PathVariable Long id,
                                                    @RequestBody @Valid UpdateStockTransferRequest request) {
        return ResponseEntity.ok(stockTransferService.update(id, request));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<StockTransferDTO> submit(@PathVariable Long id) {
        return ResponseEntity.ok(stockTransferService.submit(id));
    }

    @PostMapping("/{id}/complete-separation")
    public ResponseEntity<StockTransferDTO> completeSeparation(@PathVariable Long id) {
        return ResponseEntity.ok(stockTransferService.completeSeparation(id));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<StockTransferDTO> approve(@PathVariable Long id) {
        return ResponseEntity.ok(stockTransferService.approve(id));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<StockTransferDTO> reject(@PathVariable Long id,
                                                   @RequestBody(required = false) @Valid RejectStockTransferRequest body) {
        String reason = body == null ? null : body.rejectionReason();
        return ResponseEntity.ok(stockTransferService.reject(id, reason));
    }

    /**
     * Records the missing-replenishment order from this transfer.
     * Does not move stock; the goods have already changed warehouse. See REPOSICAO_INTERNA_SPEC §5.
     */
    @PostMapping("/{id}/order")
    public ResponseEntity<mz.multicore.erp.modules.comercial.dto.OrderDTO> recordOrder(@PathVariable Long id) {
        return ResponseEntity.ok(replenishmentService.recordOrderFromTransfer(id));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<StockTransferDTO> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(stockTransferService.cancel(id));
    }
}
