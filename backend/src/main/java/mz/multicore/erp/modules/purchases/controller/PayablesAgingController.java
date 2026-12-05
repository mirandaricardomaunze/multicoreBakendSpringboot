package mz.multicore.erp.modules.purchases.controller;

import mz.multicore.erp.modules.purchases.dto.PayablesAgingDTO;
import mz.multicore.erp.modules.purchases.service.PayablesAgingService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Antiguidade das contas a pagar da empresa activa, por vencimento. */
@RestController
@RequestMapping("/api/purchases/payables")
public class PayablesAgingController {

    private final PayablesAgingService agingService;

    public PayablesAgingController(PayablesAgingService agingService) {
        this.agingService = agingService;
    }

    @GetMapping("/aging")
    public ResponseEntity<PayablesAgingDTO> getAging(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reference) {
        return ResponseEntity.ok(agingService.getAging(reference));
    }
}
