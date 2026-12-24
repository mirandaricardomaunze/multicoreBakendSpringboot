package mz.multicore.erp.modules.onlineshop.dto;


import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Cart line of an online order: SKU and quantity only — prices always come from the system (§3.3). */
public record OnlineShopOrderLineRequest(@Size(max = 255) String sku, BigDecimal quantity) {
}
