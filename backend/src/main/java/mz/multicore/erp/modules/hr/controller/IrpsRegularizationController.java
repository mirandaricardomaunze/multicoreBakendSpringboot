package mz.multicore.erp.modules.hr.controller;

import jakarta.validation.Valid;
import mz.multicore.erp.modules.hr.dto.ApproveIrpsRefundsRequest;
import mz.multicore.erp.modules.hr.dto.IrpsRegularizationRowDTO;
import mz.multicore.erp.modules.hr.service.IrpsRegularizationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Excess IRPS withheld with the old configuration: report and approval of the refunds. */
@RestController
@RequestMapping("/api/hr/irps-regularization")
public class IrpsRegularizationController {

    private final IrpsRegularizationService service;

    public IrpsRegularizationController(IrpsRegularizationService service) {
        this.service = service;
    }

    @GetMapping
    public List<IrpsRegularizationRowDTO> report() {
        return service.report();
    }

    @PostMapping("/approve")
    public List<IrpsRegularizationRowDTO> approve(@RequestBody @Valid ApproveIrpsRefundsRequest request) {
        return service.approve(request.payslipIds());
    }
}
