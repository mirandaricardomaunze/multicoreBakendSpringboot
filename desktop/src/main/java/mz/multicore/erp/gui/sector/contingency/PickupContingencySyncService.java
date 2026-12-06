package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.architecture.format.DisplayCounts;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import mz.multicore.erp.desktop.client.PickupApiClient;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.gui.components.UserErrors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Sends the offline pickup slips to the server in the background every 45 seconds and on "Sincronizar agora"
 * (SA-C20 §3.3), always for the active company of the open session.
 */
@org.springframework.stereotype.Component
@Profile("desktop")
public class PickupContingencySyncService {

    public static final int AUTO_SYNC_INTERVAL_SECONDS = 45;
    private static final int FIRST_TRY_SECONDS = 20;
    private static final Logger log = LoggerFactory.getLogger(PickupContingencySyncService.class);

    private static volatile PickupContingencySyncService active;

    private final PickupContingencySynchronizer synchronizer;
    private final DesktopSessionStore sessionStore;
    private final ScheduledExecutorService scheduler;

    public PickupContingencySyncService(PickupApiClient pickupApi, DesktopSessionStore sessionStore) {
        this.synchronizer = new PickupContingencySynchronizer(PickupContingencyQueue.shared(), pickupApi::issue);
        this.sessionStore = sessionStore;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "pickup-contingency-sync");
            t.setDaemon(true);
            return t;
        });
    }

    @PostConstruct
    public void start() {
        active = this;
        scheduler.scheduleWithFixedDelay(this::runAutoSync, FIRST_TRY_SECONDS, AUTO_SYNC_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void stop() {
        if (active == this) active = null;
        scheduler.shutdownNow();
    }

    /** The running service of this desktop, so the Material por Levantar screen can offer "Sincronizar agora". */
    public static Optional<PickupContingencySyncService> active() {
        return Optional.ofNullable(active);
    }

    /** The local queue shared with the Material por Levantar screen. */
    public PickupContingencyQueue queue() {
        return synchronizer.queue();
    }

    public int pendingCount() {
        Long companyId = sessionStore.findActiveCompanyId();
        return companyId == null ? 0 : queue().pendingCount(companyId);
    }

    private void runAutoSync() {
        Long companyId = sessionStore.findActiveCompanyId();
        if (companyId == null || queue().pendingCount(companyId) == 0) return;
        try {
            PickupContingencySyncResult result = synchronizer.sync(companyId);
            if (result.changedAnything()) {
                SwingUtilities.invokeLater(() -> ToastManager.show(null, feedbackOf(result), summary(result)));
            }
        } catch (RuntimeException e) {
            log.debug("Sincronização automática dos talões provisórios falhou: {}", e.getMessage());
        }
    }

    /** Manual "Sincronizar agora" with a progress indicator; {@code onComplete} runs on the EDT in every case. */
    public void triggerManualSync(Component parent, Runnable onComplete) {
        Long companyId = sessionStore.findActiveCompanyId();
        if (companyId == null || queue().pendingCount(companyId) == 0) {
            ToastManager.show(parent, FeedbackType.INFO, "Não há talões provisórios por sincronizar.");
            if (onComplete != null) onComplete.run();
            return;
        }
        UIHelper.runWithProgress(parent, "A sincronizar talões provisórios", () -> synchronizer.sync(companyId),
                result -> {
                    ToastManager.show(parent, feedbackOf(result), summary(result));
                    if (onComplete != null) onComplete.run();
                },
                ex -> {
                    ToastManager.show(parent, FeedbackType.ERROR,
                            UserErrors.message("sincronizar os talões provisórios", ex));
                    if (onComplete != null) onComplete.run();
                });
    }

    static FeedbackType feedbackOf(PickupContingencySyncResult result) {
        if (result.reviewNeeded() > 0 || (result.serverUnavailable() && result.synced() == 0)) return FeedbackType.WARNING;
        return FeedbackType.SUCCESS;
    }

    static String summary(PickupContingencySyncResult result) {
        StringBuilder text = new StringBuilder("Talões provisórios: ");
        text.append(DisplayCounts.of(result.synced(), "confirmado", "confirmados")).append(" como LV");
        if (result.reviewNeeded() > 0) {
            text.append(", ").append(DisplayCounts.of(result.reviewNeeded(), "recusado e enviado", "recusados e enviados")).append(" ao gestor (Para rever)");
        }
        if (result.stillPending() > 0) {
            text.append(", ").append(result.stillPending()).append(" ainda por sincronizar");
            if (result.serverUnavailable()) text.append(" (servidor sem resposta; volta a tentar sozinho)");
        }
        return text.append('.').toString();
    }
}
