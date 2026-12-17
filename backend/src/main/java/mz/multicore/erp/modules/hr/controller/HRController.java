package mz.multicore.erp.modules.hr.controller;

import mz.multicore.erp.modules.hr.dto.AbsenceDTO;
import mz.multicore.erp.modules.hr.dto.CreateAbsenceRequest;
import mz.multicore.erp.modules.hr.dto.CreateExpenseClaimRequest;
import mz.multicore.erp.modules.hr.dto.CreatePayslipRequest;
import mz.multicore.erp.modules.hr.dto.CreateVacationRequest;
import mz.multicore.erp.modules.hr.dto.ChangeEmployeeStatusRequest;
import mz.multicore.erp.modules.hr.dto.VacationDecisionRequest;
import mz.multicore.erp.modules.hr.dto.EmployeeDTO;
import mz.multicore.erp.modules.hr.dto.ExpenseClaimDTO;
import mz.multicore.erp.modules.hr.dto.PayrollFiscalSummaryDTO;
import mz.multicore.erp.modules.hr.dto.PayrollTaxConfigDTO;
import mz.multicore.erp.modules.hr.dto.OvertimeRateConfigDTO;
import mz.multicore.erp.modules.hr.dto.PayrollRunDTO;
import mz.multicore.erp.modules.hr.dto.CreateSalaryChangeRequest;
import mz.multicore.erp.modules.hr.dto.SalaryChangeDTO;
import mz.multicore.erp.modules.hr.dto.SaveOvertimeRateConfigRequest;
import mz.multicore.erp.modules.hr.dto.PayslipDTO;
import mz.multicore.erp.modules.hr.dto.SavePayrollTaxConfigRequest;
import mz.multicore.erp.modules.hr.dto.ThirteenthMonthDTO;
import mz.multicore.erp.modules.hr.dto.VacationAllowanceDTO;
import mz.multicore.erp.modules.hr.dto.VacationDTO;
import mz.multicore.erp.modules.hr.dto.UpsertEmployeeRequest;
import mz.multicore.erp.modules.hr.service.HRService;
import mz.multicore.erp.modules.hr.service.OvertimeRateConfigService;
import mz.multicore.erp.modules.hr.service.PayrollBonusService;
import mz.multicore.erp.modules.hr.service.SalaryHistoryService;
import mz.multicore.erp.modules.hr.service.PayrollTaxConfigService;
import mz.multicore.erp.modules.hr.service.PayrollTaxService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/hr")
public class HRController {

    private final HRService hrService;
    private final PayrollTaxService payrollTaxService;
    private final PayrollTaxConfigService payrollTaxConfigService;
    private final PayrollBonusService payrollBonusService;
    private final OvertimeRateConfigService overtimeRateConfigService;
    private final SalaryHistoryService salaryHistoryService;

    public HRController(
            HRService hrService,
            PayrollTaxService payrollTaxService,
            PayrollTaxConfigService payrollTaxConfigService,
            PayrollBonusService payrollBonusService,
            OvertimeRateConfigService overtimeRateConfigService,
            SalaryHistoryService salaryHistoryService
    ) {
        this.hrService = hrService;
        this.payrollTaxService = payrollTaxService;
        this.payrollTaxConfigService = payrollTaxConfigService;
        this.payrollBonusService = payrollBonusService;
        this.overtimeRateConfigService = overtimeRateConfigService;
        this.salaryHistoryService = salaryHistoryService;
    }

    @GetMapping("/employees")
    public ResponseEntity<List<EmployeeDTO>> getEmployees() {
        return ResponseEntity.ok(hrService.getAllEmployees());
    }

    @PostMapping("/employees")
    public ResponseEntity<EmployeeDTO> createEmployee(@RequestBody @Valid UpsertEmployeeRequest request) {
        return ResponseEntity.ok(hrService.createEmployee(request));
    }

    @PutMapping("/employees/{id}")
    public ResponseEntity<EmployeeDTO> updateEmployee(
            @PathVariable Long id,
            @RequestBody @Valid UpsertEmployeeRequest request
    ) {
        return ResponseEntity.ok(hrService.updateEmployee(id, request));
    }

    @PostMapping("/employees/{id}/status")
    public ResponseEntity<EmployeeDTO> changeEmployeeStatus(
            @PathVariable Long id,
            @RequestBody @Valid ChangeEmployeeStatusRequest body
    ) {
        return ResponseEntity.ok(hrService.changeEmployeeStatus(id, body.status()));
    }

    @GetMapping("/expenses")
    public ResponseEntity<List<ExpenseClaimDTO>> getExpenses() {
        return ResponseEntity.ok(hrService.getAllExpenses());
    }

    @PostMapping("/expenses")
    public ResponseEntity<ExpenseClaimDTO> submitExpense(@RequestBody @Valid CreateExpenseClaimRequest request) {
        return ResponseEntity.ok(hrService.submitExpense(request));
    }

    // ─── Payslips ──────────────────────────────────────────────────────────

    @GetMapping("/payslips")
    public ResponseEntity<List<PayslipDTO>> getPayslips() {
        return ResponseEntity.ok(hrService.getAllPayslips());
    }

    @PostMapping("/payslips")
    public ResponseEntity<PayslipDTO> createPayslip(@RequestBody @Valid CreatePayslipRequest request) {
        return ResponseEntity.ok(hrService.createPayslip(request));
    }

    @PostMapping("/payslips/process/{year}/{month}")
    public ResponseEntity<PayrollRunDTO> processPayroll(@PathVariable int year, @PathVariable int month) {
        return ResponseEntity.ok(hrService.processMonthlyPayroll(year, month));
    }

    /** Segunda vista antes de pagar (§B8.4): DRAFT → APPROVED → PAID. */
    @PostMapping("/payslips/{id}/approve")
    public ResponseEntity<PayslipDTO> approvePayslip(@PathVariable Long id) {
        return ResponseEntity.ok(hrService.approvePayslip(id));
    }

    @PostMapping("/payslips/{id}/mark-paid")
    public ResponseEntity<PayslipDTO> markPaid(@PathVariable Long id,
                                               @RequestParam(required = false) Long financeAccountId) {
        return ResponseEntity.ok(hrService.markPayslipPaid(id, financeAccountId));
    }

    @PostMapping("/payslips/{id}/cancel")
    public ResponseEntity<PayslipDTO> cancelPayslip(@PathVariable Long id) {
        return ResponseEntity.ok(hrService.cancelPayslip(id));
    }

    // ─── Absences ──────────────────────────────────────────────────────────

    @GetMapping("/absences")
    public ResponseEntity<List<AbsenceDTO>> getAbsences() {
        return ResponseEntity.ok(hrService.getAllAbsences());
    }

    @PostMapping("/absences")
    public ResponseEntity<AbsenceDTO> recordAbsence(@RequestBody @Valid CreateAbsenceRequest request) {
        return ResponseEntity.ok(hrService.recordAbsence(request));
    }

    /** Justifies an absence (typically created when the time sheet is closed): changes the type, with a reason. */
    @PostMapping("/absences/{id}/justify")
    public ResponseEntity<AbsenceDTO> justifyAbsence(@PathVariable Long id,
                                                     @RequestParam String absenceType,
                                                     @RequestParam String reason,
                                                     @RequestParam(defaultValue = "false") boolean hasDocument) {
        return ResponseEntity.ok(hrService.justifyAbsence(id, absenceType, reason, hasDocument));
    }

    // ─── Evolução salarial (§B4) ───────────────────────────────────────────

    /** An employee's dated series. It answers "how much did they earn in March?". */
    @GetMapping("/employees/{employeeId}/salary-history")
    public ResponseEntity<List<SalaryChangeDTO>> salaryHistory(@PathVariable Long employeeId) {
        return ResponseEntity.ok(salaryHistoryService.getHistory(employeeId));
    }

    @PostMapping("/salary-changes")
    public ResponseEntity<SalaryChangeDTO> registerSalaryChange(
            @RequestBody @Valid CreateSalaryChangeRequest request) {
        return ResponseEntity.ok(salaryHistoryService.registerChange(request));
    }

    // ─── Acréscimos de hora extra (§B2/§6: valores confirmados com o contabilista) ──

    @GetMapping("/overtime-rates")
    public ResponseEntity<List<OvertimeRateConfigDTO>> overtimeRates() {
        return ResponseEntity.ok(overtimeRateConfigService.list());
    }

    @PostMapping("/overtime-rates")
    public ResponseEntity<OvertimeRateConfigDTO> saveOvertimeRates(
            @RequestBody @Valid SaveOvertimeRateConfigRequest request) {
        return ResponseEntity.ok(overtimeRateConfigService.create(request));
    }

    @DeleteMapping("/overtime-rates/{id}")
    public ResponseEntity<Void> deactivateOvertimeRates(@PathVariable Long id) {
        overtimeRateConfigService.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/absences/{id}")
    public ResponseEntity<Void> deleteAbsence(@PathVariable Long id) {
        hrService.deleteAbsence(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Vacations ─────────────────────────────────────────────────────────

    @GetMapping("/vacations")
    public ResponseEntity<List<VacationDTO>> getVacations() {
        return ResponseEntity.ok(hrService.getAllVacations());
    }

    @PostMapping("/vacations")
    public ResponseEntity<VacationDTO> submitVacation(@RequestBody @Valid CreateVacationRequest request) {
        return ResponseEntity.ok(hrService.submitVacation(request));
    }

    @PostMapping("/vacations/{id}/decide")
    public ResponseEntity<VacationDTO> decideVacation(
            @PathVariable Long id,
            @RequestBody @Valid VacationDecisionRequest body
    ) {
        boolean approve = body.approve();
        String rejectionReason = body.rejectionReason();
        // The decision maker is resolved in the Service from the authenticated user, not from the request body.
        return ResponseEntity.ok(hrService.decideVacation(id, approve, rejectionReason));
    }

    // ─── Mapa fiscal salarial (INSS/IRPS) ────────────────────────────────────

    @GetMapping("/payroll/fiscal-summary/{year}/{month}")
    public ResponseEntity<PayrollFiscalSummaryDTO> fiscalSummary(
            @PathVariable int year,
            @PathVariable int month
    ) {
        return ResponseEntity.ok(payrollTaxService.fiscalSummary(year, month));
    }

    // ─── Payroll tax configuration (IRPS brackets / INSS rates) ───────────

    @GetMapping("/payroll/tax-config")
    public ResponseEntity<List<PayrollTaxConfigDTO>> taxConfigs() {
        return ResponseEntity.ok(payrollTaxConfigService.list());
    }

    @PostMapping("/payroll/tax-config")
    public ResponseEntity<PayrollTaxConfigDTO> createTaxConfig(
            @RequestBody @Valid SavePayrollTaxConfigRequest request
    ) {
        return ResponseEntity.ok(payrollTaxConfigService.create(request));
    }

    // ─── Subsídios legais (13.º mês / subsídio de férias) ────────────────────

    @GetMapping("/payroll/thirteenth-month/{year}")
    public ResponseEntity<ThirteenthMonthDTO> thirteenthMonth(@PathVariable int year) {
        return ResponseEntity.ok(payrollBonusService.thirteenthMonth(year));
    }

    @GetMapping("/payroll/vacation-allowance/{vacationId}")
    public ResponseEntity<VacationAllowanceDTO> vacationAllowance(@PathVariable Long vacationId) {
        return ResponseEntity.ok(payrollBonusService.vacationAllowance(vacationId));
    }

    @PostMapping("/payroll/thirteenth-month/{year}/pay")
    public ResponseEntity<ThirteenthMonthDTO> payThirteenthMonth(@PathVariable int year) {
        return ResponseEntity.ok(payrollBonusService.payThirteenthMonth(year));
    }

    @PostMapping("/payroll/vacation-allowance/{vacationId}/pay")
    public ResponseEntity<VacationAllowanceDTO> payVacationAllowance(@PathVariable Long vacationId) {
        return ResponseEntity.ok(payrollBonusService.payVacationAllowance(vacationId));
    }
}
