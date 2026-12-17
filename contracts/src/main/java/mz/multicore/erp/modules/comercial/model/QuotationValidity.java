package mz.multicore.erp.modules.comercial.model;

/**
 * Default validity of a quotation, in days. Single constant — the day it becomes configurable
 * per company, change it here and nowhere else, because the resulting date is <b>stored on each
 * document</b> ({@code Quotation.validUntil}) and is not recomputed from here.
 */
public final class QuotationValidity {

    /** Thirty days is the commercial practice in Mozambique for proposals of regular supply. */
    public static final int DEFAULT_DAYS = 30;

    private QuotationValidity() {}
}
