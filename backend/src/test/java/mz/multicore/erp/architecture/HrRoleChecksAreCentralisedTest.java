package mz.multicore.erp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <b>The HR role check has one implementation, not thirteen.</b>
 *
 * <p>Until this guard existed, thirteen services in the HR module each had their own private copy of
 * {@code !"ADMIN".equalsIgnoreCase(role) && !"MANAGER".equalsIgnoreCase(role)}, while the project
 * already had a canonical {@code PermissionGuard.requireManagerOrAdmin}. The mechanics were identical in
 * all; only the message changed.
 *
 * <p>The danger of thirteen copies of an authorisation rule is not the repetition — it is divergence.
 * It would take only a fourteenth being written with {@code equals} instead of {@code equalsIgnoreCase}, or
 * forgetting {@code ADMIN}, to open a door that <b>cannot be seen by running the program</b>: the
 * service tests pass, the screen behaves perfectly, and the only evidence is in a comparison
 * operator. It is the same argument as {@code HrDoesNotKnowAccountingTest} — the difference between the
 * two solutions is only visible in the source code, so the source code is where it is measured.
 */
class HrRoleChecksAreCentralisedTest {

    private static final Path HR = Path.of("src", "main", "java", "mz", "multicore", "erp",
            "modules", "hr");

    /** Hand-written role comparison, in any of the forms in which it appeared. */
    private static final Pattern HAND_ROLLED = Pattern.compile(
            "\"(ADMIN|MANAGER)\"\\s*\\.\\s*equals(IgnoreCase)?\\s*\\(\\s*role");

    @Test
    void noHrSourceComparesRolesByHand() throws IOException {
        List<String> offenders;
        try (Stream<Path> sources = Files.walk(HR)) {
            offenders = sources
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(HrRoleChecksAreCentralisedTest::comparesRolesByHand)
                    .map(Path::toString)
                    .toList();
        }

        assertThat(offenders)
                .as("ficheiros do RH que comparam o perfil à mão — a verificação faz-se por "
                        + "PermissionGuard.requireManagerOrAdmin(operacao) ou pelo HrAccessGuard")
                .isEmpty();
    }

    /** And the HR guard must not go back to having its own rule: it delegates to the canonical one. */
    @Test
    void hrAccessGuardDelegatesToTheCanonicalPermissionGuard() throws IOException {
        String guard = Files.readString(HR.resolve(Path.of("service", "HrAccessGuard.java")));

        assertThat(guard)
                .as("o HrAccessGuard tem de encaminhar para o PermissionGuard, não reimplementá-lo")
                .contains("PermissionGuard.requireManagerOrAdmin")
                .contains("PermissionGuard.isManagerOrAdmin");
        assertThat(HAND_ROLLED.matcher(withoutComments(guard)).find())
                .as("nem o próprio guard pode comparar papéis à mão")
                .isFalse();
    }

    private static boolean comparesRolesByHand(Path source) {
        try {
            return HAND_ROLLED.matcher(withoutComments(Files.readString(source))).find();
        } catch (IOException ex) {
            throw new IllegalStateException("Não foi possível ler " + source, ex);
        }
    }

    /**
     * A comment is not code. This guard must allow documenting the old pattern — it is
     * precisely where it is explained why it was removed.
     */
    private static String withoutComments(String source) {
        return source.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }
}
