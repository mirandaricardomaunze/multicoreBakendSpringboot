package mz.multicore.erp.modules.movimentos.controller;

import mz.multicore.erp.modules.movimentos.dto.MovimentoDTO;
import mz.multicore.erp.modules.movimentos.service.MovimentosService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Aggregated read of commercial movements. Protected by the {@code SecurityInterceptor}
 * like all of {@code /api/**} (401 without a token, 403 company without access).
 */
@RestController
@RequestMapping("/api/movimentos")
public class MovimentosController {

    private final MovimentosService movimentosService;

    public MovimentosController(MovimentosService movimentosService) {
        this.movimentosService = movimentosService;
    }

    @GetMapping
    public ResponseEntity<List<MovimentoDTO>> listar(
            @RequestParam Long companyId,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(movimentosService.listar(companyId, query, from, to));
    }
}
