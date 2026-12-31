package mz.multicore.erp.modules.comercial.controller;

import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteRequest;
import mz.multicore.erp.modules.comercial.dto.CreditNoteDTO;
import mz.multicore.erp.modules.comercial.dto.RejectionReasonRequest;
import mz.multicore.erp.modules.comercial.dto.ReturnedQtyDTO;
import mz.multicore.erp.modules.comercial.service.VisibleInvoiceCreditNotes;
import mz.multicore.erp.modules.comercial.service.CreditNoteService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/credit-notes")
public class CreditNoteController {

    private final CreditNoteService service;
    private final VisibleInvoiceCreditNotes visibleInvoiceCreditNotes;

    public CreditNoteController(CreditNoteService service, VisibleInvoiceCreditNotes visibleInvoiceCreditNotes) {
        this.service = service;
        this.visibleInvoiceCreditNotes = visibleInvoiceCreditNotes;
    }

    @GetMapping
    public ResponseEntity<List<CreditNoteDTO>> list(@RequestParam Long companyId) {
        return ResponseEntity.ok(service.findByCompany(companyId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CreditNoteDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.findById(id));
    }

    /** Quantities already returned per invoice line (to limit new returns). */
    @GetMapping("/returned-quantities")
    public ResponseEntity<List<ReturnedQtyDTO>> returnedQuantities(@RequestParam Long invoiceId) {
        List<ReturnedQtyDTO> result = service.getReturnedQuantitiesByInvoiceLine(invoiceId)
                .entrySet().stream()
                .map(e -> new ReturnedQtyDTO(e.getKey(), e.getValue()))
                .toList();
        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<CreditNoteDTO> create(@RequestBody @Valid CreateCreditNoteRequest request) {
        return ResponseEntity.ok(visibleInvoiceCreditNotes.create(request));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<CreditNoteDTO> approve(@PathVariable Long id) {
        return ResponseEntity.ok(service.approve(id));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<CreditNoteDTO> reject(@PathVariable Long id,
                                                 @RequestBody(required = false) @Valid RejectionReasonRequest body) {
        String reason = body == null ? null : body.rejectionReason();
        return ResponseEntity.ok(service.reject(id, reason));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<CreditNoteDTO> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(service.cancel(id));
    }
}
