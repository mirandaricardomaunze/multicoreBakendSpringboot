package mz.multicore.erp.gui.sector.contingency;

import java.time.LocalDate;
import java.util.List;

/** Conta de levantamento como ficou no último carregamento com ligação (SA-C20 §3.1). */
public record PickupOfflineAccount(
        Long accountId,
        Long invoiceId,
        String invoiceNumber,
        Long clientId,
        String clientName,
        LocalDate deadline,
        String status,
        boolean invoiceActive,
        List<PickupOfflineLine> lines
) {
    public PickupOfflineAccount {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
