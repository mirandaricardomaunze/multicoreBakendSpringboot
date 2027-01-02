package mz.multicore.erp.modules.printing;

import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.documents.dto.DocumentColumnsDTO;
import mz.multicore.erp.modules.pos.model.PaymentEntry;
import mz.multicore.erp.modules.pos.model.PaymentMethod;

import java.math.BigDecimal;

/** Texts printed on the POS receipt: line details, VAT labels and payment lines. Pure functions, no PDF. */
final class ReceiptTexts {

    private ReceiptTexts() {}

    static String vatRateLabel(BigDecimal rate) {
        BigDecimal effective = rate == null ? BigDecimal.ZERO : rate;
        if (effective.signum() == 0) return "IVA: Isento";
        String percent = MoneyFormat.formatQty(effective.multiply(BigDecimal.valueOf(100)));
        return "IVA: " + percent + "%";
    }

    /**
     * One line under the item name: quantity, unit price and VAT, e.g. "2 x 116,00 + IVA 16%". Unit prices are
     * stored without VAT, so the "+ IVA" tells the customer why the line total is higher than quantity x price.
     */
    static String lineSummary(InvoiceLine line, DocumentColumnsDTO cols) {
        BigDecimal rate = line.getTaxRate() == null ? BigDecimal.ZERO : line.getTaxRate();
        String vat = rate.signum() == 0 ? "Isento de IVA" : "IVA " + MoneyFormat.formatQty(rate.multiply(BigDecimal.valueOf(100))) + "%";
        String quantity = MoneyFormat.formatQty(line.getQuantity());
        String price = MoneyFormat.formatPlain(line.getUnitPrice());
        String base;
        if (cols.quantity() && cols.unitPrice()) base = quantity + " x " + price;
        else if (cols.quantity()) base = "Qtd: " + quantity;
        else if (cols.unitPrice()) base = "Preço: " + price;
        else return vat;
        return rate.signum() == 0 ? base + " · " + vat : base + " + " + vat;
    }

    static String lineDetailsLabel(InvoiceLine line, DocumentColumnsDTO cols) {
        if (!cols.quantity() && !cols.unitPrice()) return "";
        String quantity = MoneyFormat.formatQty(line.getQuantity());
        if (cols.quantity() && cols.unitPrice()) {
            return quantity + " x " + MoneyFormat.formatPlain(line.getUnitPrice()) + " MT";
        }
        if (cols.quantity()) return "Qtd: " + quantity;
        return "Preço: " + MoneyFormat.formatPlain(line.getUnitPrice()) + " MT";
    }

    /**
     * What the customer handed over: with change it shows the amount given ("Entregue (Numerário): 500,00 MT"),
     * so the receipt reads paid, then change; without change it shows the amount paid.
     */
    static String paymentLine(PaymentEntry e) {
        boolean withChange = e.getChangeGiven() != null && e.getChangeGiven().signum() > 0 && e.getTenderedAmount() != null;
        return withChange
                ? "Entregue (" + methodLabel(e.getMethod()) + "): " + MoneyFormat.format(e.getTenderedAmount())
                : methodLabel(e.getMethod()) + ": " + MoneyFormat.format(e.getAmount());
    }

    static String methodLabel(PaymentMethod method) {
        if (method == null) return "Pago";
        return switch (method) {
            case CASH -> "Numerário";
            case CARD -> "Cartão";
            case BANK_TRANSFER -> "Transferência";
            case MPESA -> "M-Pesa";
            case EMOLA -> "e-Mola";
            case CREDIT -> "Fiado";
            case STORE_CREDIT -> "Vale de Compras";
        };
    }

}
