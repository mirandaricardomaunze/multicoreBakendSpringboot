package mz.multicore.erp.modules.pos.controller;

import mz.multicore.erp.modules.pos.dto.PosOwnSalesDTO;
import mz.multicore.erp.modules.pos.service.PosOwnSalesService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pos/sessions")
public class PosOwnSalesController {

    private final PosOwnSalesService ownSalesService;

    public PosOwnSalesController(PosOwnSalesService ownSalesService) {
        this.ownSalesService = ownSalesService;
    }

    @GetMapping("/{sessionId}/own-sales")
    public ResponseEntity<PosOwnSalesDTO> getOwnSales(@PathVariable Long sessionId) {
        return ResponseEntity.ok(ownSalesService.inSession(sessionId));
    }
}
