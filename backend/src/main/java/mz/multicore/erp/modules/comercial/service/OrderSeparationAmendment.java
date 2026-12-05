package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderLine;
import mz.multicore.erp.modules.comercial.model.OrderStatus;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.inventory.model.Warehouse;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Regras puras da alteração de uma encomenda que já está em separação ou separada. Sem IO.
 *
 * <p>O que conta como "já está com o armazém" depende do estado: numa encomenda separada é a quantidade
 * conferida; numa encomenda em separação ainda não há conferência, por isso o armazém está a trabalhar
 * com a folha impressa — a quantidade encomendada. A diferença para as linhas novas, artigo a artigo,
 * é o que falta ir buscar ({@code toPick}) ou o que tem de voltar à prateleira ({@code toReturn}).
 */
final class OrderSeparationAmendment {

    record Change(Product product, BigDecimal toPick, BigDecimal toReturn) {}

    private final Map<Long, BigDecimal> orderedByProduct;
    private final Map<Long, BigDecimal> baselineByProduct;
    private final Map<Long, BigDecimal> separatedByProduct;
    private final Map<Long, Product> products;

    private OrderSeparationAmendment(Map<Long, BigDecimal> orderedByProduct,
                                     Map<Long, BigDecimal> baselineByProduct,
                                     Map<Long, BigDecimal> separatedByProduct,
                                     Map<Long, Product> products) {
        this.orderedByProduct = orderedByProduct;
        this.baselineByProduct = baselineByProduct;
        this.separatedByProduct = separatedByProduct;
        this.products = products;
    }

    /** Fotografia das linhas antes de serem substituídas. O armazém de uma separação em curso não muda. */
    static OrderSeparationAmendment snapshot(Order order, Warehouse target) {
        if (!target.getId().equals(order.getWarehouse().getId())) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " já está a ser separada no armazém "
                    + order.getWarehouse().getName() + ": o armazém não pode ser trocado. Cancele e crie uma nova encomenda.");
        }
        return snapshot(order);
    }

    static OrderSeparationAmendment snapshot(Order order) {
        boolean separated = OrderStatus.is(order.getStatus(), OrderStatus.SEPARATED);
        Map<Long, BigDecimal> ordered = new HashMap<>();
        Map<Long, BigDecimal> baseline = new LinkedHashMap<>();
        Map<Long, BigDecimal> picked = new HashMap<>();
        Map<Long, Product> products = new LinkedHashMap<>();
        for (OrderLine line : order.getLines()) {
            Long productId = line.getProduct().getId();
            BigDecimal separatedQty = nz(line.getSeparatedQuantity());
            ordered.merge(productId, nz(line.getQuantity()), BigDecimal::add);
            baseline.merge(productId, separated ? separatedQty : nz(line.getQuantity()), BigDecimal::add);
            picked.merge(productId, separatedQty, BigDecimal::add);
            products.putIfAbsent(productId, line.getProduct());
        }
        return new OrderSeparationAmendment(ordered, baseline, picked, products);
    }

    /**
     * Diferença por artigo, pela ordem das linhas antigas e depois das novas. Só conta o artigo cuja
     * quantidade encomendada mudou: a falta de uma separação parcial já conferida não volta ao armazém
     * só porque se corrigiram as observações.
     */
    List<Change> changesFor(List<OrderLine> replacement) {
        Map<Long, BigDecimal> requested = new LinkedHashMap<>();
        Map<Long, Product> all = new LinkedHashMap<>(products);
        for (OrderLine line : replacement) {
            Long productId = line.getProduct().getId();
            requested.merge(productId, nz(line.getQuantity()), BigDecimal::add);
            all.putIfAbsent(productId, line.getProduct());
        }
        List<Change> changes = new ArrayList<>();
        for (var entry : all.entrySet()) {
            BigDecimal wanted = requested.getOrDefault(entry.getKey(), BigDecimal.ZERO);
            if (wanted.compareTo(orderedByProduct.getOrDefault(entry.getKey(), BigDecimal.ZERO)) == 0) continue;
            BigDecimal delta = wanted.subtract(baselineByProduct.getOrDefault(entry.getKey(), BigDecimal.ZERO));
            if (delta.signum() > 0) {
                changes.add(new Change(entry.getValue(), delta, BigDecimal.ZERO));
            } else if (delta.signum() < 0) {
                changes.add(new Change(entry.getValue(), BigDecimal.ZERO, delta.negate()));
            }
        }
        return changes;
    }

    /**
     * Calcula a diferença, passa o já conferido para as linhas novas e, havendo trabalho novo para o
     * armazém (separar o que falta, devolver o que sobra), põe a encomenda outra vez em separação.
     */
    List<Change> applyTo(Order order, List<OrderLine> replacement) {
        List<Change> changes = changesFor(replacement);
        carrySeparated(replacement);
        if (!changes.isEmpty()) order.setStatus(OrderStatus.IN_SEPARATION.name());
        return changes;
    }

    /**
     * O que já foi conferido continua conferido nas linhas novas do mesmo artigo, até à quantidade
     * de cada linha. A conferência seguinte volta a dizer quanto saiu de cada uma.
     */
    void carrySeparated(List<OrderLine> replacement) {
        Map<Long, BigDecimal> remaining = new HashMap<>(separatedByProduct);
        for (OrderLine line : replacement) {
            Long productId = line.getProduct().getId();
            BigDecimal available = remaining.getOrDefault(productId, BigDecimal.ZERO);
            BigDecimal carried = available.min(nz(line.getQuantity())).max(BigDecimal.ZERO);
            line.setSeparatedQuantity(carried);
            remaining.put(productId, available.subtract(carried));
        }
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
