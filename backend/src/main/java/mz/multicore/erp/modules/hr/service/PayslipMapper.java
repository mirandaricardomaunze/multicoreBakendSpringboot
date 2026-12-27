package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.modules.hr.dto.PayslipDTO;
import mz.multicore.erp.modules.hr.model.Payslip;

import java.math.BigDecimal;

/** Payslip entity to the DTO the API returns (gross and total deductions derived from the stored components). */
final class PayslipMapper {

    private PayslipMapper() {}

    static PayslipDTO toDTO(Payslip p) {
        BigDecimal gross = p.getBaseSalary().add(p.getAllowances()).add(p.getOvertime()).add(HrPayslipIssuanceService.orZero(p.getSalesBonus()));
        BigDecimal totalDeductions = p.getIrpsDeduction().add(p.getInssDeduction())
                .add(p.getOtherDeductions()).add(p.getAbsenceDeduction());
        return new PayslipDTO(
                p.getId(), p.getPayslipNumber(), p.getEmployee().getId(), p.getEmployee().getName(),
                p.getEmployee().getDepartment(), p.getYear(), p.getMonth(), p.getBaseSalary(),
                p.getAllowances(), p.getOvertime(), HrPayslipIssuanceService.orZero(p.getSalesBonus()), p.getIrpsDeduction(),
                p.getInssDeduction(), p.getEmployerInss(), p.getTaxableIncome(), p.getOtherDeductions(),
                p.getAbsenceDeduction(), gross, totalDeductions, p.getNetPay(), p.getStatus(),
                p.getPaymentDate(), p.getNotes(), HrPayslipIssuanceService.orZero(p.getIrpsRefund()), p.getCreatedBy()
        );
    }
}
