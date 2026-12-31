package mz.multicore.erp.modules.inventory.controller;

import jakarta.validation.Valid;
import mz.multicore.erp.modules.inventory.dto.RegisterPackagedEntryRequest;
import mz.multicore.erp.modules.inventory.dto.StockMovementDTO;
import mz.multicore.erp.modules.inventory.service.PackagedStockEntryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory/movements/packaged")
public class PackagedStockEntryController {

    private final PackagedStockEntryService packagedStockEntryService;

    public PackagedStockEntryController(PackagedStockEntryService packagedStockEntryService) {
        this.packagedStockEntryService = packagedStockEntryService;
    }

    @PostMapping
    public ResponseEntity<StockMovementDTO> register(@RequestBody @Valid RegisterPackagedEntryRequest request) {
        return ResponseEntity.ok(packagedStockEntryService.register(request));
    }
}
