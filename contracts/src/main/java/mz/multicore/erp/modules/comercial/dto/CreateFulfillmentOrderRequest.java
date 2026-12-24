package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
public record CreateFulfillmentOrderRequest(@NotBlank @Size(max = 255) String idempotencyKey,
 @NotNull @Valid CreateOrderRequest order, @Size(max = 255) String terminalName) {}
