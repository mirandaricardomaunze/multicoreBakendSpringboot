package mz.multicore.erp.architecture;

import org.junit.jupiter.api.Test;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Harness permanente do SPEC docs/MULTI_MODULE_ARCHITECTURE_SPEC.md. */
class MultiModuleArchitectureHarnessTest {
    private static final List<String> MODULES = List.of("contracts", "backend", "desktop");
    private static final Path ROOT = Files.isDirectory(Path.of("contracts"))
            ? Path.of("").toAbsolutePath().normalize()
            : Path.of("..").toAbsolutePath().normalize();

    @Test
    void reactorHasTheThreePhysicalModules() throws Exception {
        var document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ROOT.resolve("pom.xml").toFile());
        var nodes = document.getElementsByTagName("module");
        Set<String> modules = java.util.stream.IntStream.range(0, nodes.getLength())
                .mapToObj(index -> nodes.item(index).getTextContent().trim()).collect(Collectors.toSet());
        assertThat(modules).containsExactlyInAnyOrderElementsOf(MODULES);
        assertThat(document.getElementsByTagName("packaging").item(0).getTextContent()).isEqualTo("pom");
        for (String module : MODULES) {
            assertThat(ROOT.resolve(Path.of(module, "pom.xml"))).exists();
            assertThat(ROOT.resolve(Path.of(module, "src", "main", "java"))).isDirectory();
        }
    }

    @Test
    void desktopHasNoBackendOrDatabaseImports() throws Exception {
        assertSourcesDoNotContain(ROOT.resolve(Path.of("desktop", "src", "main", "java")), List.of(
                "jakarta.persistence", "javax.sql.DataSource", "org.springframework.data",
                "org.flywaydb", ".repository.", ".service."));
        String pom = Files.readString(ROOT.resolve(Path.of("desktop", "pom.xml")));
        assertThat(pom).doesNotContain("spring-boot-starter-data-jpa", "postgresql", "flyway-core", "h2");
        assertThat(pom).doesNotContain("<artifactId>multicore-backend</artifactId>");
    }

    @Test
    void backendIsHeadlessAndDoesNotDependOnDesktop() throws Exception {
        assertSourcesDoNotContain(ROOT.resolve(Path.of("backend", "src", "main", "java")), List.of(
                "javax.swing", "mz.multicore.erp.gui", "mz.multicore.erp.desktop"));
        String pom = Files.readString(ROOT.resolve(Path.of("backend", "pom.xml")));
        assertThat(pom).doesNotContain("ikonli-swing", "<artifactId>multicore-desktop</artifactId>");
    }

    /**
     * <b>Authorisation does not travel in the artefact installed on customers' machines.</b>
     *
     * <p>{@code PermissionGuard} once lived in {@code contracts}, and it compiled: 30 backend files
     * used it to <i>enforce</i> and 3 desktop files to decide whether to draw a button. The
     * same class with two levels of trust invites an error you cannot see: "checking the
     * permission" on the client and believing something was done. The client decides what it draws
     * ({@code SignedInUser}); the server decides what is allowed.
     */
    @Test
    void authorisationGuardLivesOnlyInTheBackend() throws Exception {
        assertThat(ROOT.resolve(Path.of("backend", "src", "main", "java", "mz", "multicore", "erp",
                "architecture", "security", "PermissionGuard.java")))
                .as("o PermissionGuard pertence ao backend")
                .exists();
        assertThat(ROOT.resolve(Path.of("contracts", "src", "main", "java", "mz", "multicore", "erp",
                "architecture", "security", "PermissionGuard.java")))
                .as("o PermissionGuard não pode voltar a contracts — vai no jar de cada cliente")
                .doesNotExist();
        assertSourcesDoNotContain(ROOT.resolve(Path.of("desktop", "src", "main", "java")),
                List.of("PermissionGuard.requireManagerOrAdmin", "PermissionGuard.isManagerOrAdmin"));
    }

    @Test
    void mutableUserContextStaysInEachProcess() throws Exception {
        Path contextPath = Path.of("mz", "multicore", "erp", "architecture", "security",
                "CurrentUserContext.java");
        assertThat(ROOT.resolve(Path.of("contracts", "src", "main", "java")).resolve(contextPath))
                .doesNotExist();
        assertThat(ROOT.resolve(Path.of("backend", "src", "main", "java")).resolve(contextPath))
                .exists();
        Path desktopContext = ROOT.resolve(Path.of("desktop", "src", "main", "java"))
                .resolve(contextPath);
        assertThat(desktopContext).exists();
        assertThat(Files.readString(desktopContext)).doesNotContain("runAsSystem");
    }

    /**
     * <b>The server is the one that draws a document.</b>
     *
     * <p>The desktop once had its own copy of {@code TablePdfExporter} and exported
     * listings on its own. The sheets came out <b>without company name, NUIT or address</b>, because the
     * company lives in the database and the thin client does not know it. Two copies of the same
     * design also diverge: fixing the header in one place left the other unfixed.</p>
     *
     * <p>The desktop <i>reads</i> and <i>prints</i> PDF (PDFBox); it does not compose it. If OpenPDF returns to the
     * client's production code, this breaks.</p>
     */
    @Test
    void desktopDoesNotDrawPdfDocuments() throws Exception {
        assertSourcesDoNotContain(ROOT.resolve(Path.of("desktop", "src", "main", "java")),
                List.of("com.lowagie", "TablePdfExporter"));
        String pom = Files.readString(ROOT.resolve(Path.of("desktop", "pom.xml")));
        assertThat(pom)
                .as("o OpenPDF só serve os testes do desktop — o documento nasce no servidor")
                .contains("<artifactId>openpdf</artifactId><version>${openpdf.version}</version>"
                        + "<scope>test</scope>");
    }

    @Test
    void contractsRemainFrameworkFree() throws Exception {
        assertSourcesDoNotContain(ROOT.resolve(Path.of("contracts", "src", "main", "java")), List.of(
                "org.springframework", "jakarta.persistence", "javax.swing", "java.awt",
                ".repository.", ".service.", "@Entity"));
    }

    private void assertSourcesDoNotContain(Path root, List<String> forbidden) throws Exception {
        assertThat(root).isDirectory();
        try (var paths = Files.walk(root)) {
            List<Path> sources = paths.filter(path -> path.toString().endsWith(".java")).toList();
            assertThat(sources).isNotEmpty();
            for (Path source : sources) {
                String text = Files.readString(source);
                for (String token : forbidden) {
                    assertThat(text).as("%s não pode conter %s", source, token).doesNotContain(token);
                }
            }
        }
    }
}
