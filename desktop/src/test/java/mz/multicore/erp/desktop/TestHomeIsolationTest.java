package mz.multicore.erp.desktop;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests never write to the real user's ~/.multicore (favourites, drafts, POS contingency). */
class TestHomeIsolationTest {

    @Test
    void pastaPessoalDosTestesFicaDentroDeTarget() {
        Path home = Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();
        assertTrue(home.endsWith(Path.of("target", "test-home")), "user.home dos testes: " + home);
    }
}
