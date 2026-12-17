package mz.multicore.erp.gui.sector.contingency;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Pickup accounts of a company and the date/time they were stored (SA-C20 §3.1). */
public record PickupOfflineSnapshot(Long companyId, LocalDateTime savedAt, List<PickupOfflineAccount> accounts) {

    public PickupOfflineSnapshot {
        accounts = accounts == null ? List.of() : List.copyOf(accounts);
    }

    public Optional<PickupOfflineAccount> account(Long accountId) {
        return accounts.stream().filter(a -> a.accountId().equals(accountId)).findFirst();
    }
}
