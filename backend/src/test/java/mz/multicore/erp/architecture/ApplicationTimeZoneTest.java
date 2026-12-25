package mz.multicore.erp.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** TZ-01..03 (docs/DEPLOY_VPS_SPEC.md, "Fuso horário"). */
class ApplicationTimeZoneTest {

    @Test
    @DisplayName("TZ-01: Sem configuração, o servidor usa a hora de Maputo")
    void tz01_defaultIsMaputo() {
        assertThat(ApplicationTimeZone.resolve(null)).isEqualTo(ZoneId.of("Africa/Maputo"));
        assertThat(ApplicationTimeZone.resolve("  ")).isEqualTo(ZoneId.of("Africa/Maputo"));
        assertThat(ApplicationTimeZone.resolve("Europe/Lisbon")).isEqualTo(ZoneId.of("Europe/Lisbon"));
    }

    @Test
    @DisplayName("TZ-02: Um fuso inválido impede o arranque")
    void tz02_invalidZoneStopsTheStart() {
        assertThatThrownBy(() -> ApplicationTimeZone.resolve("Maputo"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("APP_TIME_ZONE");
    }

    @Test
    @DisplayName("TZ-03: O fuso é aplicado antes de o Spring arrancar")
    void tz03_appliedBeforeSpring() throws Exception {
        Path cwd = Path.of("").toAbsolutePath();
        Path root = Files.isDirectory(cwd.resolve("src/main/java")) ? cwd : cwd.resolve("backend");
        String main = Files.readString(root.resolve("src/main/java/mz/multicore/erp/MulticoreApplication.java"));
        assertThat(main.indexOf("ApplicationTimeZone.apply()"))
                .isPositive().isLessThan(main.indexOf("SpringApplication.run"));
    }
}
