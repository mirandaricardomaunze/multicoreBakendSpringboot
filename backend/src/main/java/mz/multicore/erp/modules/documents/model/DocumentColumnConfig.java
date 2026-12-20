package mz.multicore.erp.modules.documents.model;

import mz.multicore.erp.architecture.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration (per company) of which columns appear in the line table of commercial documents
 * (invoice, order, credit note, guide — which share the {@code LineItemsTableRenderer}).
 * One row per company; absence = all visible (default).
 */
@Entity
@Table(name = "document_column_config",
        uniqueConstraints = @UniqueConstraint(name = "uk_doc_col_company_type",
                columnNames = {"company_id", "document_type"}))
@Getter
@Setter
public class DocumentColumnConfig extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    /** Document type this configuration applies to (commercial vs POS receipt). */
    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 20)
    private DocumentType documentType = DocumentType.COMMERCIAL;

    @Column(name = "show_barcode", nullable = false)
    private boolean showBarcode = true;

    @Column(name = "show_reference", nullable = false)
    private boolean showReference = true;

    @Column(name = "show_description", nullable = false)
    private boolean showDescription = true;

    @Column(name = "show_expiry", nullable = false)
    private boolean showExpiry = true;

    @Column(name = "show_quantity", nullable = false)
    private boolean showQuantity = true;

    /** Line quantity converted to equivalent commercial packages. */
    @Column(name = "show_packages", nullable = false)
    private boolean showPackages = true;

    /** Line quantity converted to full or partial boxes. */
    @Column(name = "show_boxes", nullable = false)
    private boolean showBoxes = true;

    /** Percentage of a full box represented by the line quantity. */
    @Column(name = "show_box_percentage", nullable = false)
    private boolean showBoxPercentage = true;

    @Column(name = "show_unit_price", nullable = false)
    private boolean showUnitPrice = true;

    @Column(name = "show_tax", nullable = false)
    private boolean showTax = true;

    @Column(name = "show_subtotal", nullable = false)
    private boolean showSubtotal = true;

    /** Custom comment/footer (applies to the POS receipt). Empty = default text. */
    @Column(name = "footer_comment", length = 255)
    private String footerComment;

    /** Template accent colour {@code #RRGGBB} (DT-01). Null = {@code PdfTheme} colour. */
    @Column(name = "accent_color", length = 7)
    private String accentColor;

    /** Logo position in the header; without a company logo, nothing appears. */
    @Enumerated(EnumType.STRING)
    @Column(name = "logo_position", nullable = false, length = 10)
    private DocumentLogoPosition logoPosition = DocumentLogoPosition.LEFT;

    /** Free-form notes printed before the footer (up to 500 characters). */
    @Column(name = "template_notes", length = 500)
    private String templateNotes;

    /** Imprime o QR code de consulta quando o documento o tiver. */
    @Column(name = "show_qr_code", nullable = false)
    private boolean showQrCode = true;

    /** Bank accounts printed in the bank details block (up to 3, in the chosen order). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "document_template_bank_accounts",
            joinColumns = @JoinColumn(name = "config_id"))
    @OrderColumn(name = "sort_order")
    private List<DocumentBankAccount> bankAccounts = new ArrayList<>();
}
