package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.DesktopApplication;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.client.HRApiClient;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import mz.multicore.erp.gui.components.UIHelper;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;

/**
 * <b>Driver</b> that runs the real HR UI against a real backend and photographs each tab.
 *
 * <p>It is not a test: it is a way to <i>see</i> the screens without clicking. It builds the
 * desktop context just as {@code DesktopApplication} builds it, logs in over HTTP, mounts
 * {@link HRPanel} in a 1382×736 window (the resolution validated on 2026-08-15) and writes one PNG
 * per tab.
 *
 * <p><b>Why this and not clicking:</b> a Swing panel that compiles can fail in mundane ways
 * (wrong column index in a renderer, null model, a load that blows up) and none of them
 * shows up in the compiler or the suite. They show up on first paint, which is exactly what this
 * driver forces.
 *
 * <p>Run with the backend up:
 * <pre>
 * java -cp "target/classes;target/test-classes;$(cat target/cp.txt)" \
 *      mz.multicore.erp.gui.HRPanelScreenshotDriver &lt;target-folder&gt;
 * </pre>
 */
public final class HRPanelScreenshotDriver {

    private static final int WIDTH = 1382;
    private static final int HEIGHT = 736;

    private HRPanelScreenshotDriver() {}

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "target/hr-screenshots");
        //noinspection ResultOfMethodCallIgnored
        out.toFile().mkdirs();

        ConfigurableApplicationContext context = new SpringApplicationBuilder(DesktopApplication.class)
                .web(WebApplicationType.NONE)
                .headless(false)
                .profiles("desktop")
                .run();

        DesktopApiConfig config = DesktopApiConfig.from(context.getEnvironment());
        DesktopSession session = new AuthApiClient(config).login("ana", "password");
        // The order of companies is not stable between startups: without choosing by name, the driver
        // photographs empty tables of another company and it looks like the screens load nothing.
        String wanted = args.length > 1 ? args[1] : null;
        DesktopSession.CompanyAccess company = session.companies().stream()
                .filter(c -> wanted == null || c.name().toLowerCase().contains(wanted.toLowerCase()))
                .findFirst()
                .orElse(session.companies().get(0));
        session.selectCompany(company.id());
        context.getBean(DesktopSessionStore.class).setSession(session);
        System.out.println("[driver] sessão: " + session.username() + " · empresa: " + company.name());

        HRApiClient hrApiClient = context.getBean(HRApiClient.class);

        SwingUtilities.invokeAndWait(() -> {
            // Without this the driver photographs with the default Look&Feel and makes a driver startup gap
            // look like a defect of the screens; see OccupationalHealthScreensDriver.
            UIHelper.loadAndApplySavedTheme();
            JFrame frame = new JFrame("Driver RH");
            UIHelper.registerMainWindow(frame);
            // The driver photographs screens; it does not print. Without a print client, the button
            // "Exportar PDF" diz-lhe isso em vez de estoirar.
            HRPanel panel = new HRPanel(hrApiClient, null);
            frame.setContentPane(panel);
            frame.setSize(WIDTH, HEIGHT);
            frame.setVisible(true);
            panel.onPanelSelected();
        });

        // Loading is asynchronous (loadAsync/SwingWorker): without this pause, the empty table
        // would be photographed and the driver would say everything was fine with nothing loaded.
        Thread.sleep(6000);

        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = (JFrame) java.awt.Frame.getFrames()[0];
            JTabbedPane tabs = findTabs(frame.getContentPane());
            if (tabs == null) {
                throw new IllegalStateException("Não encontrei a barra de separadores do RH.");
            }
            for (int i = 0; i < tabs.getTabCount(); i++) {
                tabs.setSelectedIndex(i);
                frame.validate();
                shoot(frame, out, i, tabs.getTitleAt(i));
            }
        });

        System.out.println("[driver] PNGs em " + out.toAbsolutePath());
        context.close();
        System.exit(0);
    }

    private static void shoot(JFrame frame, Path out, int index, String title) {
        try {
            BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
            frame.paint(image.getGraphics());
            String safe = title.replaceAll("[^A-Za-z0-9]+", "-").toLowerCase();
            File file = out.resolve(String.format("%02d-%s.png", index, safe)).toFile();
            ImageIO.write(image, "png", file);
            System.out.println("[driver] " + title + " → " + file.getName());
        } catch (Exception ex) {
            // Failing here is the result that matters: it means the tab does not paint.
            System.out.println("[driver] FALHOU a fotografar \"" + title + "\": " + ex);
            ex.printStackTrace(System.out);
        }
    }

    private static JTabbedPane findTabs(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof JTabbedPane tabs) {
                return tabs;
            }
            if (child instanceof Container nested) {
                JTabbedPane found = findTabs(nested);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
