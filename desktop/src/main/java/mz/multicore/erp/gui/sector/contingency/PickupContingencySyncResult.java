package mz.multicore.erp.gui.sector.contingency;

/**
 * Outcome of one synchronisation pass of the offline pickup queue (SA-C20 §3.3): slips accepted as normal LV
 * slips, slips refused and sent to the manager, slips still waiting, and whether the pass stopped because the
 * server could not take them now (network, session or server failure).
 */
public record PickupContingencySyncResult(int synced, int reviewNeeded, int stillPending, boolean serverUnavailable) {

    public static PickupContingencySyncResult nothingToSend() {
        return new PickupContingencySyncResult(0, 0, 0, false);
    }

    public boolean changedAnything() {
        return synced > 0 || reviewNeeded > 0;
    }
}
