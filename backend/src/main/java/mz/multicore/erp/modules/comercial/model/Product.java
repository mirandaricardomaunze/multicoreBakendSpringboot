package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.fiscal.model.TaxRate;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "products")
@Getter
@Setter
public class Product extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "sku", nullable = false, unique = true)
    private String sku;

    @Column(name = "reference", unique = true)
    private String reference;

    @Column(name = "barcode", unique = true)
    private String barcode;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "unit_price", nullable = false)
    private BigDecimal unitPrice;

    /** Weighted average cost, 4 decimals (V181). */
    @Column(name = "purchase_price", precision = 38, scale = 4)
    private BigDecimal purchasePrice = BigDecimal.ZERO;

    @Column(name = "min_stock")
    private BigDecimal minStock = BigDecimal.ZERO;

    /** Wholesale selling price (optional). Applies when the line quantity is ≥ {@link #wholesaleMinQty}. */
    @Column(name = "wholesale_price")
    private BigDecimal wholesalePrice;

    /** Minimum quantity (in units) from which {@link #wholesalePrice} applies. */
    @Column(name = "wholesale_min_qty")
    private BigDecimal wholesaleMinQty;

    /** Total derivado de unidades por caixa, mantido para consultas e clientes anteriores. */
    @Column(name = "units_per_box", nullable = false)
    private int unitsPerBox = 1;

    /** Number of commercial packs that make up a box. */
    @Column(name = "packages_per_box", nullable = false)
    private int packagesPerBox = 1;

    /** Número de unidades-base contidas em cada embalagem comercial. */
    @Column(name = "units_per_package", nullable = false)
    private int unitsPerPackage = 1;

    @Column(name = "net_unit_weight_kg", precision = 12, scale = 3)
    private BigDecimal netUnitWeightKg;

    @Column(name = "gross_unit_weight_kg", precision = 12, scale = 3)
    private BigDecimal grossUnitWeightKg;

    @Enumerated(EnumType.STRING)
    @Column(name = "sale_type", nullable = false, length = 20)
    private ProductSaleType saleType = ProductSaleType.UNIT;

    /**
     * Explicit base unit (SA-C02, {@code docs/UNIDADES_MEDIDA_SPEC.md}). {@code null} for older products,
     * whose base is then "KG" for weighed sales and "UN" otherwise, which is what their stock always meant.
     * See {@code ProductUnitService.baseUnitCodeOf}.
     */
    @Column(name = "base_unit_code", length = 20)
    private String baseUnitCode;

    @Column(name = "stock_tracked", nullable = false)
    private boolean stockTracked = true;

    /**
     * System product whose price is set by the document that issues it, not by the product or a price list: the CRM
     * labour line is billed at the hourly rate of the work date, frozen on the work sheet. Not editable on screen.
     */
    @Column(name = "price_from_document", nullable = false, columnDefinition = "boolean default false not null")
    private boolean priceFromDocument;

    /** Perecível: compras e entradas manuais de stock exigem data de validade do lote. */
    @Column(name = "tracks_expiry", nullable = false, columnDefinition = "boolean default false not null")
    private boolean tracksExpiry = false;

    /** Shelf life in days: a carcass breakdown dates the cut's lot this many days after the breakdown. */
    @Column(name = "shelf_life_days")
    private Integer shelfLifeDays;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private ProductCategory category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_unit_id")
    private mz.multicore.erp.modules.purchases.model.BusinessUnit businessUnit;

    /**
     * Product VAT rate (dynamic VAT). Points to a configurable {@link TaxRate}
     * (standard 16%, reduced, exempt). When null, the system default rate applies.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tax_rate_id")
    private TaxRate taxRate;

    /** "Publicar na loja online" (docs/LOJA_ONLINE_SPEC.md §3.1): off by default. */
    @Column(name = "published_online", nullable = false, columnDefinition = "boolean default false not null")
    private boolean publishedOnline = false;

    @Column(name = "description", length = 500)
    private String description;

    /** Product image (thumbnail ~320px) for the POS card catalogue. */
    @Column(name = "image_data", length = 16_777_216)
    private byte[] imageData;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "product_companies",
            joinColumns = @JoinColumn(name = "product_id"),
            inverseJoinColumns = @JoinColumn(name = "company_id"),
            uniqueConstraints = @UniqueConstraint(name = "uk_product_company", columnNames = {"product_id", "company_id"})
    )
    private Set<Company> companies = new LinkedHashSet<>();

    public boolean belongsToCompany(Long companyId) {
        return companyId != null && companies.stream().anyMatch(company -> companyId.equals(company.getId()));
    }

    /**
     * Effective unit price for a given quantity: applies the wholesale price when defined and the
     * quantity reaches the wholesale minimum; otherwise, the retail price ({@link #unitPrice}).
     * Pure domain rule (no IO) - used by invoicing, orders and POS.
     */
    public BigDecimal effectiveUnitPrice(BigDecimal quantity) {
        if (wholesalePrice != null && wholesaleMinQty != null && quantity != null
                && wholesaleMinQty.signum() > 0
                && quantity.compareTo(wholesaleMinQty) >= 0) {
            return wholesalePrice;
        }
        return unitPrice;
    }

    /**
     * Effective VAT rate of the item: the one on record ({@link #taxRate}) and, in its absence, the
     * system default rate. <b>Single source</b> for all sales documents - the rate is a
     * property of the item, not of the screen selling it, so POS, invoice and order must
     * always arrive at the same value. Pure domain rule (no IO).
     */
    public BigDecimal effectiveTaxRate() {
        return taxRate != null && taxRate.getRate() != null
                ? taxRate.getRate()
                : mz.multicore.erp.architecture.pricing.TaxRates.STANDARD_VAT;
    }

    /**
     * Refuses the system product "Adiantamento" outside the advances module: it is only sold through an
     * advance invoice with the amount actually received ({@code docs/ADIANTAMENTOS_SPEC.md}).
     */
    public Product requireOrdinarySale() {
        if (mz.multicore.erp.modules.advances.AdvancePayments.isSystemSku(sku)) {
            throw new mz.multicore.erp.architecture.exception.BusinessRuleException(
                    "O artigo Adiantamento só se usa no módulo Adiantamentos.");
        }
        return this;
    }
}
