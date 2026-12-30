package mz.multicore.erp.architecture.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:role-policy-coverage;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@ActiveProfiles("test")
@DisplayName("Harness de cobertura integral da política HTTP (RPC-01)")
class ApiRolePolicyEndpointCoverageHarnessTest {

    private static final Pattern BASELINE_REQUEST = Pattern.compile("[A-Z]+ /api/\\S+");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    @DisplayName("RPC-01: todo endpoint /api de Controller possui classificação explícita")
    void everyApiEndpointIsExplicitlyClassified() {
        List<String> missing = new ArrayList<>();

        mappings.getHandlerMethods().forEach((mapping, handler) -> {
            if (!handler.getBeanType().isAnnotationPresent(RestController.class)) return;
            Set<String> paths = mapping.getPatternValues();
            Set<org.springframework.web.bind.annotation.RequestMethod> methods = mapping.getMethodsCondition().getMethods();
            for (String path : paths) {
                if (!path.startsWith("/api/")) continue;
                if (methods.isEmpty()) {
                    for (HttpMethod method : List.of(HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT,
                            HttpMethod.PATCH, HttpMethod.DELETE)) {
                        collectIfMissing(missing, method.name(), path, mapping);
                    }
                } else {
                    methods.forEach(method -> collectIfMissing(missing, method.name(), path, mapping));
                }
            }
        });

        missing.sort(Comparator.naturalOrder());
        assertTrue(missing.isEmpty(), () -> "Endpoints sem classificação em ApiRolePolicy:\n"
                + String.join("\n", missing));
    }

    @Test
    @DisplayName("PC-02: os pedidos que servem de referência aos perfis de base são rotas reais")
    void builtInRoleBaselineUsesRealRoutes() throws IOException {
        List<String> requests;
        try (InputStream file = getClass().getResourceAsStream("/authorization/permission-requests.txt")) {
            String rows = new String(file.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^#.*$", "");
            requests = BASELINE_REQUEST.matcher(rows).results().map(MatchResult::group).toList();
        }
        List<String> unknown = requests.stream().filter(request -> !isMapped(request)).toList();

        assertFalse(requests.isEmpty());
        assertTrue(unknown.isEmpty(), () -> "Pedidos sem endpoint:\n" + String.join("\n", unknown));
    }

    private boolean isMapped(String request) {
        String[] parts = request.split(" ");
        PathContainer path = PathContainer.parsePath(parts[1]);
        return mappings.getHandlerMethods().keySet().stream()
                .filter(mapping -> mapping.getMethodsCondition().getMethods().contains(RequestMethod.valueOf(parts[0])))
                .flatMap(mapping -> mapping.getPathPatternsCondition().getPatterns().stream())
                .anyMatch(pattern -> pattern.matches(path));
    }

    private void collectIfMissing(List<String> missing, String method, String path, RequestMappingInfo mapping) {
        if (!ApiRolePolicy.isExplicitlyClassified(method, path)) {
            missing.add(method + " " + path + " (" + mapping + ")");
        }
    }
}
