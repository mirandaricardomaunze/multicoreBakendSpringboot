package mz.multicore.erp.gui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Desktop tests share one JVM (surefire {@code reuseForks}). AWT fixes headless mode the first time it is asked,
 * so a test that sets {@code java.awt.headless=true} turned every later Swing test into a
 * {@code HeadlessException}, depending only on the order the tests ran (main build of 2026-12-17). Tests that
 * need to skip modals or sound use {@code multicore.test.headless} instead, which the app code also checks.
 */
@DisplayName("Desktop tests do not change the JVM's headless mode")
class TestJvmIsolationHarnessTest {

    private static final String FORBIDDEN = "System.setProperty(\"java.awt.headless\"";

    @Test
    @DisplayName("No desktop test sets java.awt.headless")
    void noTestSetsAwtHeadless() throws IOException {
        Path root = testSources();
        List<String> offenders;
        try (Stream<Path> files = Files.walk(root)) {
            offenders = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.getFileName().toString().equals("TestJvmIsolationHarnessTest.java"))
                    .filter(p -> read(p).contains(FORBIDDEN))
                    .map(p -> root.relativize(p).toString())
                    .toList();
        }
        assertThat(offenders).as("use multicore.test.headless instead of java.awt.headless").isEmpty();
    }

    private static Path testSources() {
        for (Path candidate : List.of(Path.of("src/test/java"), Path.of("desktop/src/test/java"))) {
            if (Files.isDirectory(candidate)) return candidate;
        }
        throw new IllegalStateException("desktop test sources not found from " + Path.of("").toAbsolutePath());
    }

    private static String read(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
