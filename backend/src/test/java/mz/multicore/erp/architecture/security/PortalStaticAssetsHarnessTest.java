package mz.multicore.erp.architecture.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * PG-11 — the manager web portal page (PORTAL_GESTOR_SPEC §3.5): own files in
 * {@code static/portal/}, no CDN and no inline script/style (the CSP only allows {@code 'self'}), token in
 * {@code sessionStorage} (never {@code localStorage} or a cookie), API text only via {@code textContent},
 * and {@code manifest.webmanifest} with an icon for installing on the home screen.
 *
 * <p>PG-12 — mobile layout from 360 px with no horizontal scroll, automatic refresh every 5 minutes
 * with an "Actualizar" button, and values/dates in the system format ({@code 1.460,00 MT}, {@code dd/mm/aaaa})
 * (SPEC §3.3, §3.5). With no JS engine in the JDK, the guarantee is static: the dedicated formatters exist with the
 * separators of {@code DisplayNumbers} and every value/date shown goes through them.</p>
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:portal-static;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PortalStaticAssetsHarnessTest {

    private static final Path PORTAL = Path.of("src/main/resources/static/portal");
    private static final String[] TEXT_FILES = {"index.html", "portal.css", "portal.js", "manifest.webmanifest", "icon.svg"};

    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("PG-11: index.html, CSS, JS, manifest e ícone próprios existem")
    void pg11OwnFilesExist() {
        for (String file : TEXT_FILES) {
            assertThat(PORTAL.resolve(file)).as(file).isRegularFile();
        }
    }

    @Test
    @DisplayName("PG-11: nenhum ficheiro do portal aponta para CDN ou origem externa")
    void pg11NoExternalOrigins() throws IOException {
        Pattern external = Pattern.compile("(?i)(https?:)?//[a-z0-9.-]+\\.[a-z]{2,}");
        for (String file : TEXT_FILES) {
            String content = read(file);
            Matcher matcher = external.matcher(content);
            while (matcher.find()) {
                // The SVG namespace is an XML identifier, not a network request.
                assertThat(matcher.group()).as(file).isEqualTo("http://www.w3.org");
            }
            assertThat(content).as(file).doesNotContainPattern("(?i)@import");
        }
    }

    @Test
    @DisplayName("PG-11: index.html sem script, estilo nem handlers inline")
    void pg11NoInlineScriptOrStyle() throws IOException {
        String html = read("index.html");

        Matcher scripts = Pattern.compile("(?is)<script\\b([^>]*)>(.*?)</script>").matcher(html);
        int count = 0;
        while (scripts.find()) {
            count++;
            assertThat(scripts.group(1)).as("script com src próprio").contains("src=\"/portal/portal.js\"");
            assertThat(scripts.group(2)).as("script sem corpo").isBlank();
        }
        assertThat(count).as("um só script, o portal.js").isEqualTo(1);
        assertThat(html).doesNotContainPattern("(?i)<style\\b");
        assertThat(html).doesNotContainPattern("(?i)\\sstyle\\s*=");
        assertThat(html).doesNotContainPattern("(?i)\\son[a-z]+\\s*=");
        assertThat(html).doesNotContainPattern("(?i)javascript:");
        assertThat(html).contains("href=\"/portal/portal.css\"");
    }

    @Test
    @DisplayName("PG-11: token só em sessionStorage, nunca localStorage nem cookie")
    void pg11TokenOnlyInSessionStorage() throws IOException {
        String js = read("portal.js");

        assertThat(js).contains("sessionStorage");
        assertThat(js).doesNotContain("localStorage", "document.cookie", "indexedDB");
    }

    @Test
    @DisplayName("PG-11: texto da API só por textContent, nunca como HTML")
    void pg11OnlyTextContent() throws IOException {
        String js = read("portal.js");

        assertThat(js).contains("textContent");
        assertThat(js).doesNotContain("innerHTML", "outerHTML", "insertAdjacentHTML", "document.write",
                "eval(", "new Function", "setTimeout(\"", "setInterval(\"", "DOMParser", "createContextualFragment");
    }

    @Test
    @DisplayName("PG-11: manifest instalável com ícone existente, ligado no index.html")
    void pg11ManifestAndIcon() throws IOException {
        JsonNode manifest = new ObjectMapper().readTree(read("manifest.webmanifest"));

        assertThat(manifest.path("name").asText()).isNotBlank();
        assertThat(manifest.path("short_name").asText()).isNotBlank();
        assertThat(manifest.path("start_url").asText()).isEqualTo("/portal/");
        assertThat(manifest.path("scope").asText()).isEqualTo("/portal/");
        assertThat(manifest.path("display").asText()).isEqualTo("standalone");
        assertThat(manifest.path("lang").asText()).isEqualTo("pt-MZ");
        assertThat(manifest.path("icons").isArray() && manifest.path("icons").size() > 0).isTrue();
        for (JsonNode icon : manifest.path("icons")) {
            String src = icon.path("src").asText();
            assertThat(src).startsWith("/portal/");
            assertThat(PORTAL.resolve(src.substring("/portal/".length()))).as(src).isRegularFile();
        }

        String html = read("index.html");
        assertThat(html).contains("rel=\"manifest\" href=\"/portal/manifest.webmanifest\"");
        assertThat(html).contains("rel=\"icon\"");
        assertThat(html).contains("lang=\"pt-MZ\"");
    }

    @Test
    @DisplayName("PG-11: /portal e /portal/ abrem a página; ficheiros servidos pelo backend")
    void pg11PageIsServed() throws Exception {
        for (String path : new String[]{"/portal", "/portal/", "/portal/index.html"}) {
            MockHttpServletResponse response = mockMvc.perform(get(path)).andReturn().getResponse();
            String body = response.getForwardedUrl() != null
                    ? mockMvc.perform(get(response.getForwardedUrl())).andReturn().getResponse()
                            .getContentAsString(StandardCharsets.UTF_8)
                    : response.getContentAsString(StandardCharsets.UTF_8);

            assertThat(response.getStatus()).as(path).isEqualTo(200);
            assertThat(body).as(path).contains("/portal/portal.js");
        }
        for (String asset : new String[]{"/portal/portal.js", "/portal/portal.css", "/portal/manifest.webmanifest",
                "/portal/icon.svg"}) {
            assertThat(mockMvc.perform(get(asset)).andReturn().getResponse().getStatus()).as(asset).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("PG-12: viewport móvel sem bloquear o zoom")
    void pg12MobileViewport() throws IOException {
        String html = read("index.html");

        assertThat(html).contains("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">");
        assertThat(html).doesNotContainPattern("(?i)user-scalable\\s*=\\s*no|maximum-scale");
    }

    @Test
    @DisplayName("PG-12: layout cabe em 360 px — nenhuma largura fixa acima disso, linhas quebram em vez de transbordar")
    void pg12LayoutFitsFrom360px() throws IOException {
        String css = read("portal.css");
        // Widths in the rules (not in the @media conditions): none requires more than 360 px.
        // The max-width of <main> only centres on a wide screen, it does not force a width.
        String rules = css.replaceAll("@media[^{]*\\{", "{");
        Matcher widths = Pattern.compile("(?i)(?<![a-z-])(min-width|width|flex-basis)\\s*:\\s*(\\d+)px").matcher(rules);
        while (widths.find()) {
            assertThat(Integer.parseInt(widths.group(2))).as(widths.group()).isLessThanOrEqualTo(360);
        }
        Matcher flexBasis = Pattern.compile("flex\\s*:\\s*\\d+\\s+\\d+\\s+(\\d+)px").matcher(css);
        while (flexBasis.find()) {
            assertThat(Integer.parseInt(flexBasis.group(1))).as(flexBasis.group()).isLessThanOrEqualTo(360);
        }
        assertThat(css).doesNotContainPattern("(?i)grid-template-columns\\s*:[^;]*\\d+px");
        assertThat(css).containsPattern("body\\s*\\{[^}]*overflow-x\\s*:\\s*hidden");
        assertThat(css).containsPattern("\\.list \\.row\\s*\\{[^}]*flex-wrap\\s*:\\s*wrap");
        assertThat(css).containsPattern("\\.kpis\\s*\\{[^}]*repeat\\(2, minmax\\(0, 1fr\\)\\)");
        assertThat(css).containsPattern("overflow-wrap\\s*:\\s*anywhere");
    }

    @Test
    @DisplayName("PG-12: botão Actualizar e actualização sozinha a cada 5 minutos com o ecrã aberto")
    void pg12RefreshEveryFiveMinutes() throws IOException {
        String js = read("portal.js");
        String html = read("index.html");

        assertThat(html).containsPattern("<button[^>]*id=\"refresh\"[^>]*>Actualizar</button>");
        assertThat(js).contains("REFRESH_MS = 5 * 60 * 1000");
        assertThat(js).containsPattern("setInterval\\(function \\(\\) \\{[^}]*refresh\\(\\)[^}]*\\}, REFRESH_MS\\)");
        assertThat(js).contains("document.visibilityState === \"visible\"");
        assertThat(js).contains("el(\"refresh\").addEventListener(\"click\", refresh)");
        // When returning to the screen after more than 5 minutes, refreshes immediately instead of waiting for the next cycle.
        assertThat(js).contains("addEventListener(\"visibilitychange\"");
        // Ao sair, o ciclo pára.
        assertThat(js).containsPattern("function showLogin\\(\\) \\{\\s*stopRefresh\\(\\);");
    }

    @Test
    @DisplayName("PG-12: valores em 1.460,00 MT e datas dd/mm/aaaa, como o DisplayNumbers")
    void pg12SystemFormats() throws IOException {
        String js = read("portal.js");

        // DisplayNumbers separators: thousands '.', decimals ','; 2 decimal places for money, up to 3 places without
        // useless zeros for quantity; date dd/mm/aaaa from the API's ISO format.
        assertThat(js).contains("digits.replace(/\\B(?=(\\d{3})+(?!\\d))/g, \".\")");
        assertThat(js).contains("\",\" + parts[1] + \" MT\"");
        assertThat(js).contains("toFixed(3).replace(/0+$/, \"\")");
        assertThat(js).contains("match[3] + \"/\" + match[2] + \"/\" + match[1]");
        // No browser formats (they depend on the phone's language).
        assertThat(js).doesNotContain("toLocaleString", "toLocaleDateString", "toLocaleTimeString", "Intl.");
        // toFixed only inside the formatters.
        assertThat(count(js, "toFixed(")).isEqualTo(2);

        // Todo o valor, quantidade e data mostrados passam pelos formatadores.
        for (String money : new String[]{"summary.salesToday", "summary.salesMonth", "summary.overdueTotal",
                "store.month", "store.today", "client.amount", "approval.amount"}) {
            assertThat(js).as(money).contains("formatMoney(" + money + ")");
        }
        for (String qty : new String[]{"stock.quantity", "stock.minStock"}) {
            assertThat(js).as(qty).contains("formatQty(" + qty + ")");
        }
        for (String date : new String[]{"till.openedAt", "approval.createdAt"}) {
            assertThat(js).as(date).contains("formatDate(" + date + ")");
        }
    }

    private static int count(String text, String needle) {
        int count = 0;
        for (int i = text.indexOf(needle); i >= 0; i = text.indexOf(needle, i + 1)) {
            count++;
        }
        return count;
    }

    private static String read(String file) throws IOException {
        return Files.readString(PORTAL.resolve(file), StandardCharsets.UTF_8);
    }
}
