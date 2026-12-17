package mz.multicore.erp.desktop;

import mz.multicore.erp.architecture.format.DisplayLocale;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.Locale;

/**
 * Desktop startup as a <b>thin client</b>.
 *
 * <p>Unlike the backend ({@code MulticoreApplication}), this context does <b>not</b> load the
 * database, JPA or the services/repositories/controllers of {@code mz.multicore.erp.modules.*}.
 * It scans only the UI layer ({@code mz.multicore.erp.gui}), the HTTP and session clients
 * ({@code mz.multicore.erp.desktop}) and the scale parser ({@code mz.multicore.erp.modules.pos.scale}).
 * All business logic lives in the backend and is accessed over HTTP; see {@code DesktopApiClient}
 * and the {@code baseUrl} configured in {@code DESKTOP_API_BASE_URL}.
 *
 * <p>Operational consequence: the desktop no longer <b>needs direct access to the database</b>,
 * so PostgreSQL can be reachable only by the backend.
 *
 * <p><b>Design notes.</b> It uses {@code @Configuration} + {@code @EnableAutoConfiguration}
 * (and not {@code @SpringBootApplication}) so that it is <b>not</b> a {@code @SpringBootConfiguration},
 * so it does not interfere with context discovery in the backend's integration tests. And it is
 * {@code @Profile("desktop")} so that, when {@code MulticoreApplication} scans
 * {@code mz.multicore.erp} (which includes this package), these exclusions do <b>not</b> leak into the backend
 * context; they are only active when the {@code desktop} profile is on (desktop startup).
 */
@Configuration
@Profile("desktop")
@EnableAutoConfiguration
@ComponentScan(basePackages = {
        "mz.multicore.erp.desktop",
        "mz.multicore.erp.gui",
        "mz.multicore.erp.modules.pos.scale"
})
public class DesktopApplication {

    public static void main(String[] args) {
        Locale.setDefault(Locale.Category.FORMAT, DisplayLocale.NUMBERS);
        // Global handler for silent exceptions on the EDT (Event Dispatch Thread).
        // Without this, errors in invokeLater are swallowed and never show up in the logs.
        System.setProperty("sun.awt.exception.handler", java.awt.EventQueue.class.getName());
        System.setProperty("flatlaf.useWindowDecorations", "true");
        javax.swing.JFrame.setDefaultLookAndFeelDecorated(true);
        javax.swing.JDialog.setDefaultLookAndFeelDecorated(true);
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            System.err.println("[ERRO NÃO TRATADO] em thread '" + thread.getName() + "':");
            throwable.printStackTrace(System.err);
            if (throwable instanceof VirtualMachineError) {
                System.exit(1);
            }
            try {
                javax.swing.SwingUtilities.invokeLater(() -> {
                    String msg = throwable.getMessage() != null && !throwable.getMessage().isBlank()
                            ? throwable.getMessage()
                            : throwable.getClass().getSimpleName();
                    mz.multicore.erp.gui.components.ModernMessageDialog.showSafely(
                            mz.multicore.erp.gui.components.FeedbackType.WARNING,
                            "Multicore ERP — Aviso do Sistema",
                            "Ocorreu um erro operacional inesperado:\n" + msg + "\n\nConsulte o registo de suporte para mais detalhes.");
                });
            } catch (Throwable ignored) {
            }
        });

        ConfigurableApplicationContext context = new SpringApplicationBuilder(DesktopApplication.class)
                .web(WebApplicationType.NONE)   // no embedded server: the UI is an HTTP client, not a server
                .headless(false)
                .profiles("desktop")
                .run(args);

        new DesktopLauncher(context).launch();
    }
}
