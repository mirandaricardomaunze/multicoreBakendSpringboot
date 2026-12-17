package mz.multicore.erp.modules.crm.dto;

import java.math.BigDecimal;

/**
 * Technical support parameters. Today only the hourly rate.
 *
 * <p>The rate is <b>not</b> a separate setting: it is the price of the labour product in the catalogue
 * ({@code labourSku}), which is the same price the invoice charges. Storing it in two places was
 * guaranteeing they would diverge one day, between what the customer signs on the sheet and what the invoice says.
 */
public record CrmSettingsDTO(
    BigDecimal hourlyRate,
    String labourSku,
    String labourProductName
) {}
