package mz.multicore.erp.modules.currency.dto;


import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * New entry of the daily exchange-rate table: {@code rate} units of base currency per 1 {@code currency}.
 * Validation lives in {@code ExchangeRateService} so the messages are the business ones (SPEC §3.2).
 */
public record CreateExchangeRateRequest(@Size(max = 20) String currency, LocalDate rateDate, BigDecimal rate) {
}
