package mz.multicore.erp.modules.hr.dto;

import java.time.LocalDate;

/**
 * The legal values in force in a company (§6 of RH_COMPLETO_SPEC). Null fields mean
 * <b>to be confirmed with the accountant</b>, and that is what the panel shows — not a zero.
 */
public record HrPolicyConfigDTO(
        Long id,
        String name,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        Integer vacationDaysYear1,
        Integer vacationDaysYear2,
        Integer vacationDaysYear3Plus,
        Integer irpsDeliveryDay,
        Integer inssDeliveryDay,
        Integer noticeDaysEmployee,
        Integer noticeDaysEmployer,
        String legalBasis,
        boolean active
) {}
