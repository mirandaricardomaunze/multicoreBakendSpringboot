package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.purchases.dto.CreatePurchaseOrderLineRequest;
import mz.multicore.erp.modules.purchases.model.PurchaseOrder;
import mz.multicore.erp.modules.purchases.model.PurchaseOrderLine;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Regras puras para substituir as linhas de uma encomenda a fornecedor, mesmo com recepção parcial. Sem IO.
 *
 * <p>As linhas são alteradas no lugar e não recriadas: as discrepâncias de recepção apontam para elas.
 * Uma linha com mercadoria recebida mantém preço, IVA e lote (o stock e a dívida ao fornecedor já
 * foram lançados com esses valores), não desce abaixo do recebido e não pode ser removida.
 */
final class PurchaseOrderLineAmendment {

    /** Uma linha pedida já com o artigo resolvido e o IVA final. */
    record Requested(CreatePurchaseOrderLineRequest request, Product product, BigDecimal taxRate) {}

    private PurchaseOrderLineAmendment() {
    }

    static void apply(PurchaseOrder order, List<Requested> requested) {
        List<PurchaseOrderLine> unmatched = new ArrayList<>(order.getLines());
        for (Requested wanted : requested) {
            PurchaseOrderLine line = takeMatch(unmatched, wanted.product().getId());
            if (line == null) {
                line = new PurchaseOrderLine();
                line.setReceivedQuantity(BigDecimal.ZERO);
                fill(line, wanted);
                order.addLine(line);
            } else if (received(line).signum() > 0) {
                amendReceivedLine(line, wanted);
            } else {
                fill(line, wanted);
            }
        }
        for (PurchaseOrderLine leftover : unmatched) {
            if (received(leftover).signum() > 0) {
                throw new BusinessRuleException("O artigo " + leftover.getProduct().getName() + " já foi recebido ("
                        + DisplayNumbers.qty(received(leftover)) + ") e não pode ser removido da encomenda.");
            }
            order.getLines().remove(leftover);
        }
        if (order.getLines().isEmpty()) {
            throw new BusinessRuleException("A encomenda precisa de pelo menos uma linha.");
        }
    }

    /** Prefere a linha do mesmo artigo que já tem recepção, para nunca a deixar órfã. */
    private static PurchaseOrderLine takeMatch(List<PurchaseOrderLine> unmatched, Long productId) {
        PurchaseOrderLine fallback = null;
        for (Iterator<PurchaseOrderLine> it = unmatched.iterator(); it.hasNext(); ) {
            PurchaseOrderLine candidate = it.next();
            if (!Objects.equals(candidate.getProduct().getId(), productId)) continue;
            if (received(candidate).signum() > 0) {
                it.remove();
                return candidate;
            }
            if (fallback == null) fallback = candidate;
        }
        if (fallback != null) unmatched.remove(fallback);
        return fallback;
    }

    private static void amendReceivedLine(PurchaseOrderLine line, Requested wanted) {
        CreatePurchaseOrderLineRequest request = wanted.request();
        String name = line.getProduct().getName();
        if (request.quantity().compareTo(received(line)) < 0) {
            throw new BusinessRuleException("A quantidade de " + name + " não pode ficar abaixo do que já foi recebido ("
                    + DisplayNumbers.qty(received(line)) + ").");
        }
        // IVA vazio no pedido = "não mexer": o editor não reenvia a taxa acordada com o fornecedor.
        boolean taxChanged = request.taxRate() != null && request.taxRate().compareTo(line.getTaxRate()) != 0;
        if (request.unitPrice().compareTo(line.getUnitPrice()) != 0 || taxChanged) {
            throw new BusinessRuleException("O preço e o IVA de " + name + " não podem mudar: parte já foi recebida e "
                    + "lançada no stock e na conta do fornecedor. Altere só a quantidade.");
        }
        line.setQuantity(request.quantity());
    }

    private static void fill(PurchaseOrderLine line, Requested wanted) {
        CreatePurchaseOrderLineRequest request = wanted.request();
        line.setProduct(wanted.product());
        line.setQuantity(request.quantity());
        line.setUnitPrice(request.unitPrice());
        line.setTaxRate(wanted.taxRate());
        line.setBatchNumber(request.batchNumber());
        line.setExpirationDate(request.expirationDate());
        line.setSerialNumber(request.serialNumber());
    }

    /** Depois de alterar uma encomenda já com recepção: fecha-a se o que ficou encomendado já entrou todo. */
    static void recomputeReceiptStatus(PurchaseOrder order) {
        boolean allReceived = order.getLines().stream().allMatch(line -> received(line).compareTo(line.getQuantity()) >= 0);
        order.setStatus(allReceived ? PurchaseOrder.RECEIVED : PurchaseOrder.PARTIALLY_RECEIVED);
        if (allReceived) order.setReceivedAt(LocalDateTime.now());
    }

    static BigDecimal received(PurchaseOrderLine line) {
        return line.getReceivedQuantity() == null ? BigDecimal.ZERO : line.getReceivedQuantity();
    }
}
