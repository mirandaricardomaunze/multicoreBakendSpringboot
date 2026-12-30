package mz.multicore.erp.architecture.security;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Locale;

/** Mirrors the role of the current request in Spring Security. */
final class SecurityContextAuthority {

    private static final String PREFIX = "ROLE_";

    private SecurityContextAuthority() {
    }

    static void set(String username, String role) {
        if (role == null || role.isBlank()) {
            return;
        }
        String authority = (role.startsWith(PREFIX) ? role : PREFIX + role).toUpperCase(Locale.ROOT);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                username, null, List.of(new SimpleGrantedAuthority(authority))));
    }
}
