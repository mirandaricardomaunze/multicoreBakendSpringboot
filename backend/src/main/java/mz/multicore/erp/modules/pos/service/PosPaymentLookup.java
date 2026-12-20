package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.pos.model.MobilePaymentTransaction;
import mz.multicore.erp.modules.pos.model.PaymentEntry;
import mz.multicore.erp.modules.pos.model.StoreVoucher;
import mz.multicore.erp.modules.pos.repository.MobilePaymentRepository;
import mz.multicore.erp.modules.pos.repository.PaymentEntryRepository;
import mz.multicore.erp.modules.pos.repository.StoreVoucherRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Read port for POS sale payments for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2):
 * payment lines and, as they belong to the closest aggregate, store vouchers and mobile payments.
 * Checkout, returns and mobile charges go through the POS services. The returned entities are for
 * use inside the backend only.
 */
@Service
@Transactional(readOnly = true)
public class PosPaymentLookup {

    private final PaymentEntryRepository paymentEntryRepository;
    private final StoreVoucherRepository storeVoucherRepository;
    private final MobilePaymentRepository mobilePaymentRepository;

    public PosPaymentLookup(PaymentEntryRepository paymentEntryRepository,
                            StoreVoucherRepository storeVoucherRepository,
                            MobilePaymentRepository mobilePaymentRepository) {
        this.paymentEntryRepository = paymentEntryRepository;
        this.storeVoucherRepository = storeVoucherRepository;
        this.mobilePaymentRepository = mobilePaymentRepository;
    }

    /** Pagamentos de uma factura, por ordem cronológica. */
    public List<PaymentEntry> listForInvoice(Long invoiceId) {
        if (invoiceId == null) {
            return List.of();
        }
        return paymentEntryRepository.findByInvoiceIdOrderByPaidAtAsc(invoiceId);
    }

    /** Company invoice payments made in the interval [from, to]. */
    public List<PaymentEntry> listPaidForCompanyBetween(Long companyId, LocalDateTime from, LocalDateTime to) {
        return paymentEntryRepository.findByInvoiceCompanyIdAndPaidAtBetween(companyId, from, to);
    }

    /** Store voucher by id; "Vale de compras não encontrado." if it does not exist. */
    public StoreVoucher requireVoucher(Long voucherId) {
        Optional<StoreVoucher> voucher = voucherId == null ? Optional.empty() : storeVoucherRepository.findById(voucherId);
        return voucher.orElseThrow(() -> new BusinessRuleException("Vale de compras não encontrado."));
    }

    /** Store voucher by code (no company filter: the caller validates the tenant). */
    public Optional<StoreVoucher> findVoucherByCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return storeVoucherRepository.findByCode(code);
    }

    /** Company mobile payment transaction by the operator's transaction id. */
    public Optional<MobilePaymentTransaction> findMobilePaymentForCompany(String transactionId, Long companyId) {
        if (transactionId == null) {
            return Optional.empty();
        }
        return mobilePaymentRepository.findByTransactionIdAndCompanyId(transactionId, companyId);
    }
}
