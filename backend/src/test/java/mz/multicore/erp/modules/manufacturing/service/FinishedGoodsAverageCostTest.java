package mz.multicore.erp.modules.manufacturing.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import mz.multicore.erp.modules.inventory.service.AverageCostUpdater;
import mz.multicore.erp.modules.inventory.service.StockLookup;
import mz.multicore.erp.modules.inventory.service.StockMovementRegistrationService;
import mz.multicore.erp.modules.inventory.service.WarehouseLookup;
import mz.multicore.erp.modules.manufacturing.model.*;
import mz.multicore.erp.modules.manufacturing.repository.BillOfMaterialsRepository;
import mz.multicore.erp.modules.manufacturing.repository.ProductionOrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** The finished product enters at the real cost of the order, so its average cost moves (as in the production plan). */
class FinishedGoodsAverageCostTest {

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    @Test
    void completingAnOrder_updatesTheFinishedProductAverage_beforeItEntersStock() {
        CurrentUserContext.setCurrentCompanyId(1L);
        Company company = new Company();
        company.setId(1L);
        Product finished = product(10L);
        Product raw = product(20L);
        Warehouse rawWh = warehouse(100L, company);
        Warehouse finishedWh = warehouse(200L, company);

        BillOfMaterials bom = new BillOfMaterials();
        bom.setBaseQuantity(BigDecimal.ONE);
        bom.setEstimatedLaborCost(new BigDecimal("200.00"));
        bom.setEstimatedOverheadCost(new BigDecimal("50.00"));
        ProductionOrder order = new ProductionOrder();
        order.setId(500L);
        order.setCompany(company);
        order.setBom(bom);
        order.setTargetProduct(finished);
        order.setSourceWarehouse(rawWh);
        order.setTargetWarehouse(finishedWh);
        order.setPlannedQuantity(new BigDecimal("10.00"));
        order.setStatus(ProductionOrderStatus.IN_PROGRESS);
        ProductionOrderLine line = new ProductionOrderLine();
        line.setComponentProduct(raw);
        line.setPlannedQuantity(new BigDecimal("20.00"));
        line.setUnitCost(new BigDecimal("150.00"));
        order.addLine(line);

        ProductionOrderRepository orders = mock(ProductionOrderRepository.class);
        when(orders.findByIdAndCompanyId(500L, 1L)).thenReturn(Optional.of(order));
        when(orders.save(any())).thenAnswer(inv -> inv.getArgument(0));
        StockRepository stocks = mock(StockRepository.class);
        Stock onHand = new Stock();
        onHand.setQuantity(new BigDecimal("50.00"));
        when(stocks.findForReservation(20L, 100L)).thenReturn(Optional.of(onHand));
        StockMovementRegistrationService movements = mock(StockMovementRegistrationService.class);
        AverageCostUpdater averageCost = mock(AverageCostUpdater.class);

        new ProductionOrderLifecycleService(orders, mock(BillOfMaterialsRepository.class), mock(CompanyLookup.class),
                mock(WarehouseLookup.class), new StockLookup(stocks), null, movements, null, averageCost)
                .completeProduction(1L, 500L, new BigDecimal("10.00"));

        // Material 3000 + (labour 200 + overhead 50) x 10 = 5500 for 10 units.
        InOrder sequence = inOrder(averageCost, movements);
        sequence.verify(averageCost).beforeEntry(finished, finishedWh, new BigDecimal("10.00"), new BigDecimal("5500.00"));
        sequence.verify(movements).registerMovement(eq(finished), eq(finishedWh), eq(new BigDecimal("10.00")), eq("PRODUCTION"),
                any(), isNull(), anyString(), isNull());
    }

    private static Product product(Long id) {
        Product product = new Product();
        product.setId(id);
        return product;
    }

    private static Warehouse warehouse(Long id, Company company) {
        Warehouse warehouse = new Warehouse();
        warehouse.setId(id);
        warehouse.setCompany(company);
        return warehouse;
    }

    @Test
    void producingLessThanPlanned_consumesMaterialsInProportion() {
        CurrentUserContext.setCurrentCompanyId(1L);
        Company company = new Company();
        company.setId(1L);
        Product raw = product(20L);
        Warehouse rawWh = warehouse(100L, company);
        ProductionOrder order = new ProductionOrder();
        order.setId(501L);
        order.setCompany(company);
        order.setTargetProduct(product(10L));
        order.setSourceWarehouse(rawWh);
        order.setPlannedQuantity(new BigDecimal("100"));
        order.setStatus(ProductionOrderStatus.IN_PROGRESS);
        ProductionOrderLine line = new ProductionOrderLine();
        line.setComponentProduct(raw);
        line.setPlannedQuantity(new BigDecimal("50")); // 0.5 kg of flour per bread
        line.setUnitCost(new BigDecimal("40.00"));
        order.addLine(line);
        ProductionOrderRepository orders = mock(ProductionOrderRepository.class);
        when(orders.findByIdAndCompanyId(501L, 1L)).thenReturn(Optional.of(order));
        when(orders.save(any())).thenAnswer(inv -> inv.getArgument(0));
        StockRepository stocks = mock(StockRepository.class);
        Stock onHand = new Stock();
        onHand.setQuantity(new BigDecimal("80"));
        when(stocks.findForReservation(20L, 100L)).thenReturn(Optional.of(onHand));
        StockMovementRegistrationService movements = mock(StockMovementRegistrationService.class);

        new ProductionOrderLifecycleService(orders, mock(BillOfMaterialsRepository.class), mock(CompanyLookup.class),
                mock(WarehouseLookup.class), new StockLookup(stocks), null, movements, null, null)
                .completeProduction(1L, 501L, new BigDecimal("90"));

        // 90 of 100 breads: 45 kg leave, not 50 (decision 2026-12-03).
        verify(movements).registerMovement(eq(raw), eq(rawWh), argThat(q -> q.compareTo(new BigDecimal("-45")) == 0),
                eq("PRODUCTION"), isNull(), isNull(), anyString(), isNull());
    }
}
