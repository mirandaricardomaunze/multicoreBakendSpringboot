package mz.multicore.erp.modules.accounting.controller;

import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.modules.accounting.dto.*;
import mz.multicore.erp.modules.accounting.service.AccountingReportService;
import mz.multicore.erp.modules.accounting.service.ChartOfAccountsService;
import mz.multicore.erp.modules.accounting.service.JournalService;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Accounting: chart of accounts, journal, ledger and trial balance. HTTP only. */
@RestController
@RequestMapping("/api/accounting")
public class AccountingController {

    private final ChartOfAccountsService chartOfAccountsService;
    private final JournalService journalService;
    private final AccountingReportService accountingReportService;

    public AccountingController(ChartOfAccountsService chartOfAccountsService,
                                JournalService journalService,
                                AccountingReportService accountingReportService) {
        this.chartOfAccountsService = chartOfAccountsService;
        this.journalService = journalService;
        this.accountingReportService = accountingReportService;
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<AccountDTO>> getAccounts() {
        return ResponseEntity.ok(chartOfAccountsService.listAccounts());
    }

    @PostMapping("/accounts")
    public ResponseEntity<AccountDTO> createAccount(@RequestBody @Valid SaveAccountRequest request) {
        return ResponseEntity.ok(chartOfAccountsService.createAccount(request));
    }

    /** Seeds the PGC-NIRF. Idempotent: returns {@code created = 0} if a chart already exists. */
    @PostMapping("/accounts/seed")
    public ResponseEntity<Map<String, Integer>> seedChart() {
        return ResponseEntity.ok(Map.of("created", chartOfAccountsService.seedDefaultChart()));
    }

    @GetMapping("/journal")
    public ResponseEntity<PageResponse<JournalEntryDTO>> getJournal(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(journalService.getJournalPage(page, size));
    }

    @PostMapping("/journal")
    public ResponseEntity<JournalEntryDTO> createEntry(@RequestBody @Valid CreateJournalEntryRequest request) {
        return ResponseEntity.ok(journalService.createManualEntry(request));
    }

    @GetMapping("/trial-balance")
    public ResponseEntity<TrialBalanceDTO> getTrialBalance(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long costCenterId) {
        return ResponseEntity.ok(accountingReportService.getTrialBalance(from, to, costCenterId));
    }

    @GetMapping("/ledger/{accountCode}")
    public ResponseEntity<LedgerDTO> getLedger(
            @PathVariable String accountCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long costCenterId) {
        return ResponseEntity.ok(accountingReportService.getLedger(accountCode, from, to, costCenterId));
    }

    @GetMapping("/income-statement")
    public ResponseEntity<IncomeStatementDTO> getIncomeStatement(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(accountingReportService.getIncomeStatement(from, to));
    }

    /** Resultados por centro de custo do período (SPEC centros de custo §3.3). */
    @GetMapping("/cost-center-result")
    public ResponseEntity<CostCenterResultDTO> getCostCenterResult(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(accountingReportService.getCostCenterResult(from, to));
    }

    @GetMapping("/balance-sheet")
    public ResponseEntity<BalanceSheetDTO> getBalanceSheet(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return ResponseEntity.ok(accountingReportService.getBalanceSheet(asOf));
    }
}
