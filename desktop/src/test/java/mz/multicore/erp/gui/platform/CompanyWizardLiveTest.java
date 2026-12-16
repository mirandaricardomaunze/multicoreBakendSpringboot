package mz.multicore.erp.gui.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.DesktopApplication;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.client.PlatformApiClient;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.InlineFeedbackPanel;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.StepIndicator;
import mz.multicore.erp.modules.company.model.CompanyLegalForm;
import mz.multicore.erp.modules.company.model.MozambiqueProvince;
import mz.multicore.erp.modules.platform.dto.PlatformCompanyDTO;
import mz.multicore.erp.modules.subscription.dto.SubscriptionDTO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Live run of the manual checks CP-50..CP-54 (docs/EMPRESA_CADASTRO_PROFISSIONAL_HARNESS.md): the real
 * registration wizard, driven on screen against a review backend with a fresh database. Opt-in only:
 *
 * <pre>
 * mvn -o -pl desktop -am test -Dtest=CompanyWizardLiveTest -Dsurefire.failIfNoSpecifiedTests=false \
 *     -Dcp.live=http://127.0.0.1:8092 -Dcp.superadmin.password=...
 * </pre>
 *
 * Evidence (screenshots, invoice PDF and text) goes to {@code desktop/target/cp-live/}.
 */
class CompanyWizardLiveTest {

    private static final Path OUT = Path.of("target", "cp-live");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final List<String> evidence = new ArrayList<>();
    private DesktopSession adminSession;

    @Test
    @DisplayName("CP-50..CP-54 ao vivo: assistente de registo de empresa contra um backend de revisão")
    void companyWizardLive() throws Exception {
        String baseUrl = System.getProperty("cp.live", "");
        assumeTrue(!baseUrl.isBlank(), "só corre com -Dcp.live=<url do backend de revisão>");
        String superPassword = System.getProperty("cp.superadmin.password", "");
        Files.createDirectories(OUT);
        String stamp = String.valueOf(System.currentTimeMillis() % 1_000_000);
        String nuit = "4" + String.format("%08d", Long.parseLong(stamp));
        String adminUser = "admin.cp" + stamp;
        String adminPassword = "Cadastro2026x";

        java.util.Locale.setDefault(java.util.Locale.Category.FORMAT, mz.multicore.erp.architecture.format.DisplayLocale.NUMBERS);
        ConfigurableApplicationContext context = new SpringApplicationBuilder(DesktopApplication.class)
                .web(WebApplicationType.NONE).headless(false).profiles("desktop")
                .run("--desktop.api.base-url=" + baseUrl);
        try {
            DesktopApiConfig config = DesktopApiConfig.from(context.getEnvironment());
            assertThat(config.baseUrl()).as("backend de revisão").isEqualTo(new DesktopApiConfig(baseUrl).baseUrl());
            AuthApiClient auth = new AuthApiClient(config);
            DesktopSession superSession = auth.login("superadmin", superPassword);
            context.getBean(DesktopSessionStore.class).setSession(superSession);
            CurrentUserContext.setCurrentUser(superSession.username(), superSession.activeRole());
            PlatformApiClient api = context.getBean(PlatformApiClient.class);

            cp50(api);
            PlatformCompanyDTO created = cp51(api, auth, nuit, adminUser, adminPassword);
            cp52(baseUrl, auth, created, adminUser, adminPassword);
            cp53(api, created);
            cp54(api, adminUser);
        } finally {
            SwingUtilities.invokeAndWait(() -> { for (Window w : Window.getWindows()) w.dispose(); });
            CurrentUserContext.clear();
            context.close();
            Files.writeString(OUT.resolve("evidence.txt"), String.join("\n", evidence));
        }
    }

    // ------------------------------------------------------------------ CP-50

    private void cp50(PlatformApiClient api) throws Exception {
        Wizard w = open(api, null);
        onEdt(() -> {
            w.fields().name.setText("Teste Sem NUIT, Lda");
            w.next().doClick();
        });
        settle();
        shot(w, "CP-50_passo1_sem_nuit");
        onEdt(() -> {
            assertThat(w.indicator().current()).as("CP-50 continua no passo 1").isZero();
            assertThat(w.stepFeedback().isVisible()).as("CP-50 aviso visível").isTrue();
            assertThat(w.stepFeedback().feedbackType()).isEqualTo(FeedbackType.WARNING);
            assertThat(w.stepFeedback().messageText()).contains("NUIT");
            assertThat(w.fields().taxId.getClientProperty("validationError")).as("CP-50 campo NUIT marcado").isNotNull();
            assertThat(w.fields().taxId.isFocusOwner()).as("CP-50 cursor no NUIT").isTrue();
            evidence.add("CP-50 OK: passo 1, aviso «" + w.stepFeedback().titleText() + "» — "
                    + w.stepFeedback().messageText().replaceAll("<[^>]+>", "") + "; NUIT marcado a vermelho e com o cursor");
        });
        close(w);
    }

    // ------------------------------------------------------------------ CP-51

    private PlatformCompanyDTO cp51(PlatformApiClient api, AuthApiClient auth, String nuit,
                                    String adminUser, String adminPassword) throws Exception {
        Wizard w = open(api, null);
        onEdt(() -> {
            CompanyFormFields f = w.fields();
            f.name.setText("Ferragens Cadastro Teste, Lda");
            f.tradeName.setText("Ferragens do Bairro");
            f.taxId.setText(nuit);
            CompanyFormFields.select(f.legalForm, CompanyLegalForm.PRIVATE_LIMITED);
            f.logo[0] = logoPng();
            w.next().doClick();
        });
        settle();
        shot(w, "CP-51_passo2_morada");
        onEdt(() -> {
            CompanyFormFields f = w.fields();
            f.address.setText("Avenida Eduardo Mondlane, 1450");
            f.neighborhood.setText("Bairro Central");
            f.city.setText("Matola");
            CompanyFormFields.select(f.province, MozambiqueProvince.values()[1]);
            f.phone.setText("+258 84 123 4567");
            f.email.setText("geral@ferragens-teste.co.mz");
            w.next().doClick();
        });
        settle();
        onEdt(() -> {
            CompanyFormFields f = w.fields();
            f.registryNumber.setText("100234567");
            f.shareCapital.setText("50 000,00");
            f.activityCode.setText("47520");
            f.bankName.setText("Banco Comercial de Teste");
            f.bankAccountNumber.setText("000800001234567890123");
        });
        shot(w, "CP-51_passo3_legal_banco");
        onEdt(() -> w.next().doClick());
        settle();
        onEdt(() -> {
            CompanyAdminStep a = w.admin();
            a.adminName.setText("Administrador de Teste");
            a.username.setText(adminUser);
            a.password.setText(adminPassword);
            a.passwordConfirm.setText(adminPassword);
        });
        shot(w, "CP-51_passo4_admin_plano");
        onEdt(() -> {
            assertThat(w.indicator().current()).as("CP-51 no passo 4").isEqualTo(3);
            assertThat(w.admin().planLabel()).startsWith("Avaliação");
            w.dialog().submit();
        });
        waitClosedOrError(w);
        assertThat(w.dialog().getDialog().isDisplayable())
                .as("CP-51 diálogo fechado depois do registo: " + onEdtGet(() -> w.dialog().getDialog().isDisplayable()
                        ? feedbackOf(w.dialog()) : "")).isFalse();
        Object outcome = w.field("outcome");
        assertThat(outcome).as("CP-51 resultado do registo").isNotNull();
        assertThat((boolean) outcome.getClass().getMethod("logoFailed").invoke(outcome)).as("logótipo gravado").isFalse();

        PlatformCompanyDTO created = api.listCompanies().stream()
                .filter(c -> nuit.equals(c.taxId())).findFirst().orElseThrow();
        Method locality = PlatformCompaniesView.class.getDeclaredMethod("locality", mz.multicore.erp.modules.platform.dto.CompanyProfile.class);
        locality.setAccessible(true);
        String shownLocality = (String) locality.invoke(null, created.profile());
        assertThat(shownLocality).as("CP-51 localidade na lista").startsWith("Matola");
        assertThat(created.hasLogo()).as("CP-51 logótipo").isTrue();

        // A new administrator must set up two-factor authentication on first login, as on screen.
        DesktopSession adminSession = auth.login(adminUser, adminPassword, totpPrompts());
        this.adminSession = adminSession;
        assertThat(adminSession.companies()).extracting(DesktopSession.CompanyAccess::id).contains(created.id());
        SubscriptionDTO sub = api.listOverview().stream()
                .filter(s -> created.id().equals(s.companyId())).findFirst().orElseThrow();
        // The trial is the plan; the state column says whether it is running (Activa) or not.
        assertThat(sub.planLabel()).as("CP-51 plano em avaliação").isEqualTo("Avaliação");
        assertThat(sub.validUntil()).as("CP-51 30 dias de avaliação").isEqualTo(java.time.LocalDate.now().plusDays(30));
        evidence.add("CP-51 OK: empresa #" + created.id() + " «" + created.name() + "», localidade «" + shownLocality
                + "», logótipo gravado; " + adminUser + " entrou com papel "
                + adminSession.companies().get(0).role() + "; assinatura: plano «" + sub.planLabel() + "», estado «"
                + sub.statusLabel() + "», válida até " + sub.validUntil());
        return created;
    }

    // ------------------------------------------------------------------ CP-52

    private void cp52(String baseUrl, AuthApiClient auth, PlatformCompanyDTO company,
                      String adminUser, String adminPassword) throws Exception {
        DesktopSession admin = adminSession;
        Http http = new Http(baseUrl, admin.token(), company.id());
        // First use of a new company: the manager accepts the licence contract, as the program asks.
        JsonNode terms = http.get("/api/license/current");
        if (!terms.path("accepted").asBoolean()) {
            Field declaration = mz.multicore.erp.desktop.client.LicenseApiClient.class.getDeclaredField("REPRESENTATION_DECLARATION");
            declaration.setAccessible(true);
            http.post("/api/license/accept", JSON.createObjectNode()
                    .put("version", terms.path("version").asText()).put("sha256", terms.path("sha256").asText())
                    .put("authorizedRepresentative", true).put("declaration", (String) declaration.get(null)));
        }
        JsonNode warehouses = http.get("/api/inventory/warehouses?companyId=" + company.id());
        JsonNode rates = http.get("/api/fiscal/tax-rates");
        long vat = -1;
        for (JsonNode r : rates) if ("IVA16".equals(r.path("code").asText())) vat = r.path("id").asLong();
        Files.writeString(OUT.resolve("CP-52_taxas.json"), rates.toString());
        if (vat < 0) {
            // Finding: a company registered by the wizard starts with no tax rates. The manager adds
            // IVA 16% in Fiscal, which links the shared rate, before the first invoice.
            evidence.add("CP-52 ACHADO: a empresa nova não tem nenhuma taxa de IVA (" + rates.size()
                    + " taxas); IVA16 adicionado em Fiscal antes da primeira fatura");
            JsonNode added = http.post("/api/fiscal/tax-rates", JSON.createObjectNode()
                    .put("code", "IVA16").put("name", "IVA Normal (16%)").put("type", "IVA_STANDARD").put("rate", 0.16));
            vat = added.path("id").asLong();
        }
        JsonNode categories = http.get("/api/product-categories?companyId=" + company.id());

        var product = JSON.createObjectNode()
                .put("sku", "CP52-01").put("reference", "CP52-01").put("name", "Serviço de montagem")
                .put("unitPrice", 1000).put("purchasePrice", 0).put("minStock", 0).put("unitsPerBox", 1)
                .put("saleType", "UNIT").put("stockTracked", false).put("taxRateId", vat);
        if (categories.size() > 0) product.put("categoryId", categories.get(0).path("id").asLong());
        JsonNode savedProduct = http.post("/api/comercial/products", product);
        JsonNode client = http.post("/api/comercial/clients", JSON.createObjectNode()
                .put("name", "Cliente do Teste CP-52, Lda").put("taxId", "400000052")
                .put("address", "Rua da Resistência, 10, Maputo").put("paymentTermsDays", 30));
        var invoiceBody = JSON.createObjectNode()
                .put("clientId", client.path("id").asLong()).put("companyId", company.id());
        long warehouseId;
        if (warehouses.size() > 0) {
            warehouseId = warehouses.get(0).path("id").asLong();
        } else {
            evidence.add("CP-52 ACHADO: a empresa nova não tem nenhum armazém; criado «Loja» antes da primeira fatura");
            warehouseId = http.post("/api/inventory/warehouses", JSON.createObjectNode()
                    .put("name", "Loja").put("warehouseNumber", "ARM-01").put("companyId", company.id())
                    .put("type", "STORE").put("allowsSales", true)).path("id").asLong();
        }
        invoiceBody.put("warehouseId", warehouseId);
        invoiceBody.putArray("lines").addObject()
                .put("productId", savedProduct.path("id").asLong()).put("quantity", 2)
                .put("taxRate", 0.16).put("discountPercentage", 0);
        JsonNode invoice = http.post("/api/comercial/invoices", invoiceBody);

        byte[] pdf = http.bytes("/api/print/invoice/" + invoice.path("id").asLong());
        Files.write(OUT.resolve("CP-52_fatura_A4.pdf"), pdf);
        String text;
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            text = new PDFTextStripper().getText(doc);
        }
        Files.writeString(OUT.resolve("CP-52_fatura_A4.txt"), text);
        String flat = text.replaceAll("\\s+", " ");
        assertThat(flat).as("CP-52 nome comercial").containsIgnoringCase("Ferragens do Bairro");
        assertThat(flat).as("CP-52 razão social").contains("Ferragens Cadastro Teste, Lda");
        assertThat(flat).as("CP-52 linha legal").contains("Lda · Matrícula n.º 100234567").contains("CAE 47520");
        assertThat(flat).as("CP-52 morada composta").contains("Avenida Eduardo Mondlane, 1450").contains("Bairro Central").contains("Matola");
        assertThat(flat).as("CP-52 conta bancária").contains("Banco Comercial de Teste").contains("000800001234567890123");
        evidence.add("CP-52 OK: fatura " + invoice.path("number").asText(invoice.path("id").asText())
                + " A4 com nome comercial, razão social, matrícula, morada composta e conta bancária (PDF em target/cp-live)");
    }

    // ------------------------------------------------------------------ CP-53

    private void cp53(PlatformApiClient api, PlatformCompanyDTO company) throws Exception {
        PlatformCompanyDTO fresh = api.listCompanies().stream()
                .filter(c -> c.id().equals(company.id())).findFirst().orElseThrow();
        Wizard w = open(api, fresh);
        onEdt(() -> {
            // A real click on the third slot of the step indicator, as a person would do.
            StepIndicator ind = w.indicator();
            int slot = ind.getWidth() / 3;
            java.awt.event.MouseEvent click = new java.awt.event.MouseEvent(ind, java.awt.event.MouseEvent.MOUSE_CLICKED,
                    System.currentTimeMillis(), 0, slot * 2 + slot / 2, ind.getHeight() / 2, 1, false);
            for (var l : ind.getMouseListeners()) l.mouseClicked(click);
        });
        settle();
        shot(w, "CP-53_editar_passo3");
        onEdt(() -> {
            CompanyFormFields f = w.fields();
            assertThat(w.indicator().current()).as("CP-53 abriu o passo 3 directamente").isEqualTo(2);
            assertThat(f.registryNumber.getText()).isEqualTo("100234567");
            assertThat(f.activityCode.getText()).isEqualTo("47520");
            assertThat(f.shareCapital.getText()).isEqualTo("50000");
            assertThat(f.name.getText()).isEqualTo("Ferragens Cadastro Teste, Lda");
            assertThat(f.taxId.isEnabled() || f.taxId.isEditable()).as("CP-53 NUIT bloqueado").isFalse();
            ModernButton save = findButton(w.dialog().getDialog(), "Guardar");
            assertThat(save).as("CP-53 botão Guardar").isNotNull();
            assertThat(save.isShowing()).as("CP-53 Guardar visível").isTrue();
            evidence.add("CP-53 OK: edição abriu no passo 3 com matrícula, CAE e capital preenchidos; NUIT bloqueado; «Guardar» visível");
        });
        close(w);
    }

    // ------------------------------------------------------------------ CP-54

    private void cp54(PlatformApiClient api, String existingUser) throws Exception {
        int before = api.listCompanies().size();
        String nuit = "4" + String.format("%08d", (System.nanoTime() / 1000) % 100_000_000);
        Wizard w = open(api, null);
        onEdt(() -> {
            CompanyFormFields f = w.fields();
            f.name.setText("Empresa Com Utilizador Repetido, Lda");
            f.taxId.setText(nuit);
            w.next().doClick();
            w.next().doClick();
            w.next().doClick();
            CompanyAdminStep a = w.admin();
            a.adminName.setText("Outro Administrador");
            a.username.setText(existingUser);
            a.password.setText("Repetido2026x");
            a.passwordConfirm.setText("Repetido2026x");
            w.dialog().submit();
        });
        waitClosedOrError(w);
        shot(w, "CP-54_utilizador_repetido");
        String error = onEdtGet(() -> feedbackOf(w.dialog()));
        assertThat(w.dialog().getDialog().isDisplayable()).as("CP-54 diálogo continua aberto").isTrue();
        assertThat(error).as("CP-54 erro no diálogo").isNotBlank();
        int after = api.listCompanies().size();
        assertThat(after).as("CP-54 nenhuma empresa criada").isEqualTo(before);
        assertThat(api.listCompanies()).noneMatch(c -> nuit.equals(c.taxId()));
        evidence.add("CP-54 OK: erro no diálogo «" + error + "»; empresas antes " + before + ", depois " + after);
        close(w);
    }

    // ------------------------------------------------------------------ wizard driver

    private record Wizard(Object target) {
        Object field(String name) throws Exception {
            Field f = CompanyWizardDialog.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        }
        private <T> T get(String name, Class<T> type) {
            try { return type.cast(field(name)); } catch (Exception e) { throw new IllegalStateException(e); }
        }
        CompanyFormFields fields() { return get("fields", CompanyFormFields.class); }
        CompanyAdminStep admin() { return get("admin", CompanyAdminStep.class); }
        ModernFormDialog dialog() { return get("dialog", ModernFormDialog.class); }
        ModernButton next() { return get("nextButton", ModernButton.class); }
        StepIndicator indicator() { return get("indicator", StepIndicator.class); }
        InlineFeedbackPanel stepFeedback() { return get("stepFeedback", InlineFeedbackPanel.class); }
    }

    private static Wizard open(PlatformApiClient api, PlatformCompanyDTO existing) throws Exception {
        AtomicReference<Object> ref = new AtomicReference<>();
        onEdt(() -> {
            try {
                Constructor<CompanyWizardDialog> c = CompanyWizardDialog.class.getDeclaredConstructor(
                        Window.class, PlatformApiClient.class, PlatformCompanyDTO.class);
                c.setAccessible(true);
                ref.set(c.newInstance(null, api, existing));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        Wizard w = new Wizard(ref.get());
        SwingUtilities.invokeLater(() -> w.dialog().showDialog());
        long until = System.currentTimeMillis() + 10_000;
        while (!onEdtGet(() -> w.dialog().getDialog().isShowing()) && System.currentTimeMillis() < until) Thread.sleep(100);
        settle();
        return w;
    }

    private static void close(Wizard w) throws Exception {
        onEdt(() -> w.dialog().getDialog().dispose());
        settle();
    }

    private static void waitClosedOrError(Wizard w) throws Exception {
        long until = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < until) {
            boolean done = onEdtGet(() -> !w.dialog().getDialog().isDisplayable() || !feedbackOf(w.dialog()).isBlank());
            if (done) break;
            Thread.sleep(200);
        }
        settle();
    }

    private static String feedbackOf(ModernFormDialog dialog) {
        try {
            Field f = ModernFormDialog.class.getDeclaredField("feedbackPanel");
            f.setAccessible(true);
            InlineFeedbackPanel p = (InlineFeedbackPanel) f.get(dialog);
            if (!p.isVisible() || p.feedbackType() == null) return "";
            String title = p.titleText() == null ? "" : p.titleText();
            String msg = p.messageText() == null ? "" : p.messageText();
            return (title + " " + msg).replaceAll("<[^>]+>", "").trim();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static ModernButton findButton(java.awt.Container root, String text) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof ModernButton b && text.equals(b.getText())) return b;
            if (c instanceof java.awt.Container k) {
                ModernButton found = findButton(k, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void shot(Wizard w, String name) throws Exception {
        AtomicReference<BufferedImage> img = new AtomicReference<>();
        onEdt(() -> {
            JDialog d = w.dialog().getDialog();
            if (!d.isDisplayable()) return;
            JComponent root = d.getRootPane();
            BufferedImage image = new BufferedImage(Math.max(1, root.getWidth()), Math.max(1, root.getHeight()), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            root.paint(g);
            g.dispose();
            img.set(image);
        });
        if (img.get() != null) ImageIO.write(img.get(), "png", OUT.resolve(name + ".png").toFile());
    }

    private static byte[] logoPng() {
        try {
            BufferedImage image = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.setColor(new Color(0x1F6FEB));
            g.fillRect(0, 0, 120, 120);
            g.setColor(Color.WHITE);
            g.fillOval(30, 30, 60, 60);
            g.dispose();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void settle() throws Exception {
        Thread.sleep(600);
        SwingUtilities.invokeAndWait(() -> {});
    }

    private static void onEdt(Runnable r) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try { r.run(); } catch (Throwable t) { error.set(t); }
        });
        if (error.get() instanceof AssertionError a) throw a;
        if (error.get() instanceof RuntimeException e) throw e;
        if (error.get() != null) throw new IllegalStateException(error.get());
    }

    private static <T> T onEdtGet(Callable<T> c) throws Exception {
        AtomicReference<T> ref = new AtomicReference<>();
        onEdt(() -> {
            try { ref.set(c.call()); } catch (Exception e) { throw new IllegalStateException(e); }
        });
        return ref.get();
    }

    private AuthApiClient.SecurityPrompts totpPrompts() {
        AtomicReference<String> secret = new AtomicReference<>();
        return new AuthApiClient.SecurityPrompts() {
            @Override public String twoFactorCode() { return totp(secret.get()); }
            @Override public String newPassword() { return null; }
            @Override public String setupCode(String s) { secret.set(s); return totp(s); }
        };
    }

    /** RFC 6238 code (HmacSHA1, 30 s, 6 digits) from a Base32 secret, as an authenticator app computes it. */
    private static String totp(String base32) {
        try {
            String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
            String clean = base32.replace("=", "").replace(" ", "").toUpperCase();
            ByteArrayOutputStream key = new ByteArrayOutputStream();
            int buffer = 0, bits = 0;
            for (char ch : clean.toCharArray()) {
                buffer = (buffer << 5) | alphabet.indexOf(ch);
                bits += 5;
                if (bits >= 8) { key.write((buffer >> (bits - 8)) & 0xFF); bits -= 8; }
            }
            long counter = System.currentTimeMillis() / 1000 / 30;
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA1");
            mac.init(new javax.crypto.spec.SecretKeySpec(key.toByteArray(), "HmacSHA1"));
            byte[] h = mac.doFinal(java.nio.ByteBuffer.allocate(8).putLong(counter).array());
            int o = h[h.length - 1] & 0x0F;
            int bin = ((h[o] & 0x7F) << 24) | ((h[o + 1] & 0xFF) << 16) | ((h[o + 2] & 0xFF) << 8) | (h[o + 3] & 0xFF);
            return String.format("%06d", bin % 1_000_000);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ HTTP for CP-52

    private record Http(String base, String token, long companyId) {
        private static final HttpClient CLIENT = HttpClient.newHttpClient();

        private HttpRequest.Builder req(String path) {
            return HttpRequest.newBuilder(URI.create(base + path))
                    .header("Authorization", "Bearer " + token)
                    .header("X-Company-Id", String.valueOf(companyId))
                    .header("X-Client-Version", System.getProperty("cp.client.version", "1.0.4"))
                    .header("Content-Type", "application/json");
        }

        JsonNode get(String path) throws Exception {
            return send(req(path).GET().build(), path);
        }

        JsonNode post(String path, JsonNode body) throws Exception {
            return send(req(path).POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build(), path);
        }

        byte[] bytes(String path) throws Exception {
            HttpResponse<byte[]> r = CLIENT.send(req(path).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            assertThat(r.statusCode()).as("GET " + path).isEqualTo(200);
            return r.body();
        }

        private JsonNode send(HttpRequest request, String path) throws Exception {
            HttpResponse<String> r = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            assertThat(r.statusCode()).as(request.method() + " " + path + " → " + r.body()).isBetween(200, 201);
            return r.body().isBlank() ? JSON.createObjectNode() : JSON.readTree(r.body());
        }
    }
}
