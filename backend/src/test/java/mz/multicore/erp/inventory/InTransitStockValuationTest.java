package mz.multicore.erp.inventory;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.inventory.model.StockTransfer;
import mz.multicore.erp.modules.inventory.model.StockTransferLine;
import mz.multicore.erp.modules.inventory.model.TransferStatus;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.StockTransferRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.inventory.service.StockValuationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Goods dispatched between warehouses and not yet received left the origin but are still the company's stock:
 * valuation (which feeds the ledger adjustment) and the weighted average cost must count them.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InTransitStockValuationTest {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private InventoryService inventoryService;
    @Autowired private StockTransferRepository transferRepository;
    @Autowired private StockValuationService valuationService;

    private Company company;
    private Warehouse origin;
    private Warehouse destination;
    private Product product;

    @BeforeEach
    void setUp() {
        company = new Company();
        company.setName("Empresa Trânsito");
        company.setTaxId("400500600");
        company = companyRepository.save(company);
        CurrentUserContext.setCurrentCompanyId(company.getId());
        CurrentUserContext.setCurrentUser("admin", "ADMIN");
        origin = inventoryService.createWarehouse("Central", "WH-C", BigDecimal.valueOf(1000), "Maputo", company);
        destination = inventoryService.createWarehouse("Loja", "WH-L", BigDecimal.valueOf(1000), "Matola", company);
        product = new Product();
        product.setName("Cimento 50kg");
        product.setSku("CIM-T");
        product.setPurchasePrice(new BigDecimal("50.00"));
        product.setUnitPrice(new BigDecimal("80.00"));
        product.setStockTracked(true);
        product.getCompanies().add(company);
        product = productRepository.save(product);
        inventoryService.registerMovement(product, origin, BigDecimal.valueOf(6), "ENTRY", null, null, "Stock que ficou");
        inTransit(4);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void warehousesScreenShowsTheSameValueAtCost() {
        // Test report 2026-12-25: the screen valued stock at the sale price (80) instead of the cost (50).
        assertEquals(0, new BigDecimal("500.00").compareTo(valuationService.summary(company.getId()).totalAtCost()));
        CurrentUserContext.setCurrentUser("caixa1", "CASHIER");
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> valuationService.summary(company.getId()));
    }

    @Test
    void valuationCountsGoodsInTransit() {
        // 6 on hand + 4 on the road, at 50: 500. Without transit it was 300 and the ledger adjustment wrote off 200.
        assertEquals(0, new BigDecimal("500.00").compareTo(valuationService.valueByProduct(company.getId()).get(product.getId())));
    }

    @Test
    void averageCostCountsGoodsInTransit() {
        // 10 units at 50 owned (6 + 4 in transit), buy 10 at 70: average 60. Ignoring transit it would be 62.50.
        inventoryService.registerPurchase(product, origin, BigDecimal.TEN, new BigDecimal("70.00"), null, null, "Compra", null);
        assertEquals(0, new BigDecimal("60.00").compareTo(product.getPurchasePrice()));
    }

    private void inTransit(int quantity) {
        StockTransfer transfer = new StockTransfer();
        transfer.setTransferNumber("GT-T-1");
        transfer.setCompany(company);
        transfer.setOriginWarehouse(origin);
        transfer.setDestinationWarehouse(destination);
        transfer.setRequiresReceipt(true);
        transfer.setStatus(TransferStatus.IN_TRANSIT);
        StockTransferLine line = new StockTransferLine();
        line.setTransfer(transfer);
        line.setProduct(product);
        line.setQuantity(BigDecimal.valueOf(quantity));
        transfer.getLines().add(line);
        transferRepository.save(transfer);
    }
}
