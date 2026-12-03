package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.StockMovementType;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.AverageCostUpdater;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;
import mz.multicore.erp.modules.purchases.dto.CreateSupplierReturnRequest;
import mz.multicore.erp.modules.purchases.model.Purchase;
import mz.multicore.erp.modules.purchases.model.PurchaseLine;
import mz.multicore.erp.modules.purchases.model.Supplier;
import mz.multicore.erp.modules.purchases.repository.PurchaseRepository;
import mz.multicore.erp.modules.purchases.repository.SupplierReturnRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** A supplier return (DF) leaves stock as SUPPLIER_RETURN, from the batch the purchase brought in. */
class SupplierReturnStockMovementTest {

    private final PurchaseRepository purchases = mock(PurchaseRepository.class);
    private final SupplierReturnRepository returns = mock(SupplierReturnRepository.class);
    private final InventoryService inventory = mock(InventoryService.class);
    private final DocumentNumberService numbers = mock(DocumentNumberService.class);
    private final SupplierReturnService service = new SupplierReturnService(purchases, returns, inventory, numbers,
            mock(ApplicationEventPublisher.class), mock(AuditLogService.class), mock(AverageCostUpdater.class));

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void returnLeavesAsSupplierReturnFromThePurchaseBatch() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(1L);
        Purchase purchase = purchase();
        when(purchases.lockByIdAndCompanyId(5L, 1L)).thenReturn(Optional.of(purchase));
        when(numbers.next(DocumentSeries.SUPPLIER_RETURN)).thenReturn("DF 2026/1");
        when(returns.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.register(5L, new CreateSupplierReturnRequest("Avariado",
                List.of(new CreateSupplierReturnRequest.Line(50L, new BigDecimal("2")))));

        verify(inventory).registerMovement(eq(purchase.getLines().get(0).getProduct()), eq(purchase.getWarehouse()),
                eq(new BigDecimal("-2")), eq(StockMovementType.SUPPLIER_RETURN.name()), eq("LOTE-COMPRA"), isNull(),
                contains("DF 2026/1"));
    }

    private static Purchase purchase() {
        Company company = new Company();
        company.setId(1L);
        Warehouse warehouse = new Warehouse();
        warehouse.setId(3L);
        warehouse.setCompany(company);
        Supplier supplier = new Supplier();
        supplier.setName("Fornecedor A");
        Product product = new Product();
        product.setId(7L);
        product.setName("Arroz");
        Purchase purchase = new Purchase();
        purchase.setId(5L);
        purchase.setCompany(company);
        purchase.setWarehouse(warehouse);
        purchase.setSupplier(supplier);
        purchase.setPurchaseNumber("FC 2026/9");
        purchase.setStatus("RECEIVED");
        PurchaseLine line = new PurchaseLine();
        line.setId(50L);
        line.setPurchase(purchase);
        line.setProduct(product);
        line.setQuantity(new BigDecimal("10"));
        line.setUnitPrice(new BigDecimal("100.00"));
        line.setTaxRate(new BigDecimal("0.16"));
        line.setBatchNumber("LOTE-COMPRA");
        purchase.getLines().add(line);
        return purchase;
    }
}
