package mz.multicore.erp.architecture.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Enumeration;

/** Trusts the forwarding chain only when the immediate peer is the configured proxy. */
@Component
public class ClientIpResolver {

    private final String trustedProxyHost;

    public ClientIpResolver(@Value("${security.trusted-proxy-host:}") String trustedProxyHost) {
        this.trustedProxyHost = trustedProxyHost == null ? "" : trustedProxyHost.trim();
    }

    public String resolve(HttpServletRequest request) {
        if (request == null) return "local";
        String remote = request.getRemoteAddr();
        if (remote == null || remote.isBlank()) return "local";
        if (isTrustedProxy(remote)) {
            Enumeration<String> values = request.getHeaders("X-Forwarded-For");
            String forwarded = null;
            while (values != null && values.hasMoreElements()) {
                forwarded = values.nextElement();
            }
            if (forwarded != null) {
                // The trusted proxy sets or appends the rightmost address after client-supplied entries.
                String nearest = forwarded.substring(forwarded.lastIndexOf(',') + 1).trim();
                if (nearest.length() <= 64 && nearest.matches("[0-9.]+|[0-9a-fA-F:]+")) {
                    return nearest;
                }
            }
        }
        return remote;
    }

    private boolean isTrustedProxy(String remote) {
        if (trustedProxyHost.isBlank()) return false;
        try {
            InetAddress address = InetAddress.getByName(remote);
            return Arrays.stream(InetAddress.getAllByName(trustedProxyHost))
                    .anyMatch(trusted -> trusted.equals(address));
        } catch (UnknownHostException ex) {
            return false;
        }
    }
}
