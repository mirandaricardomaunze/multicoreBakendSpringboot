package mz.multicore.erp.desktop.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every route the desktop calls for bank reconciliation must exist on the backend controller.
 * The client once called eight routes the server never exposed, so only listing statements worked.
 */
class BankReconciliationRoutesContractTest {

    private static final Path CLIENT = Path.of("src/main/java/mz/multicore/erp/desktop/client/BankReconciliationApiClient.java");
    private static final Path CONTROLLER = Path.of(
            "../backend/src/main/java/mz/multicore/erp/modules/financeira/controller/BankReconciliationController.java");

    @Test
    void everyClientRouteExistsOnTheController() throws IOException {
        Set<String> served = controllerRoutes(Files.readString(CONTROLLER));
        Set<String> called = clientRoutes(Files.readString(CLIENT));

        assertFalse(called.isEmpty(), "Nenhuma rota encontrada no cliente.");
        Set<String> missing = new TreeSet<>(called);
        missing.removeAll(served);
        assertTrue(missing.isEmpty(), "Rotas chamadas pelo desktop que o servidor não expõe: " + missing
                + "\nRotas do servidor: " + served);
    }

    /** "VERB /path" for each mapping, with path variables written as {}. */
    static Set<String> controllerRoutes(String source) {
        Matcher base = Pattern.compile("@RequestMapping\\(\"([^\"]+)\"\\)").matcher(source);
        assertTrue(base.find(), "Controller sem @RequestMapping.");
        Set<String> routes = new TreeSet<>();
        Matcher m = Pattern.compile("@(Get|Post|Put|Patch|Delete)Mapping\\(\"([^\"]*)\"\\)").matcher(source);
        while (m.find()) {
            routes.add(m.group(1).toUpperCase() + " " + (base.group(1) + m.group(2)).replaceAll("\\{[^}]+}", "{}"));
        }
        return routes;
    }

    /** "VERB /path" for each call, with concatenated values written as {} and the query string dropped. */
    static Set<String> clientRoutes(String source) {
        Set<String> routes = new TreeSet<>();
        Matcher m = Pattern.compile("\\.(get|getList|getBytes|post|put|patch|delete)\\((\"/api[^,;]*?)(?:,|\\);)").matcher(source);
        while (m.find()) {
            String verb = m.group(1).startsWith("get") ? "GET" : m.group(1).toUpperCase();
            String path = m.group(2)
                    .replaceAll("\"\\s*\\+\\s*[^+\"]+\\s*\\+\\s*\"", "{}")
                    .replaceAll("\"\\s*\\+\\s*[^+\"]+$", "{}")
                    .replace("\"", "");
            routes.add(verb + " " + path.replaceAll("\\?.*$", ""));
        }
        Matcher ternary = Pattern.compile("\\?\\s*\"(/api[^\"?]+)").matcher(source);
        while (ternary.find()) routes.add("GET " + ternary.group(1));
        return routes;
    }
}
