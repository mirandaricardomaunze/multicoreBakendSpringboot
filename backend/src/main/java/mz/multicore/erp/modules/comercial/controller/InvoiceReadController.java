package mz.multicore.erp.modules.comercial.controller;

import mz.multicore.erp.modules.comercial.dto.InvoiceDTO;
import mz.multicore.erp.modules.comercial.service.InvoiceReadService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** One invoice by id, for screens that decide on it (the approval dossier shows its lines, prices and discount). */
@RestController
@RequestMapping("/api/comercial/invoices")
public class InvoiceReadController {

    private final InvoiceReadService invoices;

    public InvoiceReadController(InvoiceReadService invoices) {
        this.invoices = invoices;
    }

    @GetMapping("/{id:\\d+}")
    public ResponseEntity<InvoiceDTO> getInvoice(@PathVariable Long id) {
        return ResponseEntity.ok(invoices.getInvoice(id));
    }
}
