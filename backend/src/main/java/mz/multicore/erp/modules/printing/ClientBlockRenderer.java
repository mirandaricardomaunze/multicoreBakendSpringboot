package mz.multicore.erp.modules.printing;

import com.lowagie.text.Element;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.inventory.model.Warehouse;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * "Customer" block of A4 documents: customer identification on the left, date and warehouse on the right.
 *
 * <p>It used to be written twice, once in {@code InvoicePrintService} and once in
 * {@code OrderPrintService}, ~35 identical lines. The A4 order matched the invoice by
 * maintenance coincidence, not by construction; all it took was someone changing one and forgetting the other.
 * It is exactly the defect this project has already hit three times: <b>the same rule behind two
 * doors</b>. Now there is only one.
 */
public final class ClientBlockRenderer {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ClientBlockRenderer() {}

    /** No free-text name: the document identifies the buyer by the registered customer. */
    public static PdfPTable build(Client client, LocalDateTime date, Warehouse warehouse) {
        return build(client, null, date, warehouse);
    }

    /**
     * @param buyerLabel handwritten name for an unregistered buyer ({@code walkInName} on the
     *        order and the quotation, {@code customerName} on the invoice). When present, <b>this</b>
     *        is the name printed: it is what the operator wrote, and this is the person the document
     *        is addressed to. Empty or null falls back to the registered customer.
     */
    public static PdfPTable build(Client client, String buyerLabel, LocalDateTime date, Warehouse warehouse) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        try { table.setWidths(new float[]{60f, 40f}); } catch (Exception ignored) {}
        table.setSpacingAfter(10f);

        table.addCell(clientCell(client, buyerLabel));
        table.addCell(metaCell(date, warehouse));
        return table;
    }

    private static PdfPCell clientCell(Client client, String buyerLabel) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.NO_BORDER);
        cell.addElement(new Paragraph("Cliente", PdfTheme.subtitleFont()));

        String name = buyerLabel != null && !buyerLabel.isBlank()
                ? buyerLabel.trim()
                : (client == null ? null : client.getName());
        if (name != null && !name.isBlank()) {
            cell.addElement(new Paragraph(name, PdfTheme.bodyFont()));
        }
        if (client != null) {
            if (client.getTaxId() != null && !client.getTaxId().isBlank()) {
                cell.addElement(new Paragraph("NUIT: " + client.getTaxId().trim(), PdfTheme.bodyFont()));
            }
            if (client.getAddress() != null) {
                String addr = client.getAddress().trim();
                if (!addr.isBlank() && !"-".equals(addr) && !"—".equals(addr) && !"n/a".equalsIgnoreCase(addr)) {
                    cell.addElement(new Paragraph(addr, PdfTheme.bodyFont()));
                }
            }
        }
        return cell;
    }

    private static PdfPCell metaCell(LocalDateTime date, Warehouse warehouse) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        if (date != null) {
            cell.addElement(rightAligned("Data: " + date.format(DATE_FMT)));
        }
        if (warehouse != null) {
            cell.addElement(rightAligned("Armazém: " + warehouse.getName()));
        }
        return cell;
    }

    private static Paragraph rightAligned(String text) {
        Paragraph paragraph = new Paragraph(text, PdfTheme.bodyFont());
        paragraph.setAlignment(Element.ALIGN_RIGHT);
        return paragraph;
    }
}
