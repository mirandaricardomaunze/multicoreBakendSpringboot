package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.TableFilter;
import mz.multicore.erp.gui.components.UIHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;

import static org.assertj.core.api.Assertions.assertThat;

/** What disappeared at the smallest window (1024 x 700): the sale button, accounting totals and the last filters. */
class SmallWindowLayoutTest {

    @Test
    @DisplayName("POS: the sale button keeps its full size, on a row of its own when the cart is narrow")
    void saleButtonNeverDisappears() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel row = PosActionRowLayout.panel();
            JPanel actions = new JPanel();
            actions.setPreferredSize(new Dimension(480, 38));
            JButton sale = new JButton("Finalizar Venda");
            sale.setPreferredSize(new Dimension(190, 38));
            row.add(actions);
            row.add(sale);

            row.setSize(900, 38);
            row.doLayout();
            assertThat(sale.getY()).isZero();
            assertThat(sale.getWidth()).isGreaterThanOrEqualTo(190);
            assertThat(row.getPreferredSize().height).isEqualTo(38);

            row.setSize(490, 84);
            assertThat(row.getPreferredSize().height).isEqualTo(84);
            row.doLayout();
            assertThat(sale.getY()).isGreaterThanOrEqualTo(38);
            assertThat(sale.getWidth()).isEqualTo(490);
            assertThat(sale.getHeight()).isEqualTo(38);
        });
    }

    @Test
    @DisplayName("A total under the table gets the whole width of the card, not half of it")
    void footerTotalUsesTheWholeWidth() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel pager = new JPanel();
            pager.setPreferredSize(new Dimension(300, 40));
            UIHelper.PaginationSouthComposite footer = new UIHelper.PaginationSouthComposite(pager);
            JLabel total = new JLabel("Débitos: 168.825.631,64 MT · Créditos: 23.615,24 MT · Saldo final: 168.802.016,40 MT");
            footer.setExtraFooter(total);
            int width = total.getPreferredSize().width + 10;
            footer.setSize(width, 60);
            footer.doLayout();
            assertThat(total.getX()).isZero();
            assertThat(total.getWidth()).isEqualTo(total.getPreferredSize().width);
            assertThat(pager.getWidth()).isEqualTo(width);
        });
    }

    @Test
    @DisplayName("Filters beside an icon button shrink to the free width instead of going under it")
    void filtersShrinkBesideTheButton() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextField search = TableFilter.searchField("Pesquisar por documento, cliente ou NUIT…");
            JPanel filters = TableFilter.bar(search, TableFilter.label("Estado:"), TableFilter.combo("Todos os estados de pagamento"),
                    TableFilter.label("Período:"), TableFilter.combo("Todo o período disponível"));
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.add(filters, BorderLayout.CENTER);
            JButton peek = new JButton();
            peek.setPreferredSize(new Dimension(38, 38));
            row.add(peek, BorderLayout.EAST);
            row.setSize(520, 38);
            row.doLayout();
            filters.doLayout();
            Container last = (Container) filters.getComponent(filters.getComponentCount() - 1);
            assertThat(filters.getX() + last.getX() + last.getWidth()).isLessThanOrEqualTo(peek.getX());
            assertThat(last.getWidth()).isGreaterThanOrEqualTo(90);
        });
    }
}
