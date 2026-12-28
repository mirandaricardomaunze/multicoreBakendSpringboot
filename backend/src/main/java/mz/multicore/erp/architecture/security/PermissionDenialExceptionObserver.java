package mz.multicore.erp.architecture.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

/**
 * Sees every exception that leaves a controller before the exception handlers do, so refusals decided in a service
 * are published wherever they come from. It only observes: the handlers still write the answer.
 */
@Component
public class PermissionDenialExceptionObserver implements HandlerExceptionResolver, Ordered {

    private final PermissionDenialPublisher denials;

    public PermissionDenialExceptionObserver(PermissionDenialPublisher denials) {
        this.denials = denials;
    }

    @Override
    public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response, Object handler,
                                         Exception ex) {
        denials.publishIfDenied(request, ex);
        return null;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
