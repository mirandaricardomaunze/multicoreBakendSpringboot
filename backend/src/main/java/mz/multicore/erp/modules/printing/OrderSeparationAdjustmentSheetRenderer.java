package mz.multicore.erp.modules.printing;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderStatusLabel;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Picking adjustment sheet (A4): only the items that changed after the order was already with the
 * warehouse: what still has to be fetched and what has to go back on the shelf.
 */
@Component
public class OrderSeparationAdjustmentSheetRenderer {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** One sheet row; quantities are never negative, and one of the two is zero. */
    public record Row(String reference, String barcode, String name, BigDecimal toPick, BigDecimal toReturn) {}

    public byte[] renderDocument(Order order, int revision, LocalDateTime changedAt, String changedBy, List<Row> rows) {
        return PdfDocumentBuilder.build(PageSize.A4, doc -> render(doc, order, revision, changedAt, changedBy, rows));
    }

    private void render(Document document, Order order, int revision, LocalDateTime changedAt, String changedBy,
                        List<Row> rows) {
        document.add(CompanyHeaderRenderer.build(order.getCompany(), "AJUSTE DE SEPARAÇÃO N.º " + revision,
                order.getOrderNumber(), OrderStatusLabel.of(order.getStatus())));
        document.add(new Paragraph("Cliente: " + (order.getClient() != null ? order.getClient().getName() : "Consumidor Final")
                + "   ·   Armazém: " + (order.getWarehouse() != null ? order.getWarehouse().getName() : "Central"),
                PdfTheme.boldFont()));
        document.add(new Paragraph("Encomenda alterada" + (changedAt != null ? " em " + changedAt.format(DATE_FMT) : "")
                + (changedBy != null ? " por " + changedBy : "")
                + ". Recolha os artigos da coluna \"A separar\" e devolva à prateleira os da coluna \"A devolver\"."
                + " No fim, volte a conferir a encomenda completa.", PdfTheme.smallFont()));
        document.add(PdfDocumentBuilder.spacer(10f));
        document.add(buildLinesTable(rows));
        document.add(PdfDocumentBuilder.spacer(14f));
        document.add(buildSignaturesBlock());
    }

    private PdfPTable buildLinesTable(List<Row> rows) {
        PdfPTable table = new PdfPTable(new float[]{5f, 10f, 15f, 40f, 15f, 15f});
        table.setWidthPercentage(100);
        addHeader(table, "OK", Element.ALIGN_CENTER);
        addHeader(table, "Ref.", Element.ALIGN_LEFT);
        addHeader(table, "Cód. Barras", Element.ALIGN_LEFT);
        addHeader(table, "Designação do Artigo", Element.ALIGN_LEFT);
        addHeader(table, "A separar", Element.ALIGN_RIGHT);
        addHeader(table, "A devolver", Element.ALIGN_RIGHT);

        BigDecimal totalPick = BigDecimal.ZERO;
        BigDecimal totalReturn = BigDecimal.ZERO;
        boolean alt = false;
        for (Row row : rows) {
            addBodyCell(table, "[  ]", Element.ALIGN_CENTER, alt);
            addBodyCell(table, row.reference(), Element.ALIGN_LEFT, alt);
            addBodyCell(table, row.barcode(), Element.ALIGN_LEFT, alt);
            addBodyCell(table, row.name(), Element.ALIGN_LEFT, alt);
            addBodyCell(table, row.toPick().signum() > 0 ? MoneyFormat.formatQty(row.toPick()) : "—", Element.ALIGN_RIGHT, alt);
            addBodyCell(table, row.toReturn().signum() > 0 ? MoneyFormat.formatQty(row.toReturn()) : "—", Element.ALIGN_RIGHT, alt);
            totalPick = totalPick.add(row.toPick());
            totalReturn = totalReturn.add(row.toReturn());
            alt = !alt;
        }
        addSummaryCell(table, rows.size() + (rows.size() == 1 ? " artigo alterado" : " artigos alterados"), Element.ALIGN_RIGHT, 4);
        addSummaryCell(table, MoneyFormat.formatQty(totalPick), Element.ALIGN_RIGHT, 1);
        addSummaryCell(table, MoneyFormat.formatQty(totalReturn), Element.ALIGN_RIGHT, 1);
        return table;
    }

    private void addHeader(PdfPTable table, String text, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, PdfTheme.tableHeaderFont()));
        cell.setBackgroundColor(PdfTheme.TABLE_HEADER_BG);
        cell.setBorderColor(PdfTheme.BORDER);
        cell.setBorderWidth(0.5f);
        cell.setHorizontalAlignment(align);
        cell.setPadding(4f);
        table.addCell(cell);
    }

    private void addBodyCell(PdfPTable table, String text, int align, boolean alt) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "—" : text, PdfTheme.tableBodyFont()));
        if (alt) cell.setBackgroundColor(PdfTheme.ROW_ALT);
        cell.setBorderColor(PdfTheme.BORDER);
        cell.setBorderWidth(0.5f);
        cell.setHorizontalAlignment(align);
        cell.setPadding(3.5f);
        table.addCell(cell);
    }

    private void addSummaryCell(PdfPTable table, String text, int align, int colspan) {
        PdfPCell cell = new PdfPCell(new Phrase(text, PdfTheme.boldFont()));
        cell.setBackgroundColor(PdfTheme.TABLE_HEADER_BG);
        cell.setBorderColor(PdfTheme.BORDER);
        cell.setBorderWidth(0.75f);
        cell.setHorizontalAlignment(align);
        cell.setColspan(colspan);
        cell.setPadding(4f);
        table.addCell(cell);
    }

    private PdfPTable buildSignaturesBlock() {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        PdfPCell c1 = new PdfPCell();
        c1.setBorder(PdfPCell.NO_BORDER);
        c1.addElement(new Paragraph("Ajustado por: _________________________________", PdfTheme.smallFont()));
        c1.addElement(new Paragraph("Data / Hora: ____/____/________  ____:____", PdfTheme.smallFont()));
        PdfPCell c2 = new PdfPCell();
        c2.setBorder(PdfPCell.NO_BORDER);
        c2.addElement(new Paragraph("Conferido por: ________________________________", PdfTheme.smallFont()));
        table.addCell(c1);
        table.addCell(c2);
        return table;
    }
}
