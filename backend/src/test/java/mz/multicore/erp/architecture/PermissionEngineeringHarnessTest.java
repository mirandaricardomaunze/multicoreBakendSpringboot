package mz.multicore.erp.architecture;

import mz.multicore.erp.modules.audit.service.AuditTrail;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Engineering rules for authorization code (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §1, PP-ENG-02 and PP-ENG-03). Every
 * class in the authorization packages, every class that handles refusals, wherever it lives, and every service that
 * applies the segregation rule is checked, so a new one is covered without being listed here.
 */
class PermissionEngineeringHarnessTest {

    private static final Path SOURCES =
            CrossModuleRepositoryScanner.ROOT.resolve(Path.of("backend", "src", "main", "java", "mz", "multicore", "erp"));
    private static final Path SECURITY = SOURCES.resolve(Path.of("architecture", "security"));
    /** Arrives with GOAL-024; matches nothing until then. */
    private static final Path AUTHORIZATION_MODULE = SOURCES.resolve(Path.of("modules", "authorization"));
    private static final Path EXCEPTIONS = SOURCES.resolve(Path.of("architecture", "exception"));
    private static final Path AUDIT_MODULE = SOURCES.resolve(Path.of("modules", "audit"));

    private static final int MAX_LINES = 150;
    /** Classes older than the SPEC, frozen at their size: they may shrink, never grow. */
    private static final Map<String, Integer> LEGACY_SIZES = Map.of(
            "ApiRolePolicy.java", 263,
            "AuthSessionService.java", 162,
            "CurrentUserContext.java", 172,
            "LoginRateLimiter.java", 167,
            "SecurityInterceptor.java", 181);

    /** The segregation rule and everything it depends on, so that it runs without a container. */
    private static final List<Path> SEGREGATION_RULE = List.of(
            SECURITY.resolve("SegregationOfDuties.java"),
            SECURITY.resolve("ApprovableDocument.java"),
            SECURITY.resolve("CreatorStamp.java"),
            SECURITY.resolve("PermissionGuard.java"),
            SECURITY.resolve("CurrentUserContext.java"),
            EXCEPTIONS.resolve("SelfApprovalDeniedException.java"));

    /** What a refusal is and how repeated ones are counted; publishing and storing them is framework code. */
    private static final List<Path> DENIAL_RULE = List.of(
            SOURCES.resolve(Path.of("architecture", "events", "PermissionDeniedEvent.java")),
            EXCEPTIONS.resolve("PermissionDeniedException.java"),
            EXCEPTIONS.resolve("CompanyAccessDeniedException.java"),
            AUDIT_MODULE.resolve(Path.of("service", "PermissionDenialDeduplicator.java")),
            AUDIT_MODULE.resolve(Path.of("service", "RepeatedDenial.java")));

    private static final Pattern DENIAL_CLASS_NAME = Pattern.compile("Denial|Denied");
    private static final Pattern DENIAL_EVENT_REFERENCE = Pattern.compile("\\bPermissionDeniedEvent\\b");

    private static final Pattern FRAMEWORK =
            Pattern.compile("\\b(?:org\\.springframework|org\\.hibernate|jakarta|javax|java\\.net|java\\.sql)\\.[\\w.]+");

    /** The only audit type that approving services and authorization classes may name. */
    private static final String AUDIT_PORT = "service.AuditTrail";
    private static final Pattern AUDIT_REFERENCE = Pattern.compile("\\bmodules\\.audit\\.(\\w+\\.(?:\\w+|\\*))");
    /** An approval action code passed to a plain log call, which would leave the creator out. */
    private static final Pattern PLAIN_APPROVAL_LOG =
            Pattern.compile("\\.log(?:Current|Event)\\([^;\"]*\"\\w*_APPROVED?\"");

    private static final Pattern DENIAL_PUBLICATION = Pattern.compile("\\bnew\\s+PermissionDeniedEvent\\s*\\(");
    private static final Pattern DENIAL_LISTENER =
            Pattern.compile("@EventListener\\s[^;{]*\\(\\s*(?:final\\s+)?PermissionDeniedEvent\\b");
    private static final Pattern PACKAGE = Pattern.compile("\\bpackage\\s+[\\w.]+");
    /** The security package and each module: the areas that may only meet through the event. */
    private static final Pattern AREA =
            Pattern.compile("\\bmz\\.multicore\\.erp\\.(architecture\\.security|modules\\.\\w+)");

    /** Text blocks, strings, chars and comments; literals come first so that "//" inside a string is not a comment. */
    private static final Pattern LITERAL_OR_COMMENT = Pattern.compile(
            "\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'|//[^\\n]*|/\\*[\\s\\S]*?\\*/");
    private static final Pattern IDENTIFIER = Pattern.compile("[\\p{L}_$][\\p{L}\\p{N}_$]*");
    private static final Pattern WORD_BOUNDARY =
            Pattern.compile("_|(?<=[\\p{Ll}\\p{N}])(?=\\p{Lu})|(?<=\\p{Lu})(?=\\p{Lu}\\p{Ll})");
    /** Portuguese domain words that a permission class could borrow by mistake; none is an English word. */
    private static final Set<String> PORTUGUESE_WORDS = Set.of(
            "aprovar", "aprovador", "aprovacao", "aprovado", "recusar", "recusa", "recusado", "criar", "criador",
            "criado", "utilizador", "usuario", "empresa", "perfil", "perfis", "permissao", "permissoes", "gestor",
            "administrador", "vendedor", "funcionario", "documento", "encomenda", "nota", "guia", "transferencia",
            "quebra", "compra", "salario", "premio", "regra", "separacao", "funcoes", "auditoria", "registo", "senha",
            "pedido", "rota", "motivo", "pode", "deve", "eh", "nao", "sem", "para", "ver", "alterar", "apagar");

    @Test
    @DisplayName("PP-ENG-02: classes de autorização com no máximo 150 linhas")
    void authorizationClassesStaySmall() {
        Map<String, Integer> oversized = new TreeMap<>();
        for (Path file : authorizationClasses()) {
            String name = file.getFileName().toString();
            int lines = (int) read(file).lines().count();
            if (lines > LEGACY_SIZES.getOrDefault(name, MAX_LINES)) {
                oversized.put(name, lines);
            }
        }
        assertThat(oversized).as("authorization class too large: extract a collaborator (SRP)").isEmpty();
    }

    @Test
    @DisplayName("PP-ENG-02: identificadores das classes de autorização em inglês")
    void authorizationIdentifiersAreEnglish() {
        Map<String, Set<String>> offenders = new TreeMap<>();
        for (Path file : authorizationClasses()) {
            Set<String> found = nonEnglishIdentifiers(read(file));
            if (!found.isEmpty()) {
                offenders.put(file.getFileName().toString(), found);
            }
        }
        assertThat(offenders).as("identifiers must be English; only text shown to the user is Portuguese").isEmpty();
    }

    @Test
    @DisplayName("PP-ENG-02: a regra de separação de funções não depende de Spring, HTTP nem JPA")
    void segregationRuleIsPure() {
        assertPure(SEGREGATION_RULE);
    }

    @Test
    @DisplayName("PP-ENG-02: a regra das recusas e das repetições não depende de Spring, HTTP nem JPA")
    void denialRuleIsPure() {
        assertPure(DENIAL_RULE);
    }

    @Test
    @DisplayName("PP-ENG-02: as classes de recusa são verificadas em qualquer pacote")
    void denialClassesAreCoveredWhereverTheyLive() {
        assertThat(authorizationClasses()).containsAll(DENIAL_RULE);
        assertThat(handlesDenials("AuditWriter.java", "void on(PermissionDeniedEvent denial) {}")).isTrue();
        assertThat(handlesDenials("RepeatedDenial.java", "")).isTrue();
        assertThat(handlesDenials("AuditWriter.java", "// PermissionDeniedEvent")).isFalse();
    }

    @Test
    @DisplayName("PP-ENG-02: o próprio harness detecta nomes em português e dependências de framework")
    void scannersDetectViolations() {
        assertThat(nonEnglishIdentifiers("boolean podeAprovar(String CRIADOR_REAL, int acção) {}"))
                .containsExactlyInAnyOrder("podeAprovar", "CRIADOR_REAL", "acção");
        assertThat(nonEnglishIdentifiers("/* criador */ String creator = \"o criador // não\"; // aprovar")).isEmpty();
        assertThat(frameworkReferences("import org.springframework.http.HttpStatus;\n@jakarta.persistence.Entity class A {}"))
                .containsExactlyInAnyOrder("org.springframework.http.HttpStatus", "jakarta.persistence.Entity");
        assertThat(frameworkReferences("/** See org.springframework.http.HttpStatus. */ import java.util.Set;")).isEmpty();
    }

    @Test
    @DisplayName("PP-ENG-03: quem decide aprovações só conhece a porta AuditTrail do módulo de auditoria")
    void approvalSideEffectsGoThroughThePort() {
        List<Path> deciders = approvalDeciders();
        assertThat(deciders).as("scanner must find the services that apply the segregation rule").isNotEmpty();

        Map<String, Set<String>> offenders = new TreeMap<>();
        Stream<Path> outsideAudit = authorizationClasses().stream().filter(file -> !file.startsWith(AUDIT_MODULE));
        Stream.concat(deciders.stream(), outsideAudit).forEach(file -> {
            Set<String> found = auditInternals(read(file));
            if (!found.isEmpty()) {
                offenders.put(file.getFileName().toString(), found);
            }
        });
        assertThat(offenders).as("publish a domain event or depend on the AuditTrail port").isEmpty();
    }

    @Test
    @DisplayName("PP-ENG-03: cada aprovação é registada pela porta, com criador e aprovador")
    void everyApprovalIsRecordedThroughThePort() {
        List<String> unrecorded = approvalDeciders().stream()
                .filter(file -> !codeOnly(read(file)).contains(".recordApproval("))
                .map(file -> file.getFileName().toString()).toList();
        assertThat(unrecorded).as("applies the segregation rule without recording the approval").isEmpty();

        List<String> bypassing = javaFiles(SOURCES).stream()
                .filter(file -> logsApprovalAsPlainEvent(read(file)))
                .map(file -> file.getFileName().toString()).toList();
        assertThat(bypassing).as("approval logged without its creator: use AuditTrail.recordApproval").isEmpty();
    }

    @Test
    @DisplayName("PP-ENG-03: a porta de auditoria é uma interface sem framework nem tipos internos")
    void auditPortIsAnAbstraction() {
        assertThat(AuditTrail.class).isInterface();
        String port = read(AUDIT_MODULE.resolve(Path.of("service", "AuditTrail.java")));
        assertThat(frameworkReferences(port)).isEmpty();
        assertThat(auditInternals(port)).isEmpty();
    }

    @Test
    @DisplayName("PP-ENG-03: o próprio harness detecta o acoplamento ao módulo de auditoria")
    void scannersDetectAuditCoupling() {
        assertThat(auditInternals("import mz.multicore.erp.modules.audit.service.AuditLogService;\n"
                + "import mz.multicore.erp.modules.audit.repository.AuditLogRepository;\n"
                + "import mz.multicore.erp.modules.audit.service.*;"))
                .containsExactlyInAnyOrder("service.AuditLogService", "repository.AuditLogRepository", "service.*");
        assertThat(auditInternals("import mz.multicore.erp.modules.audit.service.AuditTrail; // AuditLogService")).isEmpty();
        assertThat(logsApprovalAsPlainEvent("auditTrail.logCurrent(\n    \"ORDER_APPROVE\", details);")).isTrue();
        assertThat(logsApprovalAsPlainEvent("audit.logEvent(user, company.getId(), \"BONUS_APPROVED\", details);")).isTrue();
        assertThat(logsApprovalAsPlainEvent("audit.logCurrent(\"A\", b); audit.recordApproval(\"ORDER_APPROVE\", b, c);"))
                .isFalse();
    }

    @Test
    @DisplayName("PP-ENG-03: só a segurança anuncia recusas e o módulo de auditoria ouve-as")
    void denialsAreAnnouncedBySecurityAndHeardByAudit() {
        assertThat(filesMatching(DENIAL_PUBLICATION)).as("only the security package announces refusals")
                .isNotEmpty().allMatch(file -> file.startsWith(SECURITY));
        assertThat(filesMatching(DENIAL_LISTENER)).as("the audit module must listen to refusals")
                .anyMatch(file -> file.startsWith(AUDIT_MODULE));
    }

    @Test
    @DisplayName("PP-ENG-03: as classes de recusa da segurança e da auditoria só partilham o evento")
    void denialClassesOnlyShareTheEvent() {
        Map<String, Set<String>> offenders = new TreeMap<>();
        for (Path file : javaFiles(SOURCES)) {
            String source = read(file);
            if (handlesDenials(file.getFileName().toString(), source)) {
                Set<String> found = foreignAreas(source);
                if (!found.isEmpty()) {
                    offenders.put(file.getFileName().toString(), found);
                }
            }
        }
        assertThat(offenders).as("share only PermissionDeniedEvent between security and modules").isEmpty();
    }

    @Test
    @DisplayName("PP-ENG-03: o próprio harness detecta publicação, escuta e acoplamento das recusas")
    void scannersDetectDenialCoupling() {
        assertThat("events.publishEvent(new PermissionDeniedEvent(user));").containsPattern(DENIAL_PUBLICATION);
        assertThat("@EventListener\n    void on(PermissionDeniedEvent denial) {").containsPattern(DENIAL_LISTENER);
        assertThat("@EventListener\n    void on(OtherEvent e) {} void a(PermissionDeniedEvent d) {")
                .doesNotContainPattern(DENIAL_LISTENER);
        assertThat(foreignAreas("package mz.multicore.erp.architecture.security;\n"
                + "import mz.multicore.erp.modules.audit.service.AuditTrail;")).containsExactly("modules.audit");
        assertThat(foreignAreas("package mz.multicore.erp.modules.audit.service;\n"
                + "import mz.multicore.erp.architecture.security.CurrentUserContext;\n"
                + "import mz.multicore.erp.architecture.events.PermissionDeniedEvent;\n"
                + "import mz.multicore.erp.modules.audit.model.AuditLog;")).containsExactly("architecture.security");
    }

    private static List<Path> filesMatching(Pattern pattern) {
        return javaFiles(SOURCES).stream().filter(file -> pattern.matcher(codeOnly(read(file))).find()).toList();
    }

    /** Areas named by the source, other than the one it belongs to. */
    private static Set<String> foreignAreas(String source) {
        String code = codeOnly(source);
        Set<String> found = areas(code);
        Matcher declaration = PACKAGE.matcher(code);
        if (declaration.find()) {
            found.removeAll(areas(declaration.group()));
        }
        return found;
    }

    private static Set<String> areas(String code) {
        Set<String> found = new TreeSet<>();
        Matcher references = AREA.matcher(code);
        while (references.find()) {
            found.add(references.group(1));
        }
        return found;
    }

    private static void assertPure(List<Path> rule) {
        Map<String, Set<String>> offenders = new TreeMap<>();
        for (Path file : rule) {
            Set<String> found = frameworkReferences(read(file));
            if (!found.isEmpty()) {
                offenders.put(file.getFileName().toString(), found);
            }
        }
        assertThat(offenders).as("pure rule: move framework code to the service or controller").isEmpty();
    }

    /** Services outside the audit module that apply the segregation rule to a document. */
    private static List<Path> approvalDeciders() {
        return javaFiles(SOURCES.resolve("modules")).stream()
                .filter(file -> !file.startsWith(AUDIT_MODULE))
                .filter(file -> codeOnly(read(file)).contains("SegregationOfDuties.requireMayApprove("))
                .toList();
    }

    private static Set<String> auditInternals(String source) {
        Set<String> found = new TreeSet<>();
        Matcher references = AUDIT_REFERENCE.matcher(codeOnly(source));
        while (references.find()) {
            if (!AUDIT_PORT.equals(references.group(1))) {
                found.add(references.group(1));
            }
        }
        return found;
    }

    private static boolean logsApprovalAsPlainEvent(String source) {
        return PLAIN_APPROVAL_LOG.matcher(source).find();
    }

    private static Set<String> nonEnglishIdentifiers(String source) {
        Set<String> found = new TreeSet<>();
        Matcher identifiers = IDENTIFIER.matcher(codeOnly(source));
        while (identifiers.find()) {
            String identifier = identifiers.group();
            boolean ascii = identifier.chars().allMatch(c -> c < 128);
            if (!ascii || WORD_BOUNDARY.splitAsStream(identifier)
                    .anyMatch(word -> PORTUGUESE_WORDS.contains(word.toLowerCase(Locale.ROOT)))) {
                found.add(identifier);
            }
        }
        return found;
    }

    private static Set<String> frameworkReferences(String source) {
        Set<String> found = new TreeSet<>();
        Matcher references = FRAMEWORK.matcher(codeOnly(source));
        while (references.find()) {
            found.add(references.group());
        }
        return found;
    }

    private static String codeOnly(String source) {
        return LITERAL_OR_COMMENT.matcher(source).replaceAll(" ");
    }

    private static List<Path> authorizationClasses() {
        return javaFiles(SOURCES).stream()
                .filter(file -> file.startsWith(SECURITY) || file.startsWith(AUTHORIZATION_MODULE)
                        || handlesDenials(file.getFileName().toString(), read(file)))
                .toList();
    }

    private static boolean handlesDenials(String fileName, String source) {
        return DENIAL_CLASS_NAME.matcher(fileName).find()
                || DENIAL_EVENT_REFERENCE.matcher(codeOnly(source)).find();
    }

    private static List<Path> javaFiles(Path root) {
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
