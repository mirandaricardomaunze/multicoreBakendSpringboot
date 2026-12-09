package mz.multicore.erp.modules.hr.service;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * HRService is the transaction boundary of the HR module. A public method without @Transactional lets
 * each step commit on its own: paying a payslip once marked it PAID even when the payout or the ledger
 * entry failed afterwards.
 */
class HRServiceTransactionBoundaryTest {

    @Test
    void everyPublicMethodDeclaresItsTransaction() {
        List<String> missing = Arrays.stream(HRService.class.getDeclaredMethods())
                .filter(m -> Modifier.isPublic(m.getModifiers()) && !m.isSynthetic())
                .filter(m -> !m.isAnnotationPresent(Transactional.class))
                .map(HRServiceTransactionBoundaryTest::signature)
                .sorted()
                .toList();
        assertTrue(missing.isEmpty(), "Métodos públicos do HRService sem @Transactional: " + missing);
    }

    @Test
    void payingAPayslipWithAChosenAccountIsTransactional() throws NoSuchMethodException {
        Method pay = HRService.class.getMethod("markPayslipPaid", Long.class, Long.class);
        Transactional tx = pay.getAnnotation(Transactional.class);
        assertNotNull(tx, "markPayslipPaid(id, conta) tem de correr numa transacção.");
        assertFalse(tx.readOnly());
    }

    private static String signature(Method m) {
        return m.getName() + Arrays.toString(m.getParameterTypes());
    }
}
