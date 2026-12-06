package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.modules.comercial.dto.ClientDTO;
import mz.multicore.erp.modules.comercial.dto.OrderDTO;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;

import javax.swing.JTable;
import java.awt.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Fields, header line and highlighted values of the details dialog, all in the table's own formatting. */
public final class RecordDetailsPropertyExtractor {

    public record HeaderTheme(String icon, Color accent) {}

    private RecordDetailsPropertyExtractor() {}

    public static List<RecordDetailsDialog.PropertyItem> extractProperties(JTable table, int row, ProductDTO product, ClientDTO client, OrderDTO order) {
        List<RecordDetailsDialog.PropertyItem> list = new ArrayList<>();

        if (order != null) {
            list.add(new RecordDetailsDialog.PropertyItem("Nº Encomenda", order.orderNumber()));
            list.add(new RecordDetailsDialog.PropertyItem("Cliente", order.clientName()));
            if (order.clientTaxId() != null) list.add(new RecordDetailsDialog.PropertyItem("NUIT / NIF", order.clientTaxId()));
            if (order.walkInName() != null && !order.walkInName().isBlank()) list.add(new RecordDetailsDialog.PropertyItem("Comprador", order.walkInName()));
            list.add(new RecordDetailsDialog.PropertyItem("Estado", order.statusLabel() != null ? order.statusLabel() : order.status()));
            list.add(new RecordDetailsDialog.PropertyItem("Valor Total", UIHelper.formatMzn(order.totalAmount())));
            if (order.kindLabel() != null) list.add(new RecordDetailsDialog.PropertyItem("Via / Tipo de Encomenda", order.kindLabel()));
            if (order.warehouseName() != null) list.add(new RecordDetailsDialog.PropertyItem("Armazém Origem", order.warehouseName()));
            if (order.paymentTerms() != null) list.add(new RecordDetailsDialog.PropertyItem("Termos de Pagamento", order.paymentTerms()));
            if (order.deliveryTerms() != null) list.add(new RecordDetailsDialog.PropertyItem("Termos de Entrega", order.deliveryTerms()));
            if (order.expectedDeliveryDate() != null) {
                String d = order.expectedDeliveryDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                list.add(new RecordDetailsDialog.PropertyItem("Data de Entrega Prevista", order.deliveryOverdue() ? d + " (em atraso)" : d));
            }
            if (order.quotationNumber() != null && !order.quotationNumber().isBlank()) list.add(new RecordDetailsDialog.PropertyItem("Cotação de Origem", order.quotationNumber()));
            list.add(new RecordDetailsDialog.PropertyItem("Impressões Oficiais", DisplayCounts.of(order.printCount(), "vez", "vezes")));
            return list;
        }

        for (int col = 0; col < table.getColumnCount(); col++) {
            if (RecordDetailsDialog.isHidden(table, col)) continue;
            String val = RecordDetailsText.shown(table, row, col);
            list.add(new RecordDetailsDialog.PropertyItem(table.getColumnName(col), val.isBlank() ? "—" : val));
        }

        if (product != null) {
            if (product.barcode() != null && !product.barcode().isBlank() && list.stream().noneMatch(p -> p.label().toLowerCase().contains("barra"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Código de Barras (EAN)", product.barcode()));
            }
            if (product.sku() != null && !product.sku().isBlank() && list.stream().noneMatch(p -> p.label().equalsIgnoreCase("sku"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Código SKU", product.sku()));
            }
            if (product.reference() != null && !product.reference().isBlank() && list.stream().noneMatch(p -> p.label().toLowerCase().contains("ref"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Referência de Fabricante", product.reference()));
            }
            if (product.purchasePrice() != null && list.stream().noneMatch(p -> p.label().toLowerCase().contains("custo") || p.label().toLowerCase().contains("compra"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Preço de Custo (Compra)", UIHelper.formatMzn(product.purchasePrice())));
            }
            if (product.unitPrice() != null && product.purchasePrice() != null) {
                BigDecimal margin = product.unitPrice().subtract(product.purchasePrice());
                if (product.purchasePrice().compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal pct = margin.multiply(BigDecimal.valueOf(100)).divide(product.purchasePrice(), 1, RoundingMode.HALF_UP);
                    list.add(new RecordDetailsDialog.PropertyItem("Margem Bruta Estimada", UIHelper.formatMzn(margin) + " (" + mz.multicore.erp.architecture.format.DisplayNumbers.qty(pct) + "%)"));
                }
            }
            if (product.minStock() != null && list.stream().noneMatch(p -> p.label().toLowerCase().contains("mínimo") || p.label().toLowerCase().contains("minimo"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Stock Mínimo de Segurança", mz.multicore.erp.architecture.format.DisplayNumbers.qty(product.minStock()) + " un"));
            }
            if (product.taxRateLabel() != null && list.stream().noneMatch(p -> p.label().toLowerCase().contains("taxa") || p.label().toLowerCase().contains("iva"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Taxa de IVA", product.taxRateLabel()));
            }
            if (product.unitsPerBox() > 1 && list.stream().noneMatch(p -> p.label().toLowerCase().contains("caixa") || p.label().toLowerCase().contains("emb"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Composição de Embalagem", product.unitsPerBox() + " un/cx (" + product.packagesPerBox() + " emb/cx)"));
            }
            if (product.description() != null && !product.description().isBlank() && list.stream().noneMatch(p -> p.label().toLowerCase().contains("descriç"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Descrição Detalhada", product.description()));
            }
        } else if (client != null) {
            if (client.taxId() != null && !client.taxId().isBlank() && list.stream().noneMatch(p -> p.label().toLowerCase().contains("nuit") || p.label().toLowerCase().contains("nif"))) {
                list.add(new RecordDetailsDialog.PropertyItem("NUIT / NIF", client.taxId()));
            }
            if (client.email() != null && !client.email().isBlank() && list.stream().noneMatch(p -> p.label().toLowerCase().contains("email"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Correio Electrónico", client.email()));
            }
            if (client.address() != null && !client.address().isBlank() && list.stream().noneMatch(p -> p.label().toLowerCase().contains("morada"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Morada / Sede", client.address()));
            }
            if (client.creditLimit() != null && list.stream().noneMatch(p -> p.label().toLowerCase().contains("limite"))) {
                list.add(new RecordDetailsDialog.PropertyItem("Limite de Crédito", UIHelper.formatMzn(client.creditLimit())));
            }
        }

        return list;
    }

    public static HeaderTheme resolveHeaderTheme(JTable table) {
        for (int i = 0; i < table.getColumnCount(); i++) {
            String name = table.getColumnName(i);
            if (name == null) continue;
            String lower = name.toLowerCase();
            if (lower.contains("fatura") || lower.contains("fatura")) return new HeaderTheme("fas-file-invoice-dollar", UIHelper.ACCENT_CYAN);
            if (lower.contains("encomenda") || lower.contains("pedido")) return new HeaderTheme("fas-shopping-cart", UIHelper.ACCENT_BLUE);
            if (lower.contains("cliente")) return new HeaderTheme("fas-user-tie", UIHelper.ACCENT_BLUE);
            if (lower.contains("fornecedor")) return new HeaderTheme("fas-truck", UIHelper.ACCENT_ORANGE);
            if (lower.contains("desperdício") || lower.contains("quebra") || lower.contains("perda")) return new HeaderTheme("fas-trash-alt", UIHelper.REJECTED_RED);
            if (lower.contains("inventário") || lower.contains("contagem")) return new HeaderTheme("fas-clipboard-check", UIHelper.APPROVED_GREEN);
            if (lower.contains("artigo") || lower.contains("produto") || lower.contains("stock")) return new HeaderTheme("fas-boxes", UIHelper.APPROVED_GREEN);
            if (lower.contains("pagamento") || lower.contains("recibo")) return new HeaderTheme("fas-receipt", UIHelper.APPROVED_GREEN);
            if (lower.contains("cotação")) return new HeaderTheme("fas-file-alt", UIHelper.PENDING_YELLOW);
        }
        return new HeaderTheme("fas-file-contract", UIHelper.ACCENT_BLUE);
    }

    public static void configureDialogKpis(ExecutiveDetailDialog dialog, JTable table, int row, OrderDTO order, ProductDTO product) {
        String statusText = null;
        ExecutiveDetailDialog.StatusSeverity severity = ExecutiveDetailDialog.StatusSeverity.INFO;
        int kpiCount = 0;

        for (int col = 0; col < table.getColumnCount(); col++) {
            if (RecordDetailsDialog.isHidden(table, col)) continue;
            String colName = table.getColumnName(col);
            String valStr = RecordDetailsText.shown(table, row, col);
            if (colName == null) continue;
            String colLower = colName.toLowerCase();

            if (colLower.contains("estado") || colLower.contains("status") || colLower.contains("activo") || colLower.contains("ativo")) {
                statusText = UIHelper.humanStatus(valStr);
                String upper = valStr.toUpperCase();
                if (upper.contains("OK") || upper.contains("ACTIV") || upper.contains("APROV") || upper.contains("CONCLU") || upper.contains("PAGO") || upper.contains("EMITID") || upper.contains("FATUR") || upper.contains("FACTUR") || upper.contains("BILLED") || upper.contains("INVOICED")) {
                    severity = ExecutiveDetailDialog.StatusSeverity.SUCCESS;
                } else if (upper.contains("PEND") || upper.contains("ALERTA") || upper.contains("SUSP") || upper.contains("ANALIS") || upper.contains("RASCUNHO")) {
                    severity = ExecutiveDetailDialog.StatusSeverity.WARNING;
                } else if (upper.contains("CANCEL") || upper.contains("ERRO") || upper.contains("INACT") || upper.contains("BLOQ") || upper.contains("REJEIT") || upper.contains("ANUL")) {
                    severity = ExecutiveDetailDialog.StatusSeverity.DANGER;
                }
            }
            if (kpiCount < 4 && (colLower.contains("total") || colLower.contains("valor") || colLower.contains("saldo")
                    || colLower.contains("preço") || colLower.contains("preco") || colLower.contains("qtd")
                    || colLower.contains("quantidade") || colLower.contains("limite"))) {
                Color accent = (colLower.contains("total") || colLower.contains("valor") || colLower.contains("preço") || colLower.contains("saldo"))
                        ? UIHelper.APPROVED_GREEN : UIHelper.ACCENT_CYAN;
                String kpiIcon = colLower.contains("qtd") || colLower.contains("quantidade") ? "fas-boxes" : "fas-money-bill-wave";
                dialog.addKpi(colName, valStr.isBlank() ? "—" : valStr, null, accent, kpiIcon);
                kpiCount++;
            }
        }

        if (order != null && kpiCount == 0) {
            dialog.addKpi("Valor Total", UIHelper.formatMzn(order.totalAmount()), "Com impostos", UIHelper.APPROVED_GREEN, "fas-money-bill-wave");
            if (order.lines() != null) dialog.addKpi("Linhas de Artigos", String.valueOf(order.lines().size()), "Produtos no documento", UIHelper.ACCENT_BLUE, "fas-boxes");
            if (order.warehouseName() != null) dialog.addKpi("Armazém Origem", order.warehouseName(), "Local de expedição", UIHelper.ACCENT_CYAN, "fas-warehouse");
        } else if (product != null && kpiCount == 0) {
            if (product.unitPrice() != null) dialog.addKpi("Preço de Venda", UIHelper.formatMzn(product.unitPrice()), null, UIHelper.APPROVED_GREEN, "fas-money-bill-wave");
            if (product.purchasePrice() != null) dialog.addKpi("Preço de Custo", UIHelper.formatMzn(product.purchasePrice()), null, UIHelper.ACCENT_CYAN, "fas-coins");
            if (product.minStock() != null) dialog.addKpi("Stock Mínimo", mz.multicore.erp.architecture.format.DisplayNumbers.qty(product.minStock()) + " un", null, UIHelper.PENDING_YELLOW, "fas-cubes");
        }
        String status = statusText != null && !statusText.isBlank() ? statusText : (order != null ? order.statusLabel() : null);
        if (status != null && !status.isBlank()) dialog.setStatusBadge(status, severity);
        else dialog.hideStatusBadge();
    }
}
