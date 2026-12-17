package mz.multicore.erp.architecture.security;

import jakarta.servlet.http.HttpServletRequest;

/** Request path inside the application (without the context path), for comparing with fixed routes. */
final class RequestPaths {

    private RequestPaths() {
    }

    static String withinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        return contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)
                ? uri.substring(contextPath.length()) : uri;
    }

    /** {@code path} is {@code prefix} or is beneath it, whole segment ({@code /portalx} is not under {@code /portal}). */
    static boolean isUnder(String path, String prefix) {
        return path != null && (path.equals(prefix) || path.startsWith(prefix + "/"));
    }
}
