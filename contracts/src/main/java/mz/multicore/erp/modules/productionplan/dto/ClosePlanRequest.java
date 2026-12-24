package mz.multicore.erp.modules.productionplan.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record ClosePlanRequest(@NotNull @Positive Long companyId, @NotNull @Valid @Size(max = 2_000) List<LeftoverRequest> leftovers) {}
