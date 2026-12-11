package mz.multicore.erp.gui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A versão mostrada ao utilizador (rodapé, barra de estado, login, "Sobre") vem sempre de
 * {@code ClientVersion.current()}, ou seja do pom. Nenhum ecrã pode ter "v1.2.3" escrito à mão,
 * senão fica para trás quando o sistema é actualizado.
 */
class VersionLabelsHarnessTest {

    private static final Pattern HARDCODED_VERSION = Pattern.compile("\"[^\"]*\\bv\\d+\\.\\d+\\.\\d+");

    @Test
    void noScreenHardcodesTheVersion() throws IOException {
        Path root = Path.of("src/main/java");
        List<String> offenders;
        try (Stream<Path> files = Files.walk(root)) {
            offenders = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            return HARDCODED_VERSION.matcher(Files.readString(p)).find();
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .map(p -> root.relativize(p).toString())
                    .toList();
        }
        assertThat(offenders).as("Ecrãs com a versão escrita à mão em vez de ClientVersion.current()").isEmpty();
    }
}
