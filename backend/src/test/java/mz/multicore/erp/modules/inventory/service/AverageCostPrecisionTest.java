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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** V181: the weighted average keeps 4 decimals, so cheap items bought by the thousand stop drifting to the cent. */
class AverageCostPrecisionTest {

    @Test
    void cheapItem_averageKeepsFourDecimals() {
        StockRepository stocks = mock(StockRepository.class);
        Company company = new Company();
        company.setId(1L);
        Warehouse warehouse = new Warehouse();
        warehouse.setId(3L);
        warehouse.setCompany(company);
        Product product = new Product();
        product.setId(7L);
        product.setPurchasePrice(new BigDecimal("0.10"));
        Stock stock = new Stock();
        stock.setWarehouse(warehouse);
        stock.setProduct(product);
        stock.setQuantity(new BigDecimal("1000"));
        when(stocks.findByProductId(7L)).thenReturn(List.of(stock));

        // (1000 x 0,10 + 300 x 0,13) / 1300 = 0,106923...: 0,1069, where 2 decimals said 0,11 (+2,9% on the stock value).
        WeightedAverageCost.apply(stocks, product, warehouse, new BigDecimal("300"), new BigDecimal("0.13"));

        assertEquals(new BigDecimal("0.1069"), product.getPurchasePrice());
    }
}
