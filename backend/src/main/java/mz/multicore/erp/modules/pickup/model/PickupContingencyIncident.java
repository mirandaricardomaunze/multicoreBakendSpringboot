package mz.multicore.erp.modules.pickup.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Provisional pickup slip printed without connection that the server refused when it arrived
 * ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.3). Keeps everything the slip carried plus the refusal
 * reason; one per provisional key.
 */
@Entity
@Table(name = "pickup_contingency_incidents", uniqueConstraints =
        @UniqueConstraint(name = "uk_pickup_incident_request", columnNames = {"company_id", "request_key"}))
@Getter
@Setter
public class PickupContingencyIncident extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    /** Account the slip pointed to; empty when it does not exist in this company. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private PickupAccount account;

    @Column(name = "request_key", nullable = false, length = 80)
    private String requestKey;

    @Column(name = "collector_name", nullable = false, length = 150)
    private String collectorName;

    @Column(name = "collector_document", length = 60)
    private String collectorDocument;

    @Column(name = "vehicle_plate", length = 30)
    private String vehiclePlate;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "offline_issued_at", nullable = false)
    private LocalDateTime offlineIssuedAt;

    @Column(name = "offline_issued_by", nullable = false, length = 100)
    private String offlineIssuedBy;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PickupContingencyIncidentStatus status = PickupContingencyIncidentStatus.REVIEW_NEEDED;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution", length = 30)
    private PickupIncidentResolution resolution;

    @Column(name = "resolution_note", length = 500)
    private String resolutionNote;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    /** LV numbers issued by the resolution, comma separated; empty when voided. */
    @Column(name = "resolution_slips", length = 200)
    private String resolutionSlips;

    @OneToMany(mappedBy = "incident", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<PickupContingencyIncidentLine> lines = new ArrayList<>();

    public void addLine(PickupContingencyIncidentLine line) {
        line.setIncident(this);
        lines.add(line);
    }
}
