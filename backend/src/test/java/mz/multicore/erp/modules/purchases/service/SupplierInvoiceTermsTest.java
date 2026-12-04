package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.purchases.dto.SupplierInvoiceInput;
import mz.multicore.erp.modules.purchases.model.Purchase;
import mz.multicore.erp.modules.purchases.model.Supplier;
import mz.multicore.erp.modules.purchases.repository.PurchaseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Supplier invoice on a purchase (decision 2026-12-04): due date = invoice date + supplier term; no duplicates. */
class SupplierInvoiceTermsTest {

    private final PurchaseRepository purchases = mock(PurchaseRepository.class);
    private final LocalDate today = LocalDate.of(2026, 12, 4);

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void dueDateDefaultsToInvoiceDatePlusSupplierTerm() {
        Purchase purchase = purchase(45);
        SupplierInvoiceTerms.apply(purchases, purchase, new SupplierInvoiceInput(" FT 2026/77 ", today.minusDays(10), null));
        assertEquals("FT 2026/77", purchase.getSupplierInvoiceNumber());
        assertEquals(today.minusDays(10), purchase.getSupplierInvoiceDate());
        assertEquals(today.plusDays(35), purchase.getDueDate());
    }

    @Test
    void nothingGiven_invoiceIsTodayAndDueAfterTheTerm() {
        Purchase purchase = purchase(30);
        SupplierInvoiceTerms.apply(purchases, purchase, null);
        assertNull(purchase.getSupplierInvoiceNumber());
        assertEquals(today.plusDays(30), purchase.getDueDate());
    }

    @Test
    void writtenDueDateWins_butNotBeforeTheInvoice() {
        Purchase purchase = purchase(30);
        SupplierInvoiceTerms.apply(purchases, purchase, new SupplierInvoiceInput(null, today, today.plusDays(7)));
        assertEquals(today.plusDays(7), purchase.getDueDate());
        assertThrows(BusinessRuleException.class, () -> SupplierInvoiceTerms.apply(purchases, purchase(30),
                new SupplierInvoiceInput(null, today, today.minusDays(1))));
    }

    @Test
    void futureInvoiceDateAndRepeatedNumberAreRefused() {
        assertThrows(BusinessRuleException.class, () -> SupplierInvoiceTerms.apply(purchases, purchase(30),
                new SupplierInvoiceInput("A1", today.plusDays(1), null)));
        when(purchases.existsBySupplierIdAndSupplierInvoiceNumberIgnoreCaseAndStatusNot(5L, "A1", "CANCELLED")).thenReturn(true);
        BusinessRuleException error = assertThrows(BusinessRuleException.class, () -> SupplierInvoiceTerms.apply(purchases,
                purchase(30), new SupplierInvoiceInput("A1", today, null)));
        assertTrue(error.getMessage().contains("já está registada"));
    }

    @Test
    void agingUsesDueDateBuckets() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(1L);
        Purchase current = purchase(30);
        current.setDueDate(today.plusDays(5));
        current.setTotalAmount(new BigDecimal("1000.00"));
        Purchase late = purchase(30);
        late.setDueDate(today.minusDays(40));
        late.setTotalAmount(new BigDecimal("500.00"));
        when(purchases.findByCompanyId(1L)).thenReturn(List.of(current, late));

        var aging = new PayablesAgingService(purchases).getAging(today);

        assertEquals(0, new BigDecimal("1500.00").compareTo(aging.total()));
        assertEquals(0, new BigDecimal("500.00").compareTo(aging.overdueTotal()));
        assertEquals(0, new BigDecimal("500.00").compareTo(aging.suppliers().get(0).de31a60()));
        assertEquals(40, aging.suppliers().get(0).maxDaysOverdue());
    }

    private Purchase purchase(int termDays) {
        Company company = new Company();
        company.setId(1L);
        Supplier supplier = new Supplier();
        supplier.setId(5L);
        supplier.setName("Fornecedor A");
        supplier.setPaymentTermDays(termDays);
        Purchase purchase = new Purchase();
        purchase.setCompany(company);
        purchase.setSupplier(supplier);
        purchase.setPurchaseDate(today.atTime(10, 0));
        purchase.setStatus("COMPLETED");
        return purchase;
    }
}
