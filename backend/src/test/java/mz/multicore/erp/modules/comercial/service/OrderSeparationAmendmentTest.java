package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderLine;
import mz.multicore.erp.modules.comercial.model.Product;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Adjustment sheet: what is still to be picked and what goes back on the shelf after changing the order. */
class OrderSeparationAmendmentTest {

    private final Product leite = product(1L, "Leite");
    private final Product arroz = product(2L, "Arroz");
    private final Product acucar = product(3L, "Açúcar");

    @Test
    void separada_aumentoReducaoRemocaoEArtigoNovo() {
        Order order = order("SEPARATED", line(leite, "10", "10"), line(arroz, "5", "5"), line(acucar, "4", "4"));

        OrderSeparationAmendment amendment = OrderSeparationAmendment.snapshot(order);
        List<OrderLine> replacement = List.of(line(leite, "12", "0"), line(arroz, "3", "0"), line(product(4L, "Sal"), "2", "0"));
        List<OrderSeparationAmendment.Change> changes = amendment.changesFor(replacement);
        amendment.carrySeparated(replacement);

        assertThat(changes).extracting(c -> c.product().getName(), c -> c.toPick().toPlainString(), c -> c.toReturn().toPlainString())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Leite", "2", "0"),
                        org.assertj.core.groups.Tuple.tuple("Arroz", "0", "2"),
                        org.assertj.core.groups.Tuple.tuple("Açúcar", "0", "4"),
                        org.assertj.core.groups.Tuple.tuple("Sal", "2", "0"));
        assertThat(replacement).extracting(l -> l.getSeparatedQuantity().toPlainString())
                .containsExactly("10", "3", "0");
    }

    @Test
    void emSeparacao_semConferencia_comparaComAFolhaImpressa() {
        Order order = order("IN_SEPARATION", line(leite, "10", "0"));

        List<OrderSeparationAmendment.Change> changes = OrderSeparationAmendment.snapshot(order)
                .changesFor(List.of(line(leite, "7", "0")));

        assertThat(changes).singleElement().satisfies(c -> {
            assertThat(c.toPick()).isEqualByComparingTo("0");
            assertThat(c.toReturn()).isEqualByComparingTo("3");
        });
    }

    @Test
    void separacaoParcial_quantidadeEncomendadaIgual_naoGeraAjuste() {
        Order order = order("SEPARATED", line(leite, "10", "6"));

        assertThat(OrderSeparationAmendment.snapshot(order).changesFor(List.of(line(leite, "10", "0")))).isEmpty();
    }

    @Test
    void separacaoParcial_quantidadeMudada_comparaComOQueSaiuDaPrateleira() {
        Order order = order("SEPARATED", line(leite, "10", "6"));

        List<OrderSeparationAmendment.Change> changes = OrderSeparationAmendment.snapshot(order)
                .changesFor(List.of(line(leite, "8", "0")));

        assertThat(changes).singleElement().satisfies(c -> assertThat(c.toPick()).isEqualByComparingTo("2"));
    }

    private static Order order(String status, OrderLine... lines) {
        Order order = new Order();
        order.setStatus(status);
        for (OrderLine line : lines) order.addLine(line);
        return order;
    }

    private static OrderLine line(Product product, String quantity, String separated) {
        OrderLine line = new OrderLine();
        line.setProduct(product);
        line.setQuantity(new BigDecimal(quantity));
        line.setSeparatedQuantity(new BigDecimal(separated));
        return line;
    }

    private static Product product(Long id, String name) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        return product;
    }
}
