package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.math.BigDecimal;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** DA-14: the Painel's shares are a bar, where a 0,8% share stays visible and readable. */
class ShareBarChartTest {

    private static ShareBarChart chart(String... values) {
        ShareBarChart chart = new ShareBarChart("Vendas por Canal");
        chart.setData(new String[]{"Balcão POS", "Faturas Comerciais"},
                Arrays.stream(values).map(BigDecimal::new).toArray(BigDecimal[]::new),
                new Color[]{Color.GREEN, Color.BLUE});
        return chart;
    }

    @Test
    void pequenaFatiaFicaVisivelEASomaECerta() {
        ShareBarChart chart = chart("1285682.98", "168797088.68");
        int[] widths = chart.segmentWidths(600);
        assertThat(widths[0]).isGreaterThanOrEqualTo(ShareBarChart.MIN_SEGMENT);
        assertThat(widths[0] + widths[1]).isEqualTo(600);
    }

    @Test
    void percentagemEmFormatoMocambicano() {
        ShareBarChart chart = chart("1285682.98", "168797088.68");
        assertThat(chart.percent(0)).isEqualTo("0,8%");
        assertThat(chart.percent(1)).isEqualTo("99,2%");
    }

    @Test
    void semValoresNaoDesenhaSegmentos() {
        ShareBarChart chart = chart("0", "0");
        assertThat(chart.segmentWidths(600)).containsOnly(0);
        assertThat(chart.percent(0)).isEqualTo("0,0%");
    }
}
