package mz.multicore.erp.modules.comercial.controller;

import jakarta.validation.Valid;
import mz.multicore.erp.modules.comercial.dto.CancelSiteReturnRequest;
import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryProofDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryScheduleDTO;
import mz.multicore.erp.modules.comercial.dto.MarkNotDeliveredRequest;
import mz.multicore.erp.modules.comercial.dto.RegisterSiteReturnRequest;
import mz.multicore.erp.modules.comercial.dto.ScheduleDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
import mz.multicore.erp.modules.comercial.service.DeliveryAgendaService;
import mz.multicore.erp.modules.comercial.service.DeliveryProofService;
import mz.multicore.erp.modules.comercial.service.DeliveryScheduleService;
import mz.multicore.erp.modules.comercial.service.SiteReturnQueryService;
import mz.multicore.erp.modules.comercial.service.SiteReturnReceiptService;
import mz.multicore.erp.modules.comercial.service.SiteReturnService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * HTTP layer for the delivery schedule, proof of delivery and on-site return of delivery guides
 * (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.4). Only delegates: rules, active company, roles and auditing live in the
 * services; the {@code /api/comercial/delivery-guides} area belongs to management in {@code ApiRolePolicy}.
 */
@RestController
@RequestMapping("/api/comercial/delivery-guides")
public class DeliveryScheduleController {

    private final DeliveryScheduleService scheduleService;
    private final DeliveryAgendaService agendaService;
    private final DeliveryProofService proofService;
    private final SiteReturnService siteReturnService;
    private final SiteReturnReceiptService receiptService;
    private final SiteReturnQueryService siteReturnQueryService;

    public DeliveryScheduleController(DeliveryScheduleService scheduleService, DeliveryAgendaService agendaService,
                                      DeliveryProofService proofService, SiteReturnService siteReturnService,
                                      SiteReturnReceiptService receiptService,
                                      SiteReturnQueryService siteReturnQueryService) {
        this.scheduleService = scheduleService;
        this.agendaService = agendaService;
        this.proofService = proofService;
        this.siteReturnService = siteReturnService;
        this.receiptService = receiptService;
        this.siteReturnQueryService = siteReturnQueryService;
    }

    /** Schedule for the day (tomorrow by default), optionally for a single truck. */
    @GetMapping("/agenda")
    public ResponseEntity<DeliveryAgendaDTO> agenda(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
            @RequestParam(required = false) Long vehicleId) {
        return ResponseEntity.ok(agendaService.agenda(day, vehicleId));
    }

    @PostMapping("/{id}/schedule")
    public ResponseEntity<DeliveryScheduleDTO> schedule(@PathVariable Long id,
                                                        @Valid @RequestBody ScheduleDeliveryRequest request) {
        return ResponseEntity.ok(scheduleService.schedule(id, request));
    }

    @PostMapping("/{id}/not-delivered")
    public ResponseEntity<DeliveryScheduleDTO> notDelivered(@PathVariable Long id,
                                                            @Valid @RequestBody MarkNotDeliveredRequest request) {
        return ResponseEntity.ok(scheduleService.markNotDelivered(id, request));
    }

    @PostMapping("/{id}/deliver")
    public ResponseEntity<DeliveryProofDTO> deliver(@PathVariable Long id,
                                                    @Valid @RequestBody ConfirmDeliveryRequest request) {
        return ResponseEntity.ok(proofService.confirm(id, request));
    }

    /** Proof of delivery for the guide; 204 until it has been recorded. */
    @GetMapping("/{id}/proof")
    public ResponseEntity<DeliveryProofDTO> proof(@PathVariable Long id) {
        return proofService.find(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}/site-returns")
    public ResponseEntity<List<SiteReturnDTO>> siteReturns(@PathVariable Long id) {
        return ResponseEntity.ok(siteReturnQueryService.findByGuide(id));
    }

    @PostMapping("/{id}/site-returns")
    public ResponseEntity<SiteReturnDTO> registerSiteReturn(@PathVariable Long id,
                                                            @Valid @RequestBody RegisterSiteReturnRequest request) {
        return ResponseEntity.ok(siteReturnService.register(id, request));
    }

    @PostMapping("/site-returns/{returnId}/receive")
    public ResponseEntity<SiteReturnDTO> receiveSiteReturn(@PathVariable Long returnId) {
        return ResponseEntity.ok(receiptService.receive(returnId));
    }

    @PostMapping("/site-returns/{returnId}/cancel")
    public ResponseEntity<SiteReturnDTO> cancelSiteReturn(@PathVariable Long returnId,
                                                          @Valid @RequestBody(required = false) CancelSiteReturnRequest body) {
        return ResponseEntity.ok(siteReturnService.cancel(returnId, body == null ? null : body.reason()));
    }

    /** Returns received whose credit note is still pending (management bell). */
    @GetMapping("/site-returns/credit-note-issues")
    public ResponseEntity<List<SiteReturnDTO>> creditNoteIssues() {
        return ResponseEntity.ok(siteReturnQueryService.creditNoteIssues());
    }
}
