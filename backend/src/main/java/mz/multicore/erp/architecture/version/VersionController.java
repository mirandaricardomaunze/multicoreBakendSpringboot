package mz.multicore.erp.architecture.version;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Server version and client version policy.
 *
 * <p>Public on purpose (like {@code /actuator/health}): the desktop must be able to query it
 * <b>before</b> login — startup is when it makes sense to warn that there is a new version, not after
 * the operator is already in the middle of a sale.
 */
@RestController
@RequestMapping("/api/version")
public class VersionController {

    private final String serverVersion;
    private final String minClientVersion;

    public VersionController(
            @Value("${app.version:0.0.0}") String serverVersion,
            @Value("${app.client.min-version:0.0.0}") String minClientVersion) {
        this.serverVersion = serverVersion;
        this.minClientVersion = minClientVersion;
    }

    @GetMapping
    public ResponseEntity<ServerVersionDTO> getVersion() {
        return ResponseEntity.ok(new ServerVersionDTO(serverVersion, minClientVersion));
    }
}
