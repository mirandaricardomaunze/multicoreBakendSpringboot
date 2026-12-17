package mz.multicore.erp.architecture.version;

import mz.multicore.erp.architecture.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Record that a company was seen using a given version of the program.
 *
 * <p><b>What it is for:</b> before raising the minimum version one must know who gets left out.
 * Without this, deciding was blind — five stores could be blocked without even knowing they existed
 * on that version. One row per (company, version): it is not an access history, it is a snapshot
 * of who is on what.
 */
@Entity
@Table(name = "client_version_sightings", uniqueConstraints = @UniqueConstraint(
        name = "uk_client_version_company_version", columnNames = {"company_id", "client_version"}))
@Getter
@Setter
public class ClientVersionSighting extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Company that was active on the request. */
    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "client_version", nullable = false, length = 40)
    private String clientVersion;

    /** Last user seen on this version — helps know whom to phone. */
    @Column(name = "last_username", length = 80)
    private String lastUsername;

    @Column(name = "first_seen_at", nullable = false)
    private LocalDateTime firstSeenAt;

    @Column(name = "last_seen_at", nullable = false)
    private LocalDateTime lastSeenAt;
}
