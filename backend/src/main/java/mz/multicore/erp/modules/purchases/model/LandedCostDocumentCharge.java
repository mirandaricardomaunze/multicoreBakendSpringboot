package mz.multicore.erp.modules.purchases.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;

import java.math.BigDecimal;

/**
 * Cost line saved on an "Custos de Importação" document (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.1):
 * type, supplier, currency and rate (snapshot), amount excluding VAT in the line currency and the service VAT rate.
 * Each line has its own debt to the supplier, a {@link PurchaseDocumentKind#LANDED_COST} document in
 * {@code purchases} that shows up in accounts payable and is paid with the normal supplier payment action.
 */
@Entity
@Table(name = "landed_cost_charges")
@Getter
@Setter
public class LandedCostDocumentCharge extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "charge_type", nullable = false, length = 30)
    private LandedCostType chargeType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "exchange_rate", nullable = false, precision = 18, scale = 4)
    private BigDecimal exchangeRate;

    /** Amount excluding VAT in the line currency (for customs VAT, the tax itself). */
    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    /** Service VAT rate as a percentage (16 = 16%); empty without VAT and for customs VAT. */
    @Column(name = "vat_rate_percent", precision = 7, scale = 4)
    private BigDecimal vatRatePercent;

    /** Dívida desta linha ao seu fornecedor. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payable_purchase_id", nullable = false, unique = true)
    private Purchase payable;

    /** Line to save from the already validated amount and the company's supplier. */
    public static LandedCostDocumentCharge of(LandedCostCharge charge, Supplier supplier) {
        LandedCostDocumentCharge line = new LandedCostDocumentCharge();
        line.setChargeType(charge.type());
        line.setSupplier(supplier);
        line.setCurrency(charge.currency().currency());
        line.setExchangeRate(charge.currency().exchangeRate());
        line.setAmount(charge.amount());
        line.setVatRatePercent(charge.vatRatePercent());
        return line;
    }

    /** O valor desta linha com as regras de custo e IVA (§4.2). */
    public LandedCostCharge charge() {
        return new LandedCostCharge(chargeType, new DocumentCurrency(currency, exchangeRate), amount, vatRatePercent);
    }

    /**
     * Creates this line's debt to the supplier: number {@code <CI no.>-<line no.>}, in the line currency and at its
     * rate, total with VAT and the service VAT (for customs VAT, the whole amount). No warehouse or lines: it does
     * not touch stock.
     */
    public Purchase createPayable(LandedCostDocument document, int sequence) {
        LandedCostCharge value = charge();
        Purchase debt = new Purchase();
        debt.setDocumentKind(PurchaseDocumentKind.LANDED_COST);
        debt.setCompany(document.getCompany());
        debt.setSupplier(supplier);
        debt.applyDocumentCurrency(value.currency());
        debt.setPurchaseNumber(document.getDocumentNumber() + "-" + sequence);
        debt.setPurchaseDate(document.getDocumentDate().atStartOfDay());
        debt.setDescription("Custos de Importação " + document.getDocumentNumber() + " · " + chargeType.label());
        debt.applyTotal(value.documentTotalAmount());
        debt.setTaxAmount(value.documentVatAmount());
        this.payable = debt;
        return debt;
    }
}
