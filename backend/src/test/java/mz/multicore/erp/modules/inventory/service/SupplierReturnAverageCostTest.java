package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/** A supplier return leaves at the cost it entered with, so the stock that stays keeps its value. */
class SupplierReturnAverageCostTest {

    private final StockRepository stocks = mock(StockRepository.class);
    private final Warehouse warehouse = warehouse();
    private final Product product = product("60.00");

    @Test
    void returnAtPurchaseCost_recomputesTheAverageOfWhatStays() {
        onHand("20");
        // 20 at 60 = 1200; 5 bought at 70 go back (350): 850 for 15 units = 56.6667 (4 decimals, V181).
        WeightedAverageCost.applyReturn(stocks, product, warehouse, new BigDecimal("5"), new BigDecimal("70.00"));
        assertEquals(new BigDecimal("56.6667"), product.getPurchasePrice());
    }

    @Test
    void returningEverything_keepsTheCost() {
        onHand("5");
        WeightedAverageCost.applyReturn(stocks, product, warehouse, new BigDecimal("5"), new BigDecimal("70.00"));
        assertEquals(new BigDecimal("60.00"), product.getPurchasePrice());
    }

    private void onHand(String quantity) {
        Stock stock = new Stock();
        stock.setWarehouse(warehouse);
        stock.setProduct(product);
        stock.setQuantity(new BigDecimal(quantity));
        when(stocks.findByProductId(7L)).thenReturn(List.of(stock));
    }

    private static Product product(String cost) {
        Product product = new Product();
        product.setId(7L);
        product.setPurchasePrice(new BigDecimal(cost));
        return product;
    }

    private static Warehouse warehouse() {
        Company company = new Company();
        company.setId(1L);
        Warehouse warehouse = new Warehouse();
        warehouse.setId(3L);
        warehouse.setCompany(company);
        return warehouse;
    }
}
