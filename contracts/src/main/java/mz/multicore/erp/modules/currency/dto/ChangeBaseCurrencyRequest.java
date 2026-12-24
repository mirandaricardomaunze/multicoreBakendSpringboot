package mz.multicore.erp.modules.currency.dto;


import jakarta.validation.constraints.Size;
/** New base currency of the active company; refused once the company has movements (SPEC §3.1). */
public record ChangeBaseCurrencyRequest(@Size(max = 20) String currency) {
}
