package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.architecture.format.DisplayNumbers;

import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Text of the offline pickup slip printed at the counter without the server (SA-C20 §3.2). Pure: no I/O, no
 * Swing. Every line only uses characters the printer fonts draw (Cp1252, as {@code PrintableTextHarnessTest});
 * anything else typed by the user comes out as {@code ?}.
 */
public final class PickupContingencySlipText {

    static final String TITLE = "TALÃO PROVISÓRIO DE LEVANTAMENTO (SEM LIGAÇÃO)";
    static final String NOTICE = "Documento provisório. Será confirmado quando a ligação voltar.";
    private static final String RULE = "------------------------------------------------------------";
    private static final String MISSING = "-";
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Charset PRINTABLE = Charset.forName("windows-1252");

    private PickupContingencySlipText() {
    }

    public static List<String> lines(PickupContingencySlip slip) {
        List<String> out = new ArrayList<>();
        out.add(TITLE);
        out.add(RULE);
        out.add("Chave: " + value(slip.key()));
        out.add("Data/hora: " + (slip.issuedAt() == null ? MISSING : slip.issuedAt().format(DATE_TIME)));
        out.add("Cliente: " + value(slip.clientName()));
        out.add("Fatura: " + value(slip.invoiceNumber()));
        out.add(RULE);
        out.add("Artigos levantados");
        for (PickupContingencySlipLine line : slip.lines()) {
            String article = blank(line.productSku()) ? value(line.productName())
                    : printable(line.productSku()) + " " + value(line.productName());
            out.add("  " + article + "  " + DisplayNumbers.qty(line.quantity()) + " " + value(line.unitCode()));
        }
        out.add(RULE);
        out.add("Quem levanta: " + value(slip.collectorName()));
        out.add("Documento: " + value(slip.collectorDocument()));
        out.add("Viatura: " + value(slip.vehiclePlate()));
        out.add("Emitido por: " + value(slip.issuedBy()));
        out.add("");
        out.add("Assinatura de quem entrega: ______________________________");
        out.add("");
        out.add("Assinatura de quem levanta: ______________________________");
        out.add(RULE);
        out.add(NOTICE);
        return List.copyOf(out);
    }

    private static String value(String text) {
        return blank(text) ? MISSING : printable(text.strip());
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }

    private static String printable(String text) {
        CharsetEncoder encoder = PRINTABLE.newEncoder();
        StringBuilder out = new StringBuilder(text.length());
        text.codePoints().forEach(cp -> {
            String ch = new String(Character.toChars(cp));
            out.append(encoder.canEncode(ch) ? ch : "?");
        });
        return out.toString();
    }
}
