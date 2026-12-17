package mz.multicore.erp.modules.movimentos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Read-only projection of a commercial document for the unified movements view.
 * It never exposes the originating JPA entity — only the fields needed for the listing.
 */
public record MovimentoDTO(
        MovimentoTipo tipo,
        Long documentId,
        String numero,
        String cliente,
        LocalDateTime data,
        String estado,
        BigDecimal total,
        String artigos,
        BigDecimal quantidade,
        String armazem
) {
    public MovimentoDTO(
            MovimentoTipo tipo,
            Long documentId,
            String numero,
            String cliente,
            LocalDateTime data,
            String estado,
            BigDecimal total
    ) {
        this(tipo, documentId, numero, cliente, data, estado, total, "", BigDecimal.ZERO, "—");
    }

    public MovimentoDTO(
            MovimentoTipo tipo,
            Long documentId,
            String numero,
            String cliente,
            LocalDateTime data,
            String estado,
            BigDecimal total,
            String artigos
    ) {
        this(tipo, documentId, numero, cliente, data, estado, total, artigos, BigDecimal.ZERO, "—");
    }
}
