package mz.multicore.erp.modules.comercial.controller;

import mz.multicore.erp.modules.comercial.dto.*;
import mz.multicore.erp.modules.comercial.service.CustomerOrderFulfillmentService;
import mz.multicore.erp.modules.comercial.service.OrderSeparationAdjustmentService;
import jakarta.validation.Valid;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/comercial/orders")
public class CustomerOrderFulfillmentController {
    private final CustomerOrderFulfillmentService service;
    private final OrderSeparationAdjustmentService separationAdjustmentService;

    public CustomerOrderFulfillmentController(CustomerOrderFulfillmentService service,
                                              OrderSeparationAdjustmentService separationAdjustmentService) {
        this.service = service;
        this.separationAdjustmentService = separationAdjustmentService;
    }

    @PostMapping("/fulfillment")
    public ResponseEntity<OrderDTO> submit(@RequestBody @Valid CreateFulfillmentOrderRequest request) {
        return ResponseEntity.ok(service.submit(request));
    }

    @PostMapping("/{id}/picking-print")
    public ResponseEntity<ByteArrayResource> print(@PathVariable Long id,
            @RequestBody(required = false) @Valid OrderActionRequest request) {
        return pdf(service.printForPicking(id, request == null ? null : request.terminalName()), "separacao-" + id);
    }

    @PostMapping("/{id}/picking-reprint")
    public ResponseEntity<ByteArrayResource> reprint(@PathVariable Long id,
            @RequestBody @Valid ReprintAuthorizationRequest request) {
        return pdf(service.reprint(id, request), "reimpressao-separacao-" + id);
    }

    @GetMapping("/{id}/picking-details")
    public ResponseEntity<OrderPickingDetailsDTO> getPickingDetails(@PathVariable Long id) {
        return ResponseEntity.ok(service.getPickingDetails(id));
    }

    /** POST e não GET: a primeira impressão inicia a separação, ou seja, muda o estado da encomenda. */
    @PostMapping("/{id}/picking-sheet-a4")
    public ResponseEntity<ByteArrayResource> printA4(@PathVariable Long id,
            @RequestBody(required = false) @Valid OrderActionRequest request) {
        return pdf(service.printForPickingA4(id, request == null ? null : request.terminalName()), "guia-separacao-a4-" + id);
    }

    /** Folha com o que mudou depois de a encomenda já estar em separação. Não muda o estado. */
    @GetMapping("/{id}/separation-adjustment-sheet")
    public ResponseEntity<ByteArrayResource> printSeparationAdjustment(@PathVariable Long id) {
        return pdf(separationAdjustmentService.printLatest(id), "ajuste-separacao-" + id);
    }

    @PostMapping("/{id}/picking-confirm")
    public ResponseEntity<OrderDTO> confirmPicking(@PathVariable Long id,
            @RequestBody @Valid CompleteOrderPickingRequest request) {
        CompleteOrderPickingRequest effective = new CompleteOrderPickingRequest(
                id, request.terminalName(), request.notes(), request.lines());
        return ResponseEntity.ok(service.completeSeparationWithConfirmation(effective));
    }

    @PostMapping("/{id}/separate")
    public ResponseEntity<OrderDTO> separate(@PathVariable Long id, @RequestBody @Valid OrderActionRequest request) {
        return ResponseEntity.ok(service.completeSeparation(id, request));
    }

    @PostMapping("/{id}/fulfillment-bill")
    public ResponseEntity<InvoiceDTO> bill(@PathVariable Long id, @RequestBody @Valid OrderActionRequest request) {
        return ResponseEntity.ok(service.bill(id, request));
    }

    @GetMapping("/{id}/events")
    public ResponseEntity<List<OrderEventDTO>> events(@PathVariable Long id) {
        return ResponseEntity.ok(service.events(id));
    }

    private ResponseEntity<ByteArrayResource> pdf(byte[] bytes, String name) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + name + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(bytes.length).body(new ByteArrayResource(bytes));
    }
}
