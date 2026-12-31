package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderOrigin;
import mz.multicore.erp.modules.comercial.model.OrderStatus;
import mz.multicore.erp.modules.comercial.model.Quotation;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import mz.multicore.erp.modules.comercial.repository.QuotationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Read port for orders and the documents around them (quotations and delivery guides) for the
 * other modules (docs/MODULE_DECOUPLING_SPEC.md §2, granularity: closest aggregate). The returned entities
 * serve only for JPA relations and rendering inside the backend and never leave to a Controller.
 */
@Service
@Transactional(readOnly = true)
public class OrderLookup {

    static final String ORDER_NOT_FOUND = "Encomenda não encontrada.";

    private final OrderRepository orderRepository;
    private final QuotationRepository quotationRepository;
    private final DeliveryGuideRepository deliveryGuideRepository;

    public OrderLookup(OrderRepository orderRepository, QuotationRepository quotationRepository,
                       DeliveryGuideRepository deliveryGuideRepository) {
        this.orderRepository = orderRepository;
        this.quotationRepository = quotationRepository;
        this.deliveryGuideRepository = deliveryGuideRepository;
    }

    // ---- Encomendas ----

    /** Order by id; {@code BusinessRuleException("Encomenda não encontrada.")} if it does not exist. */
    public Order requireOrder(Long id) {
        return findOrder(id).orElseThrow(() -> new BusinessRuleException(ORDER_NOT_FOUND));
    }

    /** Order of the active company that the current user may see; any other answers as if it did not exist. */
    public Order requireVisibleOrder(Long id) {
        return VisibleDocuments.require(findOrder(id), Order::getCompany);
    }

    public Optional<Order> findOrder(Long id) {
        return id == null ? Optional.empty() : orderRepository.findById(id);
    }

    /** Order by id, only if it belongs to the given company. */
    public Optional<Order> findOrderForCompany(Long id, Long companyId) {
        return findOrder(id).filter(o -> o.getCompany() != null && o.getCompany().getId() != null
                && o.getCompany().getId().equals(companyId));
    }

    public List<Order> listOrdersForCompany(Long companyId) {
        return orderRepository.findByCompanyId(companyId);
    }

    /** First company order linked to the given invoice. */
    public Optional<Order> findOrderByInvoice(Long companyId, Long invoiceId) {
        return orderRepository.findFirstByCompanyIdAndInvoiceId(companyId, invoiceId);
    }

    /**
     * Company orders from the given origin, created before {@code createdBefore} and still cancellable (before
     * guide, transfer or invoice) - basis of the online store's automatic cancellation (LOJA_ONLINE_SPEC §3.4).
     */
    public List<Order> listCancellableByOriginCreatedBefore(Long companyId, OrderOrigin origin,
                                                            LocalDateTime createdBefore) {
        List<String> cancellable = Arrays.stream(OrderStatus.values())
                .filter(status -> OrderStatus.isCancellable(status.name()))
                .map(Enum::name)
                .toList();
        return orderRepository.findByCompanyIdAndOriginAndStatusInAndCreatedAtBefore(companyId, origin, cancellable,
                createdBefore);
    }

    /**
     * Company orders from the given origin still to be invoiced and not cancelled, most recent to
     * oldest - basis of the bell alert for online store orders (LOJA_ONLINE_SPEC §3.5).
     */
    public List<Order> listUnbilledByOrigin(Long companyId, OrderOrigin origin) {
        List<String> done = Arrays.stream(OrderStatus.values())
                .filter(status -> OrderStatus.isBilled(status.name()) || status == OrderStatus.CANCELLED)
                .map(Enum::name)
                .toList();
        return orderRepository.findByCompanyIdAndOriginAndStatusNotInAndInvoiceIdIsNullOrderByCreatedAtDesc(companyId,
                origin, done);
    }

    // ---- Cotações ----

    /** Company quotations, most recent to oldest. */
    public List<Quotation> listQuotationsForCompany(Long companyId) {
        return quotationRepository.findByCompanyIdOrderByQuotationDateDesc(companyId);
    }

    public Optional<Quotation> findQuotationForCompany(Long id, Long companyId) {
        return quotationRepository.findByIdAndCompanyId(id, companyId);
    }

    /** Company quotation with its lines already loaded (printing, POS prices). */
    public Optional<Quotation> findQuotationWithLines(Long id, Long companyId) {
        return quotationRepository.findByIdWithLinesAndCompanyId(id, companyId);
    }

    /** Quotation of the active company, with its lines, that the current user may see; any other answers as missing. */
    public Quotation requireVisibleQuotation(Long id) {
        return VisibleDocuments.require(
                findQuotationWithLines(id, CurrentUserContext.getCurrentCompanyId()), Quotation::getCompany);
    }

    // ---- Guias de entrega ----

    public List<DeliveryGuide> listDeliveryGuidesForCompany(Long companyId) {
        return deliveryGuideRepository.findByCompanyId(companyId);
    }

    /** Company delivery guide with its lines already loaded (printing, fleet manifests). */
    public Optional<DeliveryGuide> findDeliveryGuideWithLines(Long id, Long companyId) {
        return deliveryGuideRepository.findByIdWithLinesAndCompanyId(id, companyId);
    }
}
