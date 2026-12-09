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
 * Chamado fora do EDT (construtores de diálogos nos testes), o diálogo de progresso modal fecha
 * sempre — mesmo quando a tarefa acaba enquanto ele ainda está a abrir. Antes, a corrida deixava
 * o build do CI pendurado até ao limite de 30 minutos.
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
            // done() corre no EDT e pode chegar depois de o diálogo fechar: esperar que se esvazie.
            while (succeeded.get() < 40) {
                SwingUtilities.invokeAndWait(() -> { });
                Thread.sleep(20);
            }
        });

        assertEquals(40, succeeded.get());
    }
}
