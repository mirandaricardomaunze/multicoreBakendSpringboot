package mz.multicore.erp.gui.sector.contingency;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Contas de levantamento de uma empresa e a data/hora em que foram guardadas (SA-C20 §3.1). */
public record PickupOfflineSnapshot(Long companyId, LocalDateTime savedAt, List<PickupOfflineAccount> accounts) {

    public PickupOfflineSnapshot {
        accounts = accounts == null ? List.of() : List.copyOf(accounts);
    }

    public Optional<PickupOfflineAccount> account(Long accountId) {
        return accounts.stream().filter(a -> a.accountId().equals(accountId)).findFirst();
    }
}
