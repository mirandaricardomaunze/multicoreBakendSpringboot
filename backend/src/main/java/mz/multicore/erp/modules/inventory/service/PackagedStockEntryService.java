package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.quantity.PackagingComposition;
import mz.multicore.erp.architecture.quantity.PackagingQuantity;
import mz.multicore.erp.modules.comercial.service.ProductPackagingService;
import mz.multicore.erp.modules.inventory.dto.RegisterMovementRequest;
import mz.multicore.erp.modules.inventory.dto.RegisterPackagedEntryRequest;
import mz.multicore.erp.modules.inventory.dto.StockMovementDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Stock entry by boxes, as in PHC (docs/CADASTRO_POR_CAIXAS_SPEC.md §6). The units per box are always packages per
 * box × units per package; the total units come from the boxes and the loose packages and units, each level checked.
 * The stock itself stays in units, recorded as an ordinary entry movement.
 */
@Service
public class PackagedStockEntryService {

    private final ProductPackagingService productPackaging;
    private final InventoryService inventoryService;

    public PackagedStockEntryService(ProductPackagingService productPackaging, InventoryService inventoryService) {
        this.productPackaging = productPackaging;
        this.inventoryService = inventoryService;
    }

    @Transactional
    public StockMovementDTO register(RegisterPackagedEntryRequest request) {
        PackagingComposition composition = PackagingComposition.of(request.packagesPerBox(), request.unitsPerPackage());
        PackagingQuantity quantity = PackagingQuantity.fromPackaging(
                request.boxes(), request.loosePackages(), request.looseUnits(), composition);
        if (quantity.totalUnits() <= 0) {
            throw new BusinessRuleException("Indique uma quantidade maior que zero em caixas, embalagens e/ou unidades.");
        }
        productPackaging.keep(request.productId(), composition);
        return inventoryService.registerMovement(new RegisterMovementRequest(
                request.productId(), request.warehouseId(), BigDecimal.valueOf(quantity.totalUnits()), "ENTRY",
                request.batchNumber(), request.serialNumber(), request.description(), request.expirationDate(),
                request.idempotencyKey()));
    }
}
