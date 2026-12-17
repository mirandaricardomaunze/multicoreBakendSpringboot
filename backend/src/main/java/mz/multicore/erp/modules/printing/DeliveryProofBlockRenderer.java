package mz.multicore.erp.modules.printing;

import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import mz.multicore.erp.modules.comercial.service.DeliveryProofPrint;

import java.time.format.DateTimeFormatter;

/**
 * "Proof of delivery" block of the delivery note PDF (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2): who received,
 * date/time of the record and, if present, the signature. A signature that cannot be drawn does not prevent the PDF.
 */
public final class DeliveryProofBlockRenderer {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int SIGNATURE_MAX_WIDTH = 160;
    private static final int SIGNATURE_MAX_HEIGHT = 60;

    private DeliveryProofBlockRenderer() {}

    public static PdfPTable build(DeliveryProofPrint proof) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingBefore(12f);

        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.BOX);
        cell.setPadding(8f);
        cell.addElement(new Paragraph("Prova de entrega", PdfTheme.subtitleFont()));
        String receiver = proof.receiverName()
                + (proof.receiverDocument() != null ? " (" + proof.receiverDocument() + ")" : "");
        cell.addElement(new Paragraph("Recebido por: " + receiver, PdfTheme.bodyFont()));
        if (proof.deliveredAt() != null) {
            cell.addElement(new Paragraph("Entregue em: " + proof.deliveredAt().format(DATE_TIME_FMT),
                    PdfTheme.bodyFont()));
        }
        Image signature = signature(proof);
        if (signature != null) {
            cell.addElement(signature);
            cell.addElement(new Paragraph("Assinatura de quem recebeu", PdfTheme.smallFont()));
        }
        table.addCell(cell);
        return table;
    }

    private static Image signature(DeliveryProofPrint proof) {
        if (!proof.hasSignature()) {
            return null;
        }
        try {
            Image image = Image.getInstance(proof.signature());
            image.scaleToFit(SIGNATURE_MAX_WIDTH, SIGNATURE_MAX_HEIGHT);
            return image;
        } catch (Exception unreadable) {
            return null;
        }
    }
}
