package mz.multicore.erp.modules.authorization.service;

import mz.multicore.erp.modules.authorization.model.RoutePermission;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Reads {@code authorization/route-permissions.txt}, the permission of every route a company's user can call. */
@Component
public class RoutePermissionCatalog {

    private static final String FILE = "authorization/route-permissions.txt";
    private static final String SEPARATOR = " = ";

    private final Map<String, RoutePermission> byRequest;

    /** An unknown permission or a repeated route stops the start-up instead of granting something by mistake. */
    public RoutePermissionCatalog() {
        try {
            byRequest = new ClassPathResource(FILE).getContentAsString(StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split(SEPARATOR, 2))
                    .collect(Collectors.toUnmodifiableMap(row -> row[0], row -> RoutePermission.parse(row[1])));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** @param route as the controller declares it, such as {@code /api/comercial/orders/{id}/approve} */
    public Optional<RoutePermission> find(String method, String route) {
        return Optional.ofNullable(byRequest.get(method + " " + route));
    }

    /** Every {@code METHOD route} with its permission. */
    public Map<String, RoutePermission> all() {
        return byRequest;
    }
}
