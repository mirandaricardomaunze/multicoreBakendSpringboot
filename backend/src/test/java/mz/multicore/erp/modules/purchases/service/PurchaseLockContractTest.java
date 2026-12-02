package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.modules.purchases.repository.PurchaseRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Lock;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Supplier payments, returns and refunds lock the purchase row, so concurrent ones cannot overpay or over-return. */
class PurchaseLockContractTest {

    @Test
    void lockQueryIsPessimisticWrite() throws NoSuchMethodException {
        Lock lock = PurchaseRepository.class.getMethod("lockByIdAndCompanyId", Long.class, Long.class).getAnnotation(Lock.class);
        assertNotNull(lock);
        assertEquals(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE, lock.value());
    }

    @Test
    void paymentReturnAndRefundLoadThePurchaseLocked() throws Exception {
        for (String service : new String[]{"SupplierPaymentService", "SupplierReturnService", "SupplierRefundService"}) {
            String source = Files.readString(sourceDir().resolve(service + ".java"));
            assertTrue(source.contains("purchaseRepository.lockByIdAndCompanyId("), service + " tem de bloquear a compra.");
            assertFalse(source.contains("purchaseRepository.findById("), service + " não pode ler a compra sem trinco.");
        }
    }

    private static Path sourceDir() {
        Path relative = Path.of("src/main/java/mz/multicore/erp/modules/purchases/service");
        return Files.exists(relative) ? relative : Path.of("backend").resolve(relative);
    }
}
