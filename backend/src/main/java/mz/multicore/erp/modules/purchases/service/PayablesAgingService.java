package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.AgingBucketTotalDTO;
import mz.multicore.erp.modules.comercial.model.AgingBucket;
import mz.multicore.erp.modules.purchases.dto.PayablesAgingDTO;
import mz.multicore.erp.modules.purchases.dto.SupplierAgingDTO;
import mz.multicore.erp.modules.purchases.model.Purchase;
import mz.multicore.erp.modules.purchases.model.Supplier;
import mz.multicore.erp.modules.purchases.repository.PurchaseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Payables ageing (decision 2026-12-04): every live purchase with debt, by its due date (supplier invoice date plus
 * the supplier's term), in the same buckets as receivables and in base currency, so suppliers in USD and MZN add up.
 */
@Service
public class PayablesAgingService {

    private final PurchaseRepository purchaseRepository;

    public PayablesAgingService(PurchaseRepository purchaseRepository) {
        this.purchaseRepository = purchaseRepository;
    }

    @Transactional(readOnly = true)
    public PayablesAgingDTO getAging(LocalDate referenceDate) {
        LocalDate reference = referenceDate == null ? LocalDate.now() : referenceDate;
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        Map<AgingBucket, BigDecimal> bucketTotals = new EnumMap<>(AgingBucket.class);
        Map<AgingBucket, Integer> bucketCounts = new EnumMap<>(AgingBucket.class);
        Map<Long, SupplierAging> bySupplier = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal overdueTotal = BigDecimal.ZERO;
        for (Purchase purchase : purchaseRepository.findByCompanyId(companyId)) {
            if ("CANCELLED".equals(purchase.getStatus())) continue;
            BigDecimal owed = purchase.getBaseOutstanding();
            if (owed == null || owed.signum() <= 0) continue;
            LocalDate due = purchase.effectiveDueDate();
            int daysOverdue = reference.isAfter(due) ? (int) ChronoUnit.DAYS.between(due, reference) : 0;
            AgingBucket bucket = AgingBucket.of(daysOverdue);
            bucketTotals.merge(bucket, owed, BigDecimal::add);
            bucketCounts.merge(bucket, 1, Integer::sum);
            total = total.add(owed);
            if (bucket.isOverdue()) overdueTotal = overdueTotal.add(owed);
            Supplier supplier = purchase.getSupplier();
            bySupplier.computeIfAbsent(supplier == null ? null : supplier.getId(), id -> new SupplierAging(supplier))
                    .add(bucket, owed, due, daysOverdue);
        }
        List<AgingBucketTotalDTO> buckets = new ArrayList<>();
        for (AgingBucket bucket : AgingBucket.values()) {
            buckets.add(new AgingBucketTotalDTO(bucket, bucket.label(), bucketTotals.getOrDefault(bucket, BigDecimal.ZERO),
                    bucketCounts.getOrDefault(bucket, 0)));
        }
        List<SupplierAgingDTO> suppliers = bySupplier.values().stream().map(SupplierAging::toDTO)
                .sorted(Comparator.comparing(SupplierAgingDTO::total).reversed()).toList();
        return new PayablesAgingDTO(reference, buckets, suppliers, total, overdueTotal);
    }

    private static final class SupplierAging {

        private final Long id;
        private final String name;
        private final String taxId;
        private final Map<AgingBucket, BigDecimal> totals = new EnumMap<>(AgingBucket.class);
        private BigDecimal total = BigDecimal.ZERO;
        private BigDecimal overdue = BigDecimal.ZERO;
        private LocalDate oldestDueDate;
        private int maxDaysOverdue;

        private SupplierAging(Supplier supplier) {
            this.id = supplier == null ? null : supplier.getId();
            this.name = supplier == null ? "(sem fornecedor)" : supplier.getName();
            this.taxId = supplier == null ? null : supplier.getTaxId();
        }

        private void add(AgingBucket bucket, BigDecimal amount, LocalDate dueDate, int daysOverdue) {
            totals.merge(bucket, amount, BigDecimal::add);
            total = total.add(amount);
            if (bucket.isOverdue()) overdue = overdue.add(amount);
            if (oldestDueDate == null || dueDate.isBefore(oldestDueDate)) oldestDueDate = dueDate;
            maxDaysOverdue = Math.max(maxDaysOverdue, daysOverdue);
        }

        private BigDecimal at(AgingBucket bucket) {
            return totals.getOrDefault(bucket, BigDecimal.ZERO);
        }

        private SupplierAgingDTO toDTO() {
            return new SupplierAgingDTO(id, name, taxId, at(AgingBucket.CORRENTE), at(AgingBucket.ATE_30),
                    at(AgingBucket.DE_31_A_60), at(AgingBucket.DE_61_A_90), at(AgingBucket.MAIS_DE_90),
                    total, overdue, oldestDueDate, maxDaysOverdue);
        }
    }
}
