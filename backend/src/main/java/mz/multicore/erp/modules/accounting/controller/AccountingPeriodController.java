package mz.multicore.erp.modules.accounting.controller;

import jakarta.validation.Valid;
import mz.multicore.erp.modules.accounting.dto.AccountingPeriodDTO;
import mz.multicore.erp.modules.accounting.dto.ReopenAccountingPeriodRequest;
import mz.multicore.erp.modules.accounting.service.AccountingPeriodService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Monthly close of the company (docs/FECHO_PERIODO_SPEC.md). */
@RestController
@RequestMapping("/api/accounting/periods")
public class AccountingPeriodController {

    private final AccountingPeriodService periodService;

    public AccountingPeriodController(AccountingPeriodService periodService) {
        this.periodService = periodService;
    }

    @GetMapping
    public List<AccountingPeriodDTO> list() {
        return periodService.list();
    }

    @PostMapping("/{year}/{month}/close")
    public AccountingPeriodDTO close(@PathVariable int year, @PathVariable int month) {
        return periodService.close(year, month);
    }

    @PostMapping("/{year}/{month}/reopen")
    public AccountingPeriodDTO reopen(@PathVariable int year, @PathVariable int month,
                                      @RequestBody @Valid ReopenAccountingPeriodRequest request) {
        return periodService.reopen(year, month, request.reason());
    }
}
