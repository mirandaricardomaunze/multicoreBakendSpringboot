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
 * class in the authorization packages, and every service that applies the segregation rule, is checked, so a new one
 * is covered without being listed here.
 */
class PermissionEngineeringHarnessTest {

    private static final Path SOURCES =
            CrossModuleRepositoryScanner.ROOT.resolve(Path.of("backend", "src", "main", "java", "mz", "multicore", "erp"));
    private static final Path SECURITY = SOURCES.resolve(Path.of("architecture", "security"));
    /** Arrives with GOAL-024; skipped while it does not exist. */
    private static final Path AUTHORIZATION_MODULE = SOURCES.resolve(Path.of("modules", "authorization"));
    private static final Path SELF_APPROVAL_DENIED =
            SOURCES.resolve(Path.of("architecture", "exception", "SelfApprovalDeniedException.java"));

    private static final int MAX_LINES = 150;
    /** Classes older than the SPEC, frozen at their size: they may shrink, never grow. */
    private static final Map<String, Integer> LEGACY_SIZES = Map.of(
            "ApiRolePolicy.java", 263,
            "AuthSessionService.java", 162,
            "CurrentUserContext.java", 172,
            "LoginRateLimiter.java", 167,
            "SecurityInterceptor.java", 184);

    /** The segregation rule and everything it depends on, so that it runs without a container. */
    private static final List<Path> PURE_RULE = List.of(
            SECURITY.resolve("SegregationOfDuties.java"),
            SECURITY.resolve("ApprovableDocument.java"),
            SECURITY.resolve("CreatorStamp.java"),
            SECURITY.resolve("PermissionGuard.java"),
            SECURITY.resolve("CurrentUserContext.java"),
            SELF_APPROVAL_DENIED);

    private static final Pattern FRAMEWORK =
            Pattern.compile("\\b(?:org\\.springframework|org\\.hibernate|jakarta|javax|java\\.net|java\\.sql)\\.[\\w.]+");

    private static final Path AUDIT_MODULE = SOURCES.resolve(Path.of("modules", "audit"));
    /** The only audit type that approving services and authorization classes may name. */
    private static final String AUDIT_PORT = "service.AuditTrail";
    private static final Pattern AUDIT_REFERENCE = Pattern.compile("\\bmodules\\.audit\\.(\\w+\\.(?:\\w+|\\*))");
    /** An approval action code passed to a plain log call, which would leave the creator out. */
    private static final Pattern PLAIN_APPROVAL_LOG =
            Pattern.compile("\\.log(?:Current|Event)\\([^;\"]*\"\\w*_APPROVED?\"");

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
        Map<String, Set<String>> offenders = new TreeMap<>();
        for (Path file : PURE_RULE) {
            Set<String> found = frameworkReferences(read(file));
            if (!found.isEmpty()) {
                offenders.put(file.getFileName().toString(), found);
            }
        }
        assertThat(offenders).as("pure rule: move framework code to the service or controller").isEmpty();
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
        Stream.concat(deciders.stream(), authorizationClasses().stream()).forEach(file -> {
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
        return Stream.concat(
                Stream.of(SECURITY, AUTHORIZATION_MODULE).filter(Files::isDirectory)
                        .flatMap(root -> javaFiles(root).stream()),
                Stream.of(SELF_APPROVAL_DENIED)).toList();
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
