package mz.multicore.erp.modules.comercial.controller;

import mz.multicore.erp.modules.comercial.dto.AgingSummaryDTO;
import mz.multicore.erp.modules.comercial.service.ReceivablesService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Accounts receivable - aging of balances. HTTP only; the rule lives in the service and the domain. */
@RestController
@RequestMapping("/api/comercial/receivables")
public class ReceivablesController {

    private final ReceivablesService receivablesService;

    public ReceivablesController(ReceivablesService receivablesService) {
        this.receivablesService = receivablesService;
    }

    /**
     * Aging map for the active company.
     *
     * @param reference reference date (optional, {@code yyyy-MM-dd}); defaults to today when omitted
     */
    @GetMapping("/aging")
    public ResponseEntity<AgingSummaryDTO> getAging(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reference) {
        return ResponseEntity.ok(receivablesService.getAging(reference));
    }
}
