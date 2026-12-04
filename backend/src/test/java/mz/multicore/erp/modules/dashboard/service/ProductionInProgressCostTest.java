package mz.multicore.erp.modules.dashboard.service;

import mz.multicore.erp.modules.fleet.model.FuelLog;
import mz.multicore.erp.modules.fleet.service.VehicleLookup;
import mz.multicore.erp.modules.manufacturing.model.ProductionOrder;
import mz.multicore.erp.modules.manufacturing.model.ProductionOrderStatus;
import mz.multicore.erp.modules.manufacturing.service.ProductionOrderLookup;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** CIP is the cost of production still in progress; fuel of the last 30 days comes from one query. */
class ProductionInProgressCostTest {

    private final ProductionOrderLookup orders = mock(ProductionOrderLookup.class);
    private final VehicleLookup vehicles = mock(VehicleLookup.class);
    private final IndustrialAndFleetPulseCalculator calculator = new IndustrialAndFleetPulseCalculator(orders, vehicles);

    @Test
    void cipSumsOnlyOrdersInProgress() {
        when(orders.listForCompany(1L)).thenReturn(List.of(order(ProductionOrderStatus.IN_PROGRESS, "500"),
                order(ProductionOrderStatus.COMPLETED, "9000"), order(ProductionOrderStatus.PLANNED, "300"),
                order(ProductionOrderStatus.CANCELLED, "700")));

        assertEquals(0, new BigDecimal("500").compareTo(calculator.calculateManufacturingPulse(1L).totalCipValue()));
    }

    @Test
    void fuelUsesASingleCompanyQuery() {
        FuelLog log = new FuelLog();
        log.setLitersFilled(new BigDecimal("40"));
        log.setTotalCost(new BigDecimal("3200"));
        when(vehicles.listFuelLogsForCompanySince(eq(1L), any())).thenReturn(List.of(log));

        calculator.calculateFleetPulse(1L);

        verify(vehicles).listFuelLogsForCompanySince(eq(1L), any());
        verify(vehicles, never()).listFuelLogsForVehicle(any());
    }

    private static ProductionOrder order(ProductionOrderStatus status, String cost) {
        ProductionOrder order = new ProductionOrder();
        order.setStatus(status);
        order.setTotalProductionCost(new BigDecimal(cost));
        return order;
    }
}
