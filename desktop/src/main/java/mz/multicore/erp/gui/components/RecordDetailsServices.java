package mz.multicore.erp.gui.components;

import mz.multicore.erp.desktop.client.AuditApiClient;
import mz.multicore.erp.desktop.client.PrintApiClient;

/**
 * The HTTP clients the details dialog needs. The dialog opens from any table (context menu, double click), far from
 * the panels that own the clients, so the main window registers them here once (docs/DETALHES_REGISTO_SPEC.md).
 */
public final class RecordDetailsServices {

    private static volatile PrintApiClient print;
    private static volatile AuditApiClient audit;

    private RecordDetailsServices() {
    }

    public static void register(PrintApiClient printClient, AuditApiClient auditClient) {
        print = printClient;
        audit = auditClient;
    }

    static PrintApiClient print() {
        return print;
    }

    static AuditApiClient audit() {
        return audit;
    }
}
