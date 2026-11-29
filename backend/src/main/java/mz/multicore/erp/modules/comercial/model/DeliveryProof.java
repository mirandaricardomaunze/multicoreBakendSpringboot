package mz.multicore.erp.modules.comercial.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;

import java.time.LocalDateTime;

/**
 * Prova de entrega de uma guia de remessa: quem recebeu, quando e quem registou; assinatura e foto opcionais,
 * guardadas na BD (nunca no disco do servidor). Imutável depois de criada (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2).
 * Fica numa tabela própria para que as imagens não pesem na leitura das guias.
 */
@Entity
@Table(name = "delivery_proofs", uniqueConstraints = @UniqueConstraint(
        name = "uk_delivery_proofs_guide", columnNames = "guide_id"))
@Getter
@Setter
public class DeliveryProof extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guide_id", nullable = false)
    private DeliveryGuide guide;

    @Column(name = "receiver_name", nullable = false, length = 120)
    private String receiverName;

    /** BI/NUIT de quem recebeu (opcional). */
    @Column(name = "receiver_document", length = 40)
    private String receiverDocument;

    @Column(name = "signature", length = 16_777_216)
    private byte[] signature;

    @Column(name = "photo", length = 16_777_216)
    private byte[] photo;

    @Column(name = "delivered_at", nullable = false)
    private LocalDateTime deliveredAt;

    @Column(name = "delivered_by", length = 80)
    private String deliveredBy;
}
