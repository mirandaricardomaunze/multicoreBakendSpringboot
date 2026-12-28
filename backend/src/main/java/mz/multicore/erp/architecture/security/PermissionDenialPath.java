package mz.multicore.erp.architecture.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Path of a refused request as it may be kept (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4.2, AR-03). It is built from the
 * route template, never from the text the caller typed, so usernames, voucher codes and anything else in the address stay
 * out: {@code /api/users/{username}/role}. Only record numbers, years and months are filled in.
 */
final class PermissionDenialPath {

    /** No controller answers the address, so none of its text can be trusted. */
    private static final String UNKNOWN_ROUTE = "/api/**";

    /** {@code {name}}, {@code {name:regex}} or {@code {*name}}. */
    private static final Pattern VARIABLE = Pattern.compile("\\{\\*?(\\w+)(?::[^{}]*)?}");
    private static final Pattern RECORD_NUMBER_NAME = Pattern.compile("id|\\w+Id");
    private static final Set<String> PERIOD_NAMES = Set.of("year", "month");
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");

    private PermissionDenialPath() {
    }

    static String of(HttpServletRequest request) {
        Object template = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (template == null || template.toString().endsWith("/**")) {
            return UNKNOWN_ROUTE;
        }
        Object values = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return fill(template.toString(), values instanceof Map<?, ?> variables ? variables : Map.of());
    }

    private static String fill(String template, Map<?, ?> values) {
        return VARIABLE.matcher(template).replaceAll(variable -> {
            String name = variable.group(1);
            Object value = values.get(name);
            return Matcher.quoteReplacement(mayBeKept(name, value) ? value.toString() : "{" + name + "}");
        });
    }

    private static boolean mayBeKept(String name, Object value) {
        return value != null && (PERIOD_NAMES.contains(name) || RECORD_NUMBER_NAME.matcher(name).matches())
                && DIGITS.matcher(value.toString()).matches();
    }
}
