package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.modules.pos.dto.POSCheckoutRequest;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A sale made without connection is dated when it was sold at the till (decision 2026-12-03). */
class PosSaleMomentTest {

    @Test
    void contingencySale_takesTheMomentInItsReference() {
        assertEquals(LocalDateTime.of(2026, 9, 17, 19, 20, 0), PosSaleMoment.of(request("CONT-20260917-192000-A1B2")));
    }

    @Test
    void normalSale_brokenReference_orFutureStamp_happenNow() {
        assertEquals(LocalDate.now(), PosSaleMoment.dayOf(request(null)));
        assertEquals(LocalDate.now(), PosSaleMoment.dayOf(request("CONT-xx-yy")));
        assertEquals(LocalDate.now(), PosSaleMoment.dayOf(request("CONT-29991231-235959-ZZZZ")), "relógio avariado: hoje");
    }

    private static POSCheckoutRequest request(String reference) {
        return new POSCheckoutRequest("ana", 1L, null, "Cliente", 1L, null, List.of(), null, reference, null, null);
    }
}
