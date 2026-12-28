package mz.multicore.erp.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Source-code comments are written in professional English (docs/CODE_COMMENT_LANGUAGE_SPEC.md).
 * User-facing Portuguese lives in string literals, which this scan skips.
 */
class CodeCommentLanguageHarnessTest {

    private static final List<Path> ROOTS = List.of(
            Path.of("../contracts/src"), Path.of("src"), Path.of("../desktop/src"));

    private static final List<Path> WEB_ROOTS = List.of(Path.of("../web/src"), Path.of("../web/scripts"));

    private static final Pattern JAVA_SOURCES = Pattern.compile("\\.java$");
    private static final Pattern WEB_SOURCES = Pattern.compile("\\.(?:tsx?|mjs|css)$");

    /** Portuguese comments the web already had when the rule reached it; the number may shrink, never grow. */
    private static final int LEGACY_WEB_COMMENTS = 348;

    /** Files whose comments quote Portuguese domain text on purpose; each entry needs a reason in the SPEC. */
    private static final Set<String> ALLOWED = Set.of();

    /** Portuguese function words and suffixes that do not occur in English prose. */
    private static final Pattern PORTUGUESE = Pattern.compile(
            "\\b(?:não|nao|é|está|são|também|já|até|então|porque|quando|através|após|sem|pelo|pela|pelos|pelas"
                    + "|uma|umas|uns|da|dos|das|na|nos|nas|ao|aos|à|às|que|para|com|ou|mas|como|cada"
                    + "|este|esta|isto|esse|essa|deve|devem|pode|podem|fica|ficam|ainda|só|quem|onde|vez|venda"
                    + "|fatura|empresa|utilizador)\\b|ção\\b|ções\\b|ões\\b|ário\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern ENGLISH = Pattern.compile(
            "\\b(?:the|and|is|are|of|to|for|with|when|must|this|that|from|by|be|not|only)\\b",
            Pattern.CASE_INSENSITIVE);

    @Test
    @DisplayName("CCL-01: nenhum comentário de código em português (Javadoc, // e /* */)")
    void commentsAreEnglish() {
        TreeMap<String, List<String>> offenders = new TreeMap<>();
        for (Path root : ROOTS) offenders.putAll(offendersIn(root, JAVA_SOURCES));
        assertThat(offenders).as("comments must be English; translate them or drop redundant ones").isEmpty();
    }

    @Test
    @DisplayName("CCL-02: a web não ganha comentários em português; os antigos só podem diminuir")
    void webCommentsDoNotGainPortuguese() {
        TreeMap<String, Integer> perFile = new TreeMap<>();
        for (Path root : WEB_ROOTS) {
            offendersIn(root, WEB_SOURCES).forEach((file, comments) -> perFile.put(file, comments.size()));
        }
        int total = perFile.values().stream().mapToInt(Integer::intValue).sum();
        assertThat(total)
                .as("new web comments must be English; lower the limit after translating old ones. Per file: %s", perFile)
                .isLessThanOrEqualTo(LEGACY_WEB_COMMENTS);
    }

    @Test
    @DisplayName("CCL-03: uma frase em português não se esconde atrás do resto do comentário em inglês")
    void portugueseLineInsideEnglishCommentIsFound() {
        String english = """
                /**
                 * One refusal ready for the audit trail.
                 *
                 * @param first       the refusal that opened the minute
                 * @param repetitions how many times it was repeated within that minute, not counting the first
                 */
                """;
        String mixed = english.replace("One refusal ready for the audit trail.", "Uma recusa que ainda não foi gravada.");

        assertThat(portugueseComments(english)).isEmpty();
        assertThat(portugueseComments(mixed)).hasSize(1);
    }

    private static TreeMap<String, List<String>> offendersIn(Path root, Pattern sources) {
        TreeMap<String, List<String>> offenders = new TreeMap<>();
        if (!Files.isDirectory(root)) return offenders;
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(p -> sources.matcher(p.toString()).find()).forEach(file -> {
                String rel = root.relativize(file).toString().replace('\\', '/');
                if (ALLOWED.contains(rel)) return;
                List<String> found = portugueseComments(read(file));
                if (!found.isEmpty()) offenders.put(root + "/" + rel, found);
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return offenders;
    }

    /** Quoted screen text and {@code} fragments are domain data, not prose (SPEC rule 3). */
    private static final Pattern QUOTED = Pattern.compile("\"[^\"\\n]*\"|\\{@code [^}]*}");

    /** Each line is also judged alone: English text around a Portuguese sentence must not outweigh it. */
    static boolean isPortuguese(String text) {
        String comment = QUOTED.matcher(text).replaceAll(" ");
        return readsAsPortuguese(comment) || comment.lines().anyMatch(CodeCommentLanguageHarnessTest::readsAsPortuguese);
    }

    private static boolean readsAsPortuguese(String prose) {
        int pt = count(PORTUGUESE, prose);
        return pt >= 2 && pt > count(ENGLISH, prose);
    }

    /** Walks the source skipping string, text-block and char literals, so only real comments are checked. */
    static List<String> portugueseComments(String src) {
        List<String> found = new ArrayList<>();
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (src.startsWith("\"\"\"", i)) {
                int end = src.indexOf("\"\"\"", i + 3);
                i = end < 0 ? n : end + 3;
            } else if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < n && src.charAt(j) != c && src.charAt(j) != '\n') j += src.charAt(j) == '\\' ? 2 : 1;
                i = j + 1;
            } else if (src.startsWith("//", i) || src.startsWith("/*", i)) {
                boolean line = src.charAt(i + 1) == '/';
                int end = line ? src.indexOf('\n', i) : src.indexOf("*/", i + 2);
                end = end < 0 ? n : (line ? end : end + 2);
                String comment = src.substring(i, end);
                if (isPortuguese(comment)) found.add(comment.length() > 90 ? comment.substring(0, 90) + "…" : comment);
                i = end;
            } else {
                i++;
            }
        }
        return found;
    }

    private static int count(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        int total = 0;
        while (m.find()) total++;
        return total;
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
