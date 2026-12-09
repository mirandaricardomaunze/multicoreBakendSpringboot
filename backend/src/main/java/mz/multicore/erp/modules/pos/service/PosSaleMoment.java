package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.modules.pos.dto.POSCheckoutRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * When the sale happened at the till. A sale made without connection carries its contingency reference
 * ({@code CONT-yyyyMMdd-HHmmss-XXXX}, written by the desktop when it sold): the invoice takes that date and the
 * prices and promotions valid then (decision 2026-12-03), so the contingency slip and the invoice agree.
 * Any other sale happens now.
 */
final class PosSaleMoment {

    private static final DateTimeFormatter REFERENCE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private PosSaleMoment() {
    }

    static LocalDateTime of(POSCheckoutRequest request) {
        String reference = request.contingencyReference();
        if (reference != null && reference.startsWith("CONT-") && reference.length() >= 20) {
            try {
                LocalDateTime soldAt = LocalDateTime.parse(reference.substring(5, 20), REFERENCE);
                if (!soldAt.isAfter(LocalDateTime.now())) return soldAt; // a future stamp is a broken clock: use now
            } catch (DateTimeParseException ignored) {
                // not a reference written by the desktop: the sale happens now
            }
        }
        return LocalDateTime.now();
    }

    static LocalDate dayOf(POSCheckoutRequest request) {
        return of(request).toLocalDate();
    }
}
