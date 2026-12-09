package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.validation.ImagePayloadValidator;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.DeliveryProofDTO;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideStatus;
import mz.multicore.erp.modules.comercial.model.DeliveryProof;
import mz.multicore.erp.modules.comercial.model.DeliveryStatus;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.DeliveryProofRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Prova de entrega das guias de remessa agendadas (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2): nome de quem recebeu
 * obrigatório, documento, assinatura e foto opcionais; quem registou e quando. A prova é imutável e não mexe no
 * stock (ele saiu na aprovação da guia).
 */
@Service
public class DeliveryProofService {

    static final int MAX_IMAGE_BYTES = 2 * 1024 * 1024;
    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 120;
    private static final int MAX_DOCUMENT_LENGTH = 40;

    private final DeliveryGuideRepository guideRepository;
    private final DeliveryGuideQueryService queryService;
    private final DeliveryProofRepository proofRepository;
    private final AuditLogService auditLogService;

    public DeliveryProofService(DeliveryGuideRepository guideRepository, DeliveryGuideQueryService queryService,
                                DeliveryProofRepository proofRepository, AuditLogService auditLogService) {
        this.guideRepository = guideRepository;
        this.queryService = queryService;
        this.proofRepository = proofRepository;
        this.auditLogService = auditLogService;
    }

    /** Regista a entrega de uma guia agendada; a data/hora é a do registo. */
    @Transactional
    public DeliveryProofDTO confirm(Long guideId, ConfirmDeliveryRequest request) {
        String receiverName = receiverName(request);
        String receiverDocument = receiverDocument(request.receiverDocument());
        byte[] signature = image(request.signature());
        byte[] photo = image(request.photo());

        guideRepository.findForUpdate(guideId, CurrentUserContext.requireCurrentCompanyId());
        DeliveryGuide guide = queryService.load(guideId);
        if (guide.getStatus() != DeliveryGuideStatus.APPROVED) {
            throw new BusinessRuleException("Só as guias aprovadas podem ser entregues. Estado actual: "
                    + guide.getStatus().getLabel());
        }
        if (guide.getDeliveryStatus() == DeliveryStatus.DELIVERED || proofRepository.existsByGuideId(guideId)) {
            throw new BusinessRuleException("A entrega da guia " + guide.getGuideNumber()
                    + " já foi registada e a prova não pode ser alterada.");
        }
        if (guide.getDeliveryStatus() != DeliveryStatus.SCHEDULED) {
            throw new BusinessRuleException("Só as entregas agendadas podem ser registadas. Estado actual: "
                    + guide.getDeliveryStatus().getLabel());
        }

        DeliveryProof proof = new DeliveryProof();
        proof.setGuide(guide);
        proof.setReceiverName(receiverName);
        proof.setReceiverDocument(receiverDocument);
        proof.setSignature(signature);
        proof.setPhoto(photo);
        proof.setDeliveredAt(LocalDateTime.now());
        proof.setDeliveredBy(CurrentUserContext.getUsername());
        proof.setCreatedBy(CurrentUserContext.getUsername());
        DeliveryProof saved = proofRepository.save(proof);

        guide.setDeliveryStatus(DeliveryStatus.DELIVERED);
        guideRepository.save(guide);

        auditLogService.logCurrent("DELIVERY_CONFIRM", String.format("Guia %s entregue a %s%s.",
                guide.getGuideNumber(), receiverName,
                receiverDocument != null ? " (" + receiverDocument + ")" : ""));
        return toDTO(saved);
    }

    /** Prova de entrega da guia (da empresa activa), se já foi registada. */
    @Transactional(readOnly = true)
    public Optional<DeliveryProofDTO> find(Long guideId) {
        DeliveryGuide guide = queryService.load(guideId);
        return proofRepository.findByGuideId(guide.getId()).map(DeliveryProofService::toDTO);
    }

    /**
     * Prova da guia para o PDF (com a assinatura), só da empresa activa. Quem imprime já carregou a guia; aqui
     * não se volta a carregá-la.
     */
    @Transactional(readOnly = true)
    public Optional<DeliveryProofPrint> findForPrint(Long guideId) {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        return proofRepository.findByGuideId(guideId)
                .filter(p -> p.getGuide().getCompany() != null
                        && Objects.equals(p.getGuide().getCompany().getId(), companyId))
                .map(p -> new DeliveryProofPrint(p.getReceiverName(), p.getReceiverDocument(),
                        p.getDeliveredAt(), p.getSignature()));
    }

    private static String receiverName(ConfirmDeliveryRequest request) {
        String name = request == null || request.receiverName() == null ? "" : request.receiverName().strip();
        if (name.length() < MIN_NAME_LENGTH) {
            throw new BusinessRuleException("Indique o nome de quem recebeu o material (pelo menos "
                    + MIN_NAME_LENGTH + " caracteres).");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new BusinessRuleException("O nome de quem recebeu não pode ter mais de "
                    + MAX_NAME_LENGTH + " caracteres.");
        }
        return name;
    }

    private static String receiverDocument(String document) {
        String value = document == null ? "" : document.strip();
        if (value.length() > MAX_DOCUMENT_LENGTH) {
            throw new BusinessRuleException("O documento de quem recebeu não pode ter mais de "
                    + MAX_DOCUMENT_LENGTH + " caracteres.");
        }
        return value.isEmpty() ? null : value;
    }

    private static byte[] image(byte[] data) {
        if (data == null || data.length == 0) {
            return null;
        }
        ImagePayloadValidator.validate(data, MAX_IMAGE_BYTES);
        return data;
    }

    static DeliveryProofDTO toDTO(DeliveryProof proof) {
        DeliveryGuide guide = proof.getGuide();
        DeliveryStatus status = guide.getDeliveryStatus();
        return new DeliveryProofDTO(
                guide.getId(),
                guide.getGuideNumber(),
                status.name(),
                status.getLabel(),
                proof.getReceiverName(),
                proof.getReceiverDocument(),
                proof.getDeliveredAt(),
                proof.getDeliveredBy(),
                proof.getSignature() != null && proof.getSignature().length > 0,
                proof.getPhoto() != null && proof.getPhoto().length > 0);
    }
}
