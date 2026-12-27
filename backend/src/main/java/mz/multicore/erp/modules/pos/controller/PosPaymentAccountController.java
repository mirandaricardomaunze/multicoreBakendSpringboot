package mz.multicore.erp.modules.pos.controller;

import mz.multicore.erp.modules.pos.dto.PosPaymentAccountDTO;
import mz.multicore.erp.modules.pos.service.PosPaymentAccountService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pos/payment-accounts")
public class PosPaymentAccountController {

    private final PosPaymentAccountService service;

    public PosPaymentAccountController(PosPaymentAccountService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<PosPaymentAccountDTO>> list() {
        return ResponseEntity.ok(service.list());
    }
}
