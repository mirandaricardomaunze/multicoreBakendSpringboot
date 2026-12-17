package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * When called off the EDT (dialog constructors in tests), the modal progress dialog always
 * closes, even when the task finishes while it is still opening. Previously, the race left
 * the CI build hanging until the 30-minute limit.
 */
class RunWithProgressOffEdtTest {

    @Test
    void instantTasksNeverLeaveTheModalOpen() {
        assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ecrã (Xvfb no CI)");
        AtomicInteger succeeded = new AtomicInteger();

        assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
            for (int i = 0; i < 40; i++) {
                UIHelper.runWithProgress(null, "A carregar…", () -> "ok", r -> succeeded.incrementAndGet(), ex -> { });
            }
            // done() runs on the EDT and may arrive after the dialog closes: wait for it to drain.
            while (succeeded.get() < 40) {
                SwingUtilities.invokeAndWait(() -> { });
                Thread.sleep(20);
            }
        });

        assertEquals(40, succeeded.get());
    }
}
