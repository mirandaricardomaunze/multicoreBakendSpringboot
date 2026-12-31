package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.OwnDocumentsGuard;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.Quotation;
import mz.multicore.erp.modules.comercial.model.QuotationStatus;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import mz.multicore.erp.modules.comercial.repository.QuotationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Write commands for orders and quotations for the other modules (custom orders, POS):
 * they save through here, never through the commercial Repository (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Reading: {@link OrderLookup}.
 */
@Service
@Transactional
public class OrderCommandService {

    private final OrderRepository orderRepository;
    private final QuotationRepository quotationRepository;

    public OrderCommandService(OrderRepository orderRepository, QuotationRepository quotationRepository) {
        this.orderRepository = orderRepository;
        this.quotationRepository = quotationRepository;
    }

    public Order saveOrder(Order order) {
        return orderRepository.save(order);
    }

    /**
     * Marks as converted the company's open quotation that gave rise to the POS sale {@code invoice}.
     * Returns the converted quotation, or empty if it does not exist, the current user may not see it or it is no longer
     * open (nothing is saved).
     */
    public Optional<Quotation> markQuotationConvertedByPos(Long quotationId, Long companyId, Invoice invoice) {
        return quotationRepository.findByIdAndCompanyId(quotationId, companyId)
                .filter(quotation -> OwnDocumentsGuard.scope().includes(quotation.getCreatedBy()))
                .filter(quotation -> quotation.getStatus().isOpen())
                .map(quotation -> {
                    quotation.setStatus(QuotationStatus.CONVERTED);
                    quotation.setInvoiceId(invoice.getId());
                    quotation.setInvoiceNumber(invoice.getInvoiceNumber());
                    if (quotation.getDecidedAt() == null) {
                        quotation.setDecidedAt(LocalDateTime.now());
                        quotation.setDecidedBy(invoice.getCreatedBy());
                    }
                    quotationRepository.save(quotation);
                    return quotation;
                });
    }
}
