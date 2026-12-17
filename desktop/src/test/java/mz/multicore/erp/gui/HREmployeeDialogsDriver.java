package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.DesktopApplication;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.client.HRApiClient;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.hr.dto.AbsenceDTO;
import mz.multicore.erp.modules.hr.dto.EmployeeDTO;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

/**
 * Photographs the HR <b>dialogs</b> that live outside the tabs: salary history, employee
 * documents and absence justification.
 *
 * <p>Sibling of {@link HRPanelScreenshotDriver}, which only covers tabs, and of
 * {@code OccupationalHealthScreensDriver}. It exists because these screens are <b>per-employee
 * dialogs</b> — a decision of §B4 — and therefore never appear in a tab photograph. That is
 * exactly where the layout defects of occupational health were hiding.
 *
 * <p>It installs the theme as {@code DesktopLauncher} does. Without that, it photographs with the factory Look&amp;Feel and
 * makes what is a missing driver startup step look like a defect of the screens.
 */
public final class HREmployeeDialogsDriver {

    private HREmployeeDialogsDriver() {}

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "target/hr-dialogs");
        //noinspection ResultOfMethodCallIgnored
        out.toFile().mkdirs();

        ConfigurableApplicationContext context = new SpringApplicationBuilder(DesktopApplication.class)
                .web(WebApplicationType.NONE).headless(false).profiles("desktop").run();

        DesktopApiConfig config = DesktopApiConfig.from(context.getEnvironment());
        DesktopSession session = new AuthApiClient(config).login("ana", "password");
        String wanted = args.length > 1 ? args[1] : null;
        DesktopSession.CompanyAccess company = session.companies().stream()
                .filter(c -> wanted == null || c.name().toLowerCase().contains(wanted.toLowerCase()))
                .findFirst().orElse(session.companies().get(0));
        session.selectCompany(company.id());
        context.getBean(DesktopSessionStore.class).setSession(session);

        HRApiClient hr = context.getBean(HRApiClient.class);
        EmployeeDTO employee = hr.getAllEmployees().stream().findFirst().orElseThrow();
        System.out.println("[driver] " + company.name() + " · colaborador " + employee.name());

        // Justifying an absence needs an absence to be selected. Without this the dialog does not open and the
        // driver reported "no dialog opened" as if it were a defect of the screen.
        AbsenceDTO absence = hr.getAllAbsences().stream().findFirst().orElse(null);
        System.out.println("[driver] falta para justificar: "
                + (absence == null ? "NENHUMA — semeie uma antes de correr" : absence.employeeName()));

        HREmployeeActions[] actions = new HREmployeeActions[1];
        HRTimeSheetPanel[] timeSheet = new HRTimeSheetPanel[1];
        SwingUtilities.invokeAndWait(() -> {
            UIHelper.loadAndApplySavedTheme();
            JFrame frame = new JFrame("Driver Diálogos RH");
            UIHelper.registerMainWindow(frame);
            // The driver photographs screens; it does not print. Without a print client, the button
            // "Exportar PDF" diz-lhe isso em vez de estoirar.
            HRPanel panel = new HRPanel(hr, null);
            frame.setContentPane(panel);
            frame.setSize(1382, 736);
            frame.setVisible(true);
            actions[0] = new HREmployeeActions(panel, () -> employee, () -> absence, () -> { });
            timeSheet[0] = new HRTimeSheetPanel(panel);
        });
        Thread.sleep(3000);

        shoot(out, "01-evolucao-salarial", () -> actions[0].openSalaryHistory());
        shoot(out, "02-documentos", () -> actions[0].openDocuments());
        shoot(out, "03-acrescimos-hora-extra", () -> timeSheet[0].openOvertimeRatesDialog());
        if (absence != null) {
            shoot(out, "04-justificar-falta", () -> actions[0].justifyAbsence());
        }

        System.out.println("[driver] PNGs em " + out.toAbsolutePath());
        context.close();
        System.exit(0);
    }

    private static void shoot(Path out, String name, Runnable open) throws Exception {
        SwingUtilities.invokeLater(open);
        Thread.sleep(6000);
        SwingUtilities.invokeAndWait(() -> {
            Window dialog = null;
            for (Window window : Window.getWindows()) {
                boolean candidate = window.isVisible() && window instanceof java.awt.Dialog;
                if (candidate && (dialog == null || window.getWidth() * window.getHeight()
                        > dialog.getWidth() * dialog.getHeight())) {
                    dialog = window;
                }
            }
            if (dialog == null) {
                System.out.println("[driver] FALHOU: " + name + " não abriu diálogo nenhum");
                return;
            }
            try {
                BufferedImage image = new BufferedImage(dialog.getWidth(), dialog.getHeight(),
                        BufferedImage.TYPE_INT_RGB);
                dialog.paint(image.getGraphics());
                ImageIO.write(image, "png", out.resolve(name + ".png").toFile());
                System.out.printf("[driver] %s → %s.png (%dx%d)%n",
                        name, name, dialog.getWidth(), dialog.getHeight());
            } catch (Exception ex) {
                System.out.println("[driver] FALHOU a fotografar " + name + ": " + ex);
            }
            dialog.setVisible(false);
            dialog.dispose();
        });
    }
}
