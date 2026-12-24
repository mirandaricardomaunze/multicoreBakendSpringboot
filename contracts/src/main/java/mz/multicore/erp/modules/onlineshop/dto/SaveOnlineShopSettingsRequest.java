package mz.multicore.erp.modules.onlineshop.dto;



import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Online shop settings of the active company, saved by the ADMIN (docs/LOJA_ONLINE_SPEC.md §3.1, LO-01).
 * {@code autoCancelDays} null means the default of 7 days.
 */
public record SaveOnlineShopSettingsRequest(boolean enabled,
                                            @Size(max = 255) String publicCode,
                                            @Size(max = 2_000) List<Long> pickupWarehouseIds,
                                            @Size(max = 2_000) @Valid List<OnlineShopDeliveryZoneDTO> deliveryZones,
                                            @Size(max = 40) String contactPhone,
                                            Integer autoCancelDays) {
}
