package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.DesktopApplication;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.gui.components.UIHelper;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Path;

/**
 * Screenshots <b>any</b> panel of the application, by name, against a real backend.
 *
 * <p>Generalises {@link HRPanelScreenshotDriver}, which only knew how to mount HR. Panels receive
 * API clients in the constructor and those clients are beans, so the driver resolves the
 * arguments from the Spring context, by type, and mounts the panel without needing to know anything
 * about it. A parameter with no bean (optional ones, such as the transfers shortcut) is passed as
 * {@code null}, which is what the application itself does when it turns it off.
 *
 * <p><b>Why generalise:</b> the defect in the "Por página" selector, which truncated the value in
 * every paginated table in the system, was found in HR by chance, because that was the only module
 * anyone had opened. Presentation defects do not respect module boundaries; the tool
 * for seeing them should not either.
 *
 * <pre>
 * java -cp ... PanelScreenshotDriver &lt;folder&gt; &lt;company&gt; ComercialPanel POSPanel ComprasPanel
 * </pre>
 *
 * <p><b>What this driver does not mount, and why it does not need to:</b> the Stock and Purchases sub-panels
 * ({@code StockAlertsPanel}, {@code PurchaseOrdersPanel}, ...) receive the parent panel in the constructor and
 * do not exist on their own: they appear as tabs inside {@code StockPanel} and
 * {@code ComprasPanel}, which the driver mounts. Photographing them in isolation would be photographing the
 * same screen twice. Mounting the parent is enough, and it is what the user sees.
 */
public final class PanelScreenshotDriver {

    private static final int WIDTH = 1382;
    private static final int HEIGHT = 736;

    private PanelScreenshotDriver() {}

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "target/panels");
        //noinspection ResultOfMethodCallIgnored
        out.toFile().mkdirs();
        String wanted = args.length > 1 ? args[1] : null;

        ConfigurableApplicationContext context = new SpringApplicationBuilder(DesktopApplication.class)
                .web(WebApplicationType.NONE).headless(false).profiles("desktop").run();

        DesktopApiConfig config = DesktopApiConfig.from(context.getEnvironment());
        DesktopSession session = new AuthApiClient(config).login("ana", "password");
        DesktopSession.CompanyAccess company = session.companies().stream()
                .filter(c -> wanted == null || c.name().toLowerCase().contains(wanted.toLowerCase()))
                .findFirst().orElse(session.companies().get(0));
        session.selectCompany(company.id());
        context.getBean(DesktopSessionStore.class).setSession(session);
        System.out.println("[driver] " + session.username() + " · " + company.name()
                + " · perfil " + company.role());

        for (int i = 2; i < args.length; i++) {
            shootPanel(context, out, args[i], session, company);
        }

        System.out.println("[driver] PNGs em " + out.toAbsolutePath());
        context.close();
        System.exit(0);
    }

    private static void shootPanel(ConfigurableApplicationContext context, Path out,
                                   String simpleName, DesktopSession session,
                                   DesktopSession.CompanyAccess company) {
        try {
            // Accepts a simple name (mz.multicore.erp.gui.X) or a qualified one, for the panels that
            // vivem em sub-pacotes — a contabilidade está em gui.accounting.
            Class<?> type = Class.forName(simpleName.contains(".")
                    ? simpleName : "mz.multicore.erp.gui." + simpleName);
            Constructor<?> ctor = widestConstructor(type);
            Object[] argsForCtor = new Object[ctor.getParameterCount()];
            for (int i = 0; i < argsForCtor.length; i++) {
                Class<?> param = ctor.getParameterTypes()[i];
                try {
                    argsForCtor[i] = context.getBean(param);
                } catch (RuntimeException noBean) {
                    // Optional: the application also turns it off this way.
                    argsForCtor[i] = null;
                }
            }
            JPanel[] panel = new JPanel[1];
            JFrame[] window = new JFrame[1];
            SwingUtilities.invokeAndWait(() -> {
                try {
                    UIHelper.loadAndApplySavedTheme();
                    // It must be INSIDE the EDT: CurrentUserContext is a ThreadLocal, and it is on this
                    // thread that the panel is built. Populating it on the main thread is not enough:
                    // panels that ask for the active company when constructed (Comercial and POS)
                    // blew up with "Selecione uma empresa antes de continuar", and it looked like a panel defect.
                    // It is the same reason UIHelper copies the context over into
                    // de cada worker de fundo.
                    CurrentUserContext.setCurrentUser(session.username(), company.role());
                    CurrentUserContext.setCurrentCompanyId(company.id());
                    window[0] = new JFrame("Driver " + simpleName);
                    UIHelper.registerMainWindow(window[0]);
                    panel[0] = asPanel(ctor.newInstance(argsForCtor));
                    window[0].setContentPane(panel[0]);
                    window[0].setSize(WIDTH, HEIGHT);
                    window[0].setVisible(true);
                    selectIfPossible(panel[0]);
                } catch (Exception ex) {
                    // The cause is what matters; the InvocationTargetException on its own says nothing.
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    System.out.println("[driver] FALHOU a montar " + simpleName + ": " + cause);
                    for (StackTraceElement line : cause.getStackTrace()) {
                        if (line.getClassName().startsWith("mz.multicore")) {
                            System.out.println("[driver]     em " + line);
                            break;
                        }
                    }
                }
            });
            if (panel[0] == null) {
                return;
            }
            // Loading is asynchronous: taking the screenshot straight away gave empty tables and a false "all fine".
            Thread.sleep(7000);

            SwingUtilities.invokeAndWait(() -> {
                // The window created above, not Frame.getFrames()[0]: from the second panel onwards that one
                // points to an already closed window and the driver would photograph the previous one, or nothing.
                JFrame frame = window[0];
                JTabbedPane tabs = findTabs(frame.getContentPane());
                if (tabs == null) {
                    shoot(frame, out, simpleName, "unico");
                    return;
                }
                for (int i = 0; i < tabs.getTabCount(); i++) {
                    tabs.setSelectedIndex(i);
                    frame.validate();
                    shoot(frame, out, simpleName, String.format("%02d-%s", i, tabs.getTitleAt(i)));
                }
            });
            SwingUtilities.invokeAndWait(() -> {
                for (java.awt.Window open : java.awt.Window.getWindows()) {
                    open.dispose();
                }
            });
        } catch (Exception ex) {
            System.out.println("[driver] FALHOU " + simpleName + ": " + ex);
        }
    }

    /**
     * The <b>declared</b> constructors, not just the public ones: the sub-panels (Stock*, Purchase*)
     * are created by the parent panels and their constructor is package-private. With {@code getConstructors()}
     * the driver blew up with {@code ArrayIndexOutOfBoundsException} on ten panels and it looked as if
     * they would not mount, when the thing that would not mount was the driver.
     */
    private static Constructor<?> widestConstructor(Class<?> type) {
        Constructor<?>[] all = type.getDeclaredConstructors();
        if (all.length == 0) {
            throw new IllegalStateException(type.getSimpleName() + " não tem construtor visível");
        }
        Constructor<?> widest = all[0];
        for (Constructor<?> candidate : all) {
            if (candidate.getParameterCount() > widest.getParameterCount()) {
                widest = candidate;
            }
        }
        widest.setAccessible(true);
        return widest;
    }

    /**
     * Not everything called {@code ...Panel} <b>is</b> a panel.
     *
     * <p>Half of the Stock and Purchases screens are panel <i>builders</i>: package-private classes
     * with {@code buildPanel()}, not subclasses of {@code JPanel}. The driver accepts both
     * forms; without this, ten screens gave {@code ClassCastException} and it looked as if they would not mount.
     */
    private static JPanel asPanel(Object instance) throws Exception {
        if (instance instanceof JPanel ready) {
            return ready;
        }
        for (String name : new String[]{"buildPanel", "build", "getPanel", "panel"}) {
            try {
                Method builder = instance.getClass().getMethod(name);
                builder.setAccessible(true);
                Object built = builder.invoke(instance);
                if (built instanceof JPanel made) {
                    return made;
                }
            } catch (NoSuchMethodException ignored) {
                // tenta o nome seguinte
            }
        }
        throw new IllegalStateException(instance.getClass().getSimpleName()
                + " não é JPanel nem tem método que o construa");
    }

    /** Panels load when they are selected; without this everything was photographed empty. */
    private static void selectIfPossible(JPanel panel) {
        for (String name : new String[]{"onPanelSelected", "refresh", "reload"}) {
            try {
                Method method = panel.getClass().getMethod(name);
                method.invoke(panel);
                return;
            } catch (Exception ignored) {
                // the panel has no such hook; move on to the next one
            }
        }
    }

    private static void shoot(JFrame frame, Path out, String panel, String title) {
        try {
            BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
            frame.paint(image.getGraphics());
            String safe = (panel.substring(panel.lastIndexOf('.') + 1) + "-" + title).replaceAll("[^A-Za-z0-9]+", "-").toLowerCase();
            ImageIO.write(image, "png", out.resolve(safe + ".png").toFile());
            System.out.println("[driver] " + panel + " · " + title + " → " + safe + ".png");
        } catch (Exception ex) {
            // Failing here is the result that matters: the tab does not paint.
            System.out.println("[driver] FALHOU a fotografar " + panel + "/" + title + ": " + ex);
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
