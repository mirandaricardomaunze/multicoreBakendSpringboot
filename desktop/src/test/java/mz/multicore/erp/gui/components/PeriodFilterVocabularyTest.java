package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The period vocabulary looks <b>backwards</b>, and that must be known.
 *
 * <p>{@code periodCombo()} serves past-date columns: issue, payment, movement. Applying it
 * to an <b>expiry</b> column would be worse than having no filter: "Últimos 30 dias" would show
 * what <i>already</i> expired last month and would hide exactly what whoever manages batches is looking for.
 *
 * <p>That is why the <i>Lotes &amp; Validades</i> tab has its own filter, with forward-looking
 * vocabulary ({@code Vence em ≤ 30 dias}, {@code Válidos (> 90 dias)}); see
 * docs/FILTRO_DATA_TABELAS_SPEC.md §4.
 *
 * <p>The logic is pure, so it is tested without opening a screen. It is where a mistake is costly: a row
 * that should appear and does not raises no error at all.
 */
class PeriodFilterVocabularyTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 8, 30);

    @Test
    void backwardVocabularyLooksBackwards() {
        assertTrue(TableFilter.matchesPeriod(HOJE, "Hoje", HOJE));
        assertTrue(TableFilter.matchesPeriod(HOJE.minusDays(6), "Últimos 7 dias", HOJE));
        assertFalse(TableFilter.matchesPeriod(HOJE.minusDays(7), "Últimos 7 dias", HOJE));
    }

    /** A post-dated document must not appear as recent. */
    @Test
    void futureDatesDoNotBelongToPastRanges() {
        assertFalse(TableFilter.matchesPeriod(HOJE.plusDays(1), "Últimos 7 dias", HOJE));
        assertFalse(TableFilter.matchesPeriod(HOJE.plusDays(1), "Últimos 30 dias", HOJE));
        assertFalse(TableFilter.matchesPeriod(HOJE.plusDays(1), "Hoje", HOJE));
    }

    @Test
    void thisMonthIsCalendarMonthAndNotThirtyDays() {
        LocalDate primeiroDoMes = LocalDate.of(2026, 8, 1);
        assertTrue(TableFilter.matchesPeriod(primeiroDoMes, "Este mês", HOJE));
        assertFalse(TableFilter.matchesPeriod(LocalDate.of(2026, 7, 31), "Este mês", HOJE),
                "31 de Julho está dentro dos últimos 30 dias, mas não é 'este mês'");
    }

    /** "Todo o período" filters nothing, not even rows with an unreadable date. */
    @Test
    void everythingPassesWhenNoPeriodIsChosen() {
        assertTrue(TableFilter.matchesPeriod(null, "Todo o período", HOJE));
        assertTrue(TableFilter.matchesPeriod(HOJE.minusYears(5), "Todo o período", HOJE));
    }

    /** But with a period chosen, a date that could not be read must not slip through by mistake. */
    @Test
    void unreadableDateIsExcludedWhenAPeriodIsChosen() {
        assertFalse(TableFilter.matchesPeriod(null, "Hoje", HOJE));
    }

    /**
     * The reason the batches tab does not use this vocabulary: a batch expiring in a
     * week would <b>disappear</b> from the list.
     */
    @Test
    void theBackwardVocabularyWouldHideABatchAboutToExpire() {
        assertFalse(TableFilter.matchesPeriod(HOJE.plusDays(7), "Últimos 30 dias", HOJE),
                "por isso as validades têm filtro próprio, e não este");
    }
}
