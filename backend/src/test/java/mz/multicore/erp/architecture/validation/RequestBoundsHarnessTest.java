package mz.multicore.erp.architecture.validation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every value a client can send has an upper bound: text and lists need @Size, and nested request objects need
 * @Valid so their own constraints run. Without a bound a single request can fill memory or the database.
 */
@DisplayName("Harness de limites dos dados recebidos")
class RequestBoundsHarnessTest {

    private static final String ROOT_PACKAGE = "mz.multicore.erp.";

    @Test
    @DisplayName("BIV-02: textos e listas dos pedidos têm @Size e os objectos aninhados têm @Valid")
    void everyRequestValueIsBounded() throws Exception {
        Set<String> violations = new TreeSet<>();
        Deque<Class<?>> queue = new ArrayDeque<>(requestBodyTypes());
        Set<Class<?>> seen = new HashSet<>();
        while (!queue.isEmpty()) {
            Class<?> type = queue.pop();
            if (!seen.add(type)) continue;
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) continue;
                inspect(type, field, violations, queue);
            }
        }
        assertThat(violations).as("Campos sem limite (acrescentar @Size(max = ...) ou @Valid)").isEmpty();
    }

    private static void inspect(Class<?> owner, Field field, Set<String> violations, Deque<Class<?>> queue) {
        Class<?> raw = field.getType();
        String where = owner.getSimpleName() + "." + field.getName();
        boolean sized = field.isAnnotationPresent(Size.class) || field.getAnnotatedType().isAnnotationPresent(Size.class);
        boolean valid = field.isAnnotationPresent(Valid.class) || field.getAnnotatedType().isAnnotationPresent(Valid.class);
        if (raw == String.class || raw.isArray() || Collection.class.isAssignableFrom(raw) || Map.class.isAssignableFrom(raw)) {
            if (!sized) violations.add(where + ": falta @Size");
        }
        Class<?> element = elementType(field);
        if (element != null && isRequestType(element)) {
            boolean elementValid = valid || elementAnnotatedValid(field.getAnnotatedType());
            if (!elementValid) violations.add(where + ": falta @Valid nos elementos");
            queue.push(element);
        } else if (isRequestType(raw)) {
            if (!valid) violations.add(where + ": falta @Valid");
            queue.push(raw);
        }
    }

    private static Class<?> elementType(Field field) {
        if (field.getType().isArray()) return field.getType().getComponentType();
        if (!Collection.class.isAssignableFrom(field.getType())) return null;
        Type generic = field.getGenericType();
        if (generic instanceof ParameterizedType p && p.getActualTypeArguments()[0] instanceof Class<?> c) return c;
        return null;
    }

    private static boolean elementAnnotatedValid(AnnotatedType type) {
        return type instanceof AnnotatedParameterizedType p
                && p.getAnnotatedActualTypeArguments()[0].isAnnotationPresent(Valid.class);
    }

    private static boolean isRequestType(Class<?> type) {
        return !type.isEnum() && !type.isPrimitive() && type.getName().startsWith(ROOT_PACKAGE);
    }

    private static Set<Class<?>> requestBodyTypes() throws Exception {
        Set<Class<?>> types = new HashSet<>();
        Path classes = Path.of("target", "classes", "mz", "multicore", "erp");
        try (var paths = Files.walk(classes)) {
            for (Path path : paths.filter(p -> p.toString().endsWith("Controller.class") && !p.getFileName().toString().contains("$")).toList()) {
                String relative = classes.relativize(path).toString();
                Class<?> controller = Class.forName(ROOT_PACKAGE + relative.substring(0, relative.length() - 6).replace('/', '.').replace('\\', '.'));
                if (!controller.isAnnotationPresent(RestController.class)) continue;
                for (Method method : controller.getDeclaredMethods()) {
                    for (Parameter parameter : method.getParameters()) {
                        if (!parameter.isAnnotationPresent(RequestBody.class)) continue;
                        Class<?> body = parameter.getType();
                        if (Collection.class.isAssignableFrom(body) && parameter.getParameterizedType() instanceof ParameterizedType p
                                && p.getActualTypeArguments()[0] instanceof Class<?> c) {
                            body = c;
                        }
                        if (isRequestType(body)) types.add(body);
                    }
                }
            }
        }
        return types;
    }
}
