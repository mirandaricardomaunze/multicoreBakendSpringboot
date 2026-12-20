package mz.multicore.erp.architecture.events;

import java.time.LocalDate;

/** A completed sale was cancelled: accounting reverses the original entry. */
public record InvoiceCancelledEvent(Long companyId, Long invoiceId, String invoiceNumber, LocalDate date,
        /** Issue date of the cancelled document: the month it belongs to (closed-month check). */
        LocalDate documentDate) {}
