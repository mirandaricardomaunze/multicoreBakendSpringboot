package mz.multicore.erp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PQ-02 (docs/POSTGRES_QUERY_PARITY.md): no repository query tests a text parameter for null and then applies a
 * string function or LIKE to it. On H2 it works; on PostgreSQL the null arrives as bytea and the request fails
 * with 500. Pass '' for "no filter" and compare with {@code :param = ''}, as AuditLogRepository does.
 */
class NullableTextQueryHarnessTest {

    private static final Pattern NULL_THEN_TEXT = Pattern.compile(
            "(?i):(\\w+)\\s+IS\\s+NULL\\s+OR\\b[^:]{0,200}?(LOWER|UPPER|CONCAT|LIKE)[^:]{0,80}?:\\1\\b");

    @Test
    void pq02_noNullableTextParameterInStringFunctions() throws IOException {
        Path main = moduleRoot().resolve("src/main/java");
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(main)) {
            for (Path file : files.filter(p -> p.toString().endsWith("Repository.java")).toList()) {
                String source = Files.readString(file).replaceAll("\"\\s*\\+\\s*\"", "");
                var matcher = NULL_THEN_TEXT.matcher(source);
                while (matcher.find()) {
                    offenders.add(main.relativize(file) + " :" + matcher.group(1));
                }
            }
        }
        assertThat(offenders).as("Use '' para 'sem filtro' e compare com :param = ''").isEmpty();
    }

    private static Path moduleRoot() {
        Path cwd = Path.of("").toAbsolutePath();
        return Files.isDirectory(cwd.resolve("src/main/java")) ? cwd : cwd.resolve("backend");
    }
}
