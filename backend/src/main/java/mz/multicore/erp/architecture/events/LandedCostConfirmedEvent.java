package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Confirmed "Custos de Importação" document, with the entry amounts already in base currency
 * (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.4).
 *
 * @param stockAmount part of the cost that raised the average cost of existing stock (debit 3201)
 * @param soldAmount  part of the cost already sold (debit 6101)
 * @param vatAmount   customs VAT and VAT on services (debit 2432)
 * @param payables    debt of each line to its supplier, in base currency (credit 2201)
 * @param soldByWarehouse sold part split by the warehouse of each purchase (CC-05): each part goes to 6101 in the cost centre
 *                    of that warehouse; empty books the whole {@code soldAmount} in the default centre
 */
public record LandedCostConfirmedEvent(
        Long companyId,
        Long documentId,
        String documentNumber,
        LocalDate date,
        BigDecimal stockAmount,
        BigDecimal soldAmount,
        BigDecimal vatAmount,
        List<Payable> payables,
        List<WarehouseShare> soldByWarehouse
) {
    public LandedCostConfirmedEvent {
        payables = payables == null ? List.of() : List.copyOf(payables);
        soldByWarehouse = soldByWarehouse == null ? List.of() : List.copyOf(soldByWarehouse);
    }

    /** Document without a split by warehouse (sold part goes to the default centre). */
    public LandedCostConfirmedEvent(Long companyId, Long documentId, String documentNumber, LocalDate date,
                                    BigDecimal stockAmount, BigDecimal soldAmount, BigDecimal vatAmount,
                                    List<Payable> payables) {
        this(companyId, documentId, documentNumber, date, stockAmount, soldAmount, vatAmount, payables, List.of());
    }

    /** Part of an amount that belongs to a warehouse ({@code warehouseId} may be {@code null}: default centre). */
    public record WarehouseShare(Long warehouseId, BigDecimal amount) {}

    /** Debt of a cost line: number {@code <CI>-n}, supplier and total including VAT in base currency. */
    public record Payable(String number, String supplierName, BigDecimal amount) {}
}
