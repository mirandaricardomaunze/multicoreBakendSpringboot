package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.DesktopApplication;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import mz.multicore.erp.gui.components.Theme;
import mz.multicore.erp.gui.components.UIHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Live visual gallery (docs/GALERIA_VISUAL_SPEC.md §4): the real main window, signed in against a running backend
 * filled with review data, photographed module by module and tab by tab, in the three themes. Unlike
 * {@link VisualGalleryTest} the tables are full and the shell (menu, top bar, breadcrumb) is in the picture, and it
 * also covers the screens that build only inside the main window: Painel Inicial, POS and Login.
 * <pre>
 * python -I scripts/empresa-exemplo.py 8091 --volume
 * python -I scripts/galeria-dados.py 8091
 * mvn -o -pl desktop -am test -Dtest=LiveGalleryTest -Dsurefire.failIfNoSpecifiedTests=false \
 *     -Dgallery.live=http://127.0.0.1:8091
 * </pre>
 * Output: desktop/target/gallery/live/&lt;theme&gt;/*.png and live/manifest.json.
 */
class LiveGalleryTest {

    /** A common office laptop; below 1440 px the side menu starts collapsed (ECRA_CAMINHO_E_MENU_SPEC). */
    private static final int WIDTH = 1366;
    private static final int HEIGHT = 768;
    private static final Path OUT = Path.of("target", "gallery", "live");

    /** Main-window cards, in the order of the side menu. Sector cards are appended from {@link SectorModules}. */
    private static final List<String> CARDS = List.of(
            "dashboard", "pos", "comercial", "clientes", "crm", "compras", "stock", "armazens", "categorias",
            "financeiro", "contabilidade", "fiscal", "hr", "desempenho", "assets", "manufacturing", "fleet",
            "recurring", "quality", "approvals", "notifications", "auditoria_forense", "config");

    @Test
    @DisplayName("Galeria ao vivo: janela principal com dados de revisão, por módulo e separador, nos três temas")
    void liveGallery() throws Exception {
        String baseUrl = System.getProperty("gallery.live", "");
        assumeTrue(!baseUrl.isBlank(), "só corre com -Dgallery.live=<url do backend de revisão>");
        String user = System.getProperty("gallery.user", "ana");
        String password = System.getProperty("gallery.password", "password");
        long companyId = Long.getLong("gallery.company", 2L);

        java.util.Locale.setDefault(java.util.Locale.Category.FORMAT, mz.multicore.erp.architecture.format.DisplayLocale.NUMBERS);
        ConfigurableApplicationContext context = new SpringApplicationBuilder(DesktopApplication.class)
                .web(WebApplicationType.NONE)
                .headless(false)
                .profiles("desktop")
                // A command-line argument outranks application-desktop.properties (DESKTOP_API_BASE_URL);
                // a default property would not, and the gallery would photograph another backend.
                .run("--desktop.api.base-url=" + baseUrl);
        List<Map<String, String>> manifest = new ArrayList<>();
        Map<String, String> failures = new LinkedHashMap<>();
        // The company selector opens on the last company saved in Preferences (the Windows registry, shared with the
        // installed app): point it at the review company and put the person's own choice back afterwards.
        java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userNodeForPackage(MainFrame.class);
        String prefKey = "last_selected_company_id_" + user;
        String savedChoice = prefs.get(prefKey, null);
        prefs.putLong(prefKey, companyId);
        try {
            DesktopApiConfig config = DesktopApiConfig.from(context.getEnvironment());
            assertThat(config.baseUrl()).as("backend de revisão").isEqualTo(new DesktopApiConfig(baseUrl).baseUrl());
            AuthApiClient auth = new AuthApiClient(config);
            DesktopSession session = auth.login(user, password);
            session.selectCompany(companyId);
            context.getBean(DesktopSessionStore.class).setSession(session);
            CurrentUserContext.setCurrentUser(session.username(), session.activeRole());
            CurrentUserContext.setCurrentCompanyId(session.activeCompanyId());

            String only = System.getProperty("gallery.themes", "");
            for (Theme theme : List.of(Theme.LIGHT, Theme.DARK, Theme.HIGH_CONTRAST)) {
                if (!only.isBlank() && !List.of(only.split(",")).contains(theme.id)) continue;
                Path dir = OUT.resolve(theme.id);
                Files.createDirectories(dir);
                SwingUtilities.invokeAndWait(() -> UIHelper.applyTheme(theme));
                captureLogin(auth, theme, dir, manifest, failures);
                captureMainWindow(context, session, theme, dir, manifest, failures);
            }
        } finally {
            SwingUtilities.invokeAndWait(() -> { for (Window w : Window.getWindows()) w.dispose(); });
            CurrentUserContext.clear();
            context.close();
            if (savedChoice == null) prefs.remove(prefKey); else prefs.put(prefKey, savedChoice);
        }
        Files.writeString(OUT.resolve("manifest.json"), toJson(manifest));
        Files.writeString(OUT.resolve("failures.txt"), String.join("\n", failures.entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue()).toList()));
        System.out.println("Galeria ao vivo: " + manifest.size() + " imagens, " + failures.size() + " falhas");
        assertThat(manifest).isNotEmpty();
    }

    private static void captureLogin(AuthApiClient auth, Theme theme, Path dir, List<Map<String, String>> manifest,
                                     Map<String, String> failures) throws Exception {
        AtomicReference<JFrame> login = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                JFrame frame = new LoginDialog(auth, s -> { });
                prepare(frame);
                login.set(frame);
            });
            settle(login.get(), 800);
            SwingUtilities.invokeAndWait(() -> save(login.get(), dir, "00_login", theme, "Login", "", manifest));
        } catch (Exception e) {
            failures.put(theme.id + " login", ScreenFactory.rootMessage(e));
        } finally {
            SwingUtilities.invokeAndWait(() -> { if (login.get() != null) login.get().dispose(); });
        }
    }

    private static void captureMainWindow(ConfigurableApplicationContext context, DesktopSession session, Theme theme,
                                          Path dir, List<Map<String, String>> manifest,
                                          Map<String, String> failures) throws Exception {
        AtomicReference<MainFrame> holder = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = context.getBean(MainFrame.class);
            frame.applyAuthenticatedUser(session.displayName(), session.activeRole());
            prepare(frame);
            holder.set(frame);
        });
        MainFrame frame = holder.get();
        try {
            List<String> cards = new ArrayList<>(CARDS);
            cards.addAll(sectorCards(frame));
            int order = 1;
            for (String card : cards) {
                String prefix = String.format("%02d_%s", order++, card);
                try {
                    SwingUtilities.invokeAndWait(() -> navigate(frame, card));
                    settle(frame, 1500);
                    JTabbedPane tabs = visibleTabs(frame);
                    if (tabs == null) {
                        SwingUtilities.invokeAndWait(() -> save(frame, dir, prefix, theme, card, "", manifest));
                        continue;
                    }
                    int count = tabs.getTabCount();
                    for (int i = 0; i < count; i++) {
                        if (!tabs.isEnabledAt(i)) continue;
                        int index = i;
                        SwingUtilities.invokeAndWait(() -> {
                            try {
                                tabs.setSelectedIndex(index);
                            } catch (RuntimeException ignored) {
                                // a listener failed; the picture shows what the user would see
                            }
                        });
                        settle(frame, 1200);
                        String file = prefix + "__" + String.format("%02d", i);
                        SwingUtilities.invokeAndWait(() -> save(frame, dir, file, theme, card, tabs.getTitleAt(index), manifest));
                    }
                } catch (Exception e) {
                    failures.put(theme.id + " " + card, ScreenFactory.rootMessage(e));
                }
            }
        } finally {
            SwingUtilities.invokeAndWait(frame::dispose);
        }
    }

    /** Displayable at the target size without stealing the screen: peers exist, so layout and painting are real. */
    private static void prepare(JFrame frame) {
        frame.setExtendedState(JFrame.NORMAL);
        frame.setSize(WIDTH, HEIGHT);
        frame.addNotify();
        frame.validate();
    }

    private static void navigate(MainFrame frame, String card) {
        try {
            Method navigate = MainFrame.class.getDeclaredMethod("navigate", String.class);
            navigate.setAccessible(true);
            navigate.invoke(frame, card);
            frame.validate();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e.getCause() != null ? e.getCause() : e);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> sectorCards(MainFrame frame) {
        try {
            Field field = MainFrame.class.getDeclaredField("sectorModules");
            field.setAccessible(true);
            Object sectors = field.get(frame);
            if (sectors == null) return List.of();
            Field modules = SectorModules.class.getDeclaredField("modules");
            modules.setAccessible(true);
            return new ArrayList<>(((Map<String, ?>) modules.get(sectors)).keySet());
        } catch (ReflectiveOperationException e) {
            return List.of();
        }
    }

    /**
     * Waits until every central load of the window has ended ({@code UIHelper.loadAsync}) and then a quiet period
     * for workers outside it, draining the EDT each time. Gives up after 20 s; the picture then shows the wait.
     */
    private static void settle(Window window, long quietMillis) throws Exception {
        long deadline = System.currentTimeMillis() + 20_000;
        int quietChecks = 0;
        while (System.currentTimeMillis() < deadline && quietChecks < 3) {
            SwingUtilities.invokeAndWait(() -> { });
            quietChecks = activeLoads(window) == 0 ? quietChecks + 1 : 0;
            Thread.sleep(150);
        }
        Thread.sleep(quietMillis);
        SwingUtilities.invokeAndWait(() -> { });
        SwingUtilities.invokeAndWait(window::validate);
    }

    private static int activeLoads(Window window) {
        try {
            Class<?> support = Class.forName("mz.multicore.erp.gui.components.UiAsyncTaskSupport");
            Method active = support.getDeclaredMethod("activeLoads", Window.class);
            active.setAccessible(true);
            return (int) active.invoke(null, window);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** The first tab strip inside the card that is showing now. */
    private static JTabbedPane visibleTabs(MainFrame frame) throws Exception {
        AtomicReference<JTabbedPane> found = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                Field field = MainFrame.class.getDeclaredField("contentPanel");
                field.setAccessible(true);
                JPanel content = (JPanel) field.get(frame);
                for (Component card : content.getComponents()) {
                    if (card.isVisible() && card instanceof Container c) {
                        found.set(firstTabs(c));
                        return;
                    }
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        return found.get();
    }

    private static JTabbedPane firstTabs(Container root) {
        for (Component child : root.getComponents()) {
            if (!child.isVisible()) continue;
            if (child instanceof JTabbedPane tabs) return tabs;
            if (child instanceof Container c) {
                JTabbedPane found = firstTabs(c);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void save(JFrame frame, Path dir, String file, Theme theme, String card, String tab,
                             List<Map<String, String>> manifest) {
        frame.validate();
        JComponent root = frame.getRootPane();
        BufferedImage image = new BufferedImage(root.getWidth(), root.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(UIHelper.BG_DARK);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        root.paint(g);
        g.dispose();
        try {
            ImageIO.write(image, "png", dir.resolve(file + ".png").toFile());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        Map<String, String> entry = new LinkedHashMap<>();
        entry.put("theme", theme.id);
        entry.put("card", card);
        entry.put("tab", tab == null ? "" : tab);
        entry.put("file", theme.id + "/" + file + ".png");
        manifest.add(entry);
    }

    private static String toJson(List<Map<String, String>> manifest) {
        StringBuilder json = new StringBuilder("[\n");
        for (int i = 0; i < manifest.size(); i++) {
            json.append("  {");
            int k = 0;
            for (Map.Entry<String, String> f : manifest.get(i).entrySet()) {
                json.append(k++ > 0 ? ", " : "").append('"').append(f.getKey()).append("\": \"")
                        .append(f.getValue().replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
            }
            json.append(i < manifest.size() - 1 ? "},\n" : "}\n");
        }
        return json.append("]\n").toString();
    }
}
