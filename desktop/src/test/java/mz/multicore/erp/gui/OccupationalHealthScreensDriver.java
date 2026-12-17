package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.DesktopApplication;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.client.HRApiClient;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.hr.dto.EmployeeDTO;
import mz.multicore.erp.modules.hr.dto.OccupationalHealthExamDTO;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.List;

/**
 * <b>Driver</b> for the occupational health screens, which live in <i>dialogs</i> and therefore escape
 * {@link HRPanelScreenshotDriver} — that one photographs tabs.
 *
 * <p>Same reason for existing: a dialog that compiles can fail on first paint because of a wrong
 * column index, a null model or an unformatted value, and none of that shows up in the compiler or in the
 * suite. These three screens were born with eight columns where there used to be six, a combo box of
 * providers and two inner tabs — precisely the kind of change that blows up on paint.
 *
 * <p>It follows the real path: signs in over HTTP, builds the real {@link HRPanel} and invokes the action
 * as the user does. The dialogs are modal, so it is fired on the EDT and photographed from
 * outside — painting the window to an image, without depending on what is in front on screen.
 *
 * <pre>
 * java -cp "desktop/target/classes;desktop/target/test-classes;$(cat target/cp.txt)" \
 *      mz.multicore.erp.gui.OccupationalHealthScreensDriver &lt;folder&gt; [company]
 * </pre>
 */
public final class OccupationalHealthScreensDriver {

    private OccupationalHealthScreensDriver() {}

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "target/oh-screenshots");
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
        List<EmployeeDTO> employees = hr.getAllEmployees();
        if (employees.isEmpty()) {
            throw new IllegalStateException("Sem colaboradores na empresa " + company.name());
        }
        EmployeeDTO employee = employees.get(0);
        System.out.println("[driver] " + session.username() + " · " + company.name()
                + " · colaborador " + employee.name());

        HREmployeeActions[] actions = new HREmployeeActions[1];
        SwingUtilities.invokeAndWait(() -> {
            // The theme is installed in UIManager, and it is DesktopLauncher that does so at real startup.
            // Without this line the driver photographs the dialogs with the factory Look&Feel — light blue
            // background — and makes what is a missing driver startup step look like a defect of the screen.
            UIHelper.loadAndApplySavedTheme();
            JFrame frame = new JFrame("Driver Saúde Ocupacional");
            UIHelper.registerMainWindow(frame);
            // The driver photographs screens; it does not print. Without a print client, the button
            // "Exportar PDF" diz-lhe isso em vez de estoirar.
            HRPanel panel = new HRPanel(hr, null);
            frame.setContentPane(panel);
            frame.setSize(1382, 736);
            frame.setVisible(true);
            // ON THE EDT, and this is mandatory: CurrentUserContext is a ThreadLocal, and SignedInUser reads it
            // on the thread where the action runs. Populated on main, the EDT sees nothing, the role comes out empty
            // and a real ADMIN gets "apenas gestores podem consultar" — a failure that looks like
            // permissions but is threading. That is what this driver caught on the first attempt.
            CurrentUserContext.setCurrentUser(session.username(), company.role());
            CurrentUserContext.setCurrentCompanyId(company.id());
            actions[0] = new HREmployeeActions(panel, () -> employee, () -> null, () -> {});
        });

        List<OccupationalHealthExamDTO> history = hr.getOccupationalHealthHistory(employee.id());

        shootDialog(out, "01-historico", () -> actions[0].openOccupationalHealth(), 0);
        shootDialog(out, "02-formulario", () -> actions[0].openOccupationalHealthForm(employee), 0);
        // Two tabs inside the same dialog: "Sem exame" and "Custos do ano". Photographing only the
        // first left the second unseen, which is exactly how a screen goes unnoticed.
        shootDialog(out, "03-conformidade-sem-exame", () -> actions[0].openOccupationalHealthCompliance(), 0);
        shootDialog(out, "04-conformidade-custos", () -> actions[0].openOccupationalHealthCompliance(), 1);
        if (!history.isEmpty()) {
            shootDialog(out, "05-pagamento",
                    () -> actions[0].payOccupationalHealthExam(employee, history, 0), 0);
        }

        System.out.println("[driver] PNGs em " + out.toAbsolutePath());
        context.close();
        System.exit(0);
    }

    /**
     * Fires an action that opens a modal dialog and photographs it.
     *
     * <p>The modal blocks whoever opens it, so it goes in {@code invokeLater}: the EDT starts a secondary
     * event loop and keeps responding, which allows painting it afterwards. The pause exists
     * because loading is asynchronous — without it the progress bar would be photographed and the driver
     * would report that everything is fine.
     */
    /** The largest visible dialog — the progress bar is small and must not win the choice. */
    private static Window largestDialog() {
        Window found = null;
        for (Window window : Window.getWindows()) {
            boolean candidate = window.isVisible() && window instanceof java.awt.Dialog;
            if (candidate && (found == null || window.getWidth() * window.getHeight()
                    > found.getWidth() * found.getHeight())) {
                found = window;
            }
        }
        return found;
    }

    private static void selectTab(java.awt.Container container, int index) {
        if (container == null) {
            return;
        }
        for (java.awt.Component child : container.getComponents()) {
            if (child instanceof javax.swing.JTabbedPane tabs && tabs.getTabCount() > index) {
                tabs.setSelectedIndex(index);
                return;
            }
            if (child instanceof java.awt.Container nested) {
                selectTab(nested, index);
            }
        }
    }

    private static void shootDialog(Path out, String name, Runnable open, int tab) throws Exception {
        SwingUtilities.invokeLater(open);
        Thread.sleep(6000);
        if (tab > 0) {
            SwingUtilities.invokeAndWait(() -> selectTab(largestDialog(), tab));
            Thread.sleep(600);
        }
        SwingUtilities.invokeAndWait(() -> {
            Window dialog = largestDialog();
            if (dialog == null) {
                System.out.println("[driver] FALHOU: nenhum diálogo visível para \"" + name + "\"");
                return;
            }
            try {
                BufferedImage image = new BufferedImage(dialog.getWidth(), dialog.getHeight(),
                        BufferedImage.TYPE_INT_RGB);
                dialog.paint(image.getGraphics());
                File file = out.resolve(name + ".png").toFile();
                ImageIO.write(image, "png", file);
                System.out.println("[driver] " + name + " → " + file.getName()
                        + " (" + dialog.getWidth() + "x" + dialog.getHeight() + ")");
            } catch (Exception ex) {
                System.out.println("[driver] FALHOU a fotografar \"" + name + "\": " + ex);
                ex.printStackTrace(System.out);
            } finally {
                dialog.dispose();
            }
        });
    }
}
