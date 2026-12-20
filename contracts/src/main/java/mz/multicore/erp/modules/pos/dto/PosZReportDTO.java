package mz.multicore.erp.modules.pos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Cash closing (Z) data: drawer reconciliation and breakdown by payment method.
 * {@code countedCash} and {@code difference} are null while the session is open (preview).
 * {@code counterReceipts}: cash from receipts issued at the counter during the session (deposit, returnable packaging, debts).
 */
public record PosZReportDTO(
        Long sessionId,
        String operator,
        String currentOperator,
        LocalDateTime openDate,
        LocalDateTime closeDate,
        String status,
        BigDecimal openingBalance,
        BigDecimal cashSales,
        BigDecimal cardSales,
        BigDecimal mpesaSales,
        BigDecimal chequeSales,
        BigDecimal creditSales,
        BigDecimal totalSales,
        BigDecimal suprimentos,
        BigDecimal sangrias,
        BigDecimal refunds,
        BigDecimal expectedCash,
        BigDecimal countedCash,
        BigDecimal difference,
        int saleCount,
        int refundsCount,
        String closingNotes,
        String cashBreakdownJson,
        List<ShiftReconciliationDTO> shiftReconciliations,
        BigDecimal counterReceipts
) {
    public PosZReportDTO {
        if (shiftReconciliations == null) {
            shiftReconciliations = Collections.emptyList();
        }
        if (counterReceipts == null) {
            counterReceipts = BigDecimal.ZERO;
        }
    }

    /** Constructor for compatibility with versions without counter receipts. */
    public PosZReportDTO(Long sessionId, String operator, String currentOperator, LocalDateTime openDate,
                         LocalDateTime closeDate, String status, BigDecimal openingBalance, BigDecimal cashSales,
                         BigDecimal cardSales, BigDecimal mpesaSales, BigDecimal chequeSales, BigDecimal creditSales,
                         BigDecimal totalSales, BigDecimal suprimentos, BigDecimal sangrias, BigDecimal refunds,
                         BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference, int saleCount,
                         int refundsCount, String closingNotes, String cashBreakdownJson,
                         List<ShiftReconciliationDTO> shiftReconciliations) {
        this(sessionId, operator, currentOperator, openDate, closeDate, status, openingBalance, cashSales, cardSales,
                mpesaSales, chequeSales, creditSales, totalSales, suprimentos, sangrias, refunds, expectedCash,
                countedCash, difference, saleCount, refundsCount, closingNotes, cashBreakdownJson,
                shiftReconciliations, BigDecimal.ZERO);
    }

    /** Constructor for compatibility with versions that had no currentOperator or shiftReconciliations. */
    public PosZReportDTO(
            Long sessionId,
            String operator,
            LocalDateTime openDate,
            LocalDateTime closeDate,
            String status,
            BigDecimal openingBalance,
            BigDecimal cashSales,
            BigDecimal cardSales,
            BigDecimal mpesaSales,
            BigDecimal chequeSales,
            BigDecimal creditSales,
            BigDecimal totalSales,
            BigDecimal suprimentos,
            BigDecimal sangrias,
            BigDecimal refunds,
            BigDecimal expectedCash,
            BigDecimal countedCash,
            BigDecimal difference,
            int saleCount,
            int refundsCount,
            String closingNotes,
            String cashBreakdownJson
    ) {
        this(
                sessionId,
                operator,
                null,
                openDate,
                closeDate,
                status,
                openingBalance,
                cashSales,
                cardSales,
                mpesaSales,
                chequeSales,
                creditSales,
                totalSales,
                suprimentos,
                sangrias,
                refunds,
                expectedCash,
                countedCash,
                difference,
                saleCount,
                refundsCount,
                closingNotes,
                cashBreakdownJson,
                Collections.emptyList(),
                BigDecimal.ZERO
        );
    }

    /** Constructor for compatibility with versions that had no closingNotes and cashBreakdownJson. */
    public PosZReportDTO(
            Long sessionId,
            String operator,
            LocalDateTime openDate,
            LocalDateTime closeDate,
            String status,
            BigDecimal openingBalance,
            BigDecimal cashSales,
            BigDecimal cardSales,
            BigDecimal mpesaSales,
            BigDecimal chequeSales,
            BigDecimal creditSales,
            BigDecimal totalSales,
            BigDecimal suprimentos,
            BigDecimal sangrias,
            BigDecimal refunds,
            BigDecimal expectedCash,
            BigDecimal countedCash,
            BigDecimal difference,
            int saleCount,
            int refundsCount
    ) {
        this(
                sessionId,
                operator,
                openDate,
                closeDate,
                status,
                openingBalance,
                cashSales,
                cardSales,
                mpesaSales,
                chequeSales,
                creditSales,
                totalSales,
                suprimentos,
                sangrias,
                refunds,
                expectedCash,
                countedCash,
                difference,
                saleCount,
                refundsCount,
                null,
                null
        );
    }

    /** Compatibility constructor for legacy code that omitted the breakdown by payment method. */
    public PosZReportDTO(
            Long sessionId,
            String operator,
            LocalDateTime openDate,
            LocalDateTime closeDate,
            String status,
            BigDecimal openingBalance,
            BigDecimal cashSales,
            BigDecimal suprimentos,
            BigDecimal sangrias,
            BigDecimal refunds,
            BigDecimal expectedCash,
            BigDecimal countedCash,
            BigDecimal difference,
            int saleCount
    ) {
        this(
                sessionId,
                operator,
                openDate,
                closeDate,
                status,
                openingBalance,
                cashSales,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                cashSales != null ? cashSales : BigDecimal.ZERO,
                suprimentos,
                sangrias,
                refunds,
                expectedCash,
                countedCash,
                difference,
                saleCount,
                0,
                null,
                null
        );
    }
}
