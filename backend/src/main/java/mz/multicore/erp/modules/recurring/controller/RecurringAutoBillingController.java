package mz.multicore.erp.modules.recurring.controller;

import jakarta.validation.Valid;
import mz.multicore.erp.modules.recurring.dto.RecurringAutoBillingDTO;
import mz.multicore.erp.modules.recurring.dto.UpdateRecurringAutoBillingRequest;
import mz.multicore.erp.modules.recurring.service.RecurringAutoBillingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Facturação automática diária dos contratos da empresa activa (ligar/desligar e última execução). */
@RestController
@RequestMapping({"/api/recurring/contracts/auto-billing", "/api/recurring-contracts/auto-billing"})
public class RecurringAutoBillingController {

    private final RecurringAutoBillingService autoBillingService;

    public RecurringAutoBillingController(RecurringAutoBillingService autoBillingService) {
        this.autoBillingService = autoBillingService;
    }

    @GetMapping
    public ResponseEntity<RecurringAutoBillingDTO> current() {
        return ResponseEntity.ok(autoBillingService.current());
    }

    @PutMapping
    public ResponseEntity<RecurringAutoBillingDTO> update(@RequestBody @Valid UpdateRecurringAutoBillingRequest request) {
        return ResponseEntity.ok(autoBillingService.setEnabled(request.enabled()));
    }
}
