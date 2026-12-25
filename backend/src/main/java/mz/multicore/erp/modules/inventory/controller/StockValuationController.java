package mz.multicore.erp.modules.inventory.controller;

import mz.multicore.erp.modules.inventory.dto.StockValuationDTO;
import mz.multicore.erp.modules.inventory.service.StockValuationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stock value at cost for the warehouses screen. It used to be computed in the browser at the sale price
 * (1044 MT where the trial balance said 450 MT, test report 2026-12-25). Cost reveals margins: manager or admin.
 */
@RestController
@RequestMapping("/api/inventory/valuation")
public class StockValuationController {

    private final StockValuationService valuation;

    public StockValuationController(StockValuationService valuation) {
        this.valuation = valuation;
    }

    @GetMapping
    public ResponseEntity<StockValuationDTO> totalAtCost(@RequestParam Long companyId) {
        return ResponseEntity.ok(valuation.summary(companyId));
    }
}
