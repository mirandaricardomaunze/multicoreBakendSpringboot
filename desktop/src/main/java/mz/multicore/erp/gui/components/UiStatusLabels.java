package mz.multicore.erp.gui.components;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.ListCellRenderer;
import java.awt.Component;
import java.util.Locale;

/** Central translation of technical codes (statuses, profiles) into pt-MZ labels. */
final class UiStatusLabels {

    private UiStatusLabels() {}

    static String humanRole(String role) {
        if (role == null || role.isBlank()) return "—";
        return switch (role.trim().toUpperCase()) {
            case "ADMIN" -> "Administrador";
            case "MANAGER" -> "Gestor";
            case "SELLER" -> "Vendedor";
            case "EMPLOYEE" -> "Funcionário";
            case "SUPERADMIN" -> "Administrador da Plataforma";
            default -> role;
        };
    }

    static void humanizeRoleCombo(JComboBox<String> combo) {
        @SuppressWarnings("unchecked")
        ListCellRenderer<? super String> original = (ListCellRenderer<? super String>) combo.getRenderer();
        combo.setRenderer((list, value, index, selected, focus) -> {
            Component rendered = original.getListCellRendererComponent(list, value, index, selected, focus);
            if (rendered instanceof JLabel label) label.setText(humanRole(value));
            return rendered;
        });
    }

    static String humanStatus(String status) {
        String taxType = taxType(status);
        if (taxType != null) return taxType;
        // Payment methods come from the one catalogue (PaymentMethods): the same word in every table and dialog.
        String paymentMethod = PaymentMethods.labelOf(status);
        if (paymentMethod != null) return paymentMethod;
        if (status == null || status.isBlank()) return "—";
        String s = status.trim().toUpperCase(Locale.ROOT);
        return switch (s) {
            case "ACTIVE", "ACTIVO" -> "Activo";
            case "ACTIVA" -> "Activa";
            case "INACTIVE", "INACTIVO" -> "Inactivo";
            case "INACTIVA" -> "Inactiva";
            case "OPEN", "ABERTO" -> "Aberto";
            case "IN_PROGRESS", "EM_CURSO", "EM CURSO" -> "Em curso";
            case "RESOLVED", "RESOLVIDO" -> "Resolvido";
            case "CLOSED", "FECHADO" -> "Fechado";
            case "DRAFT", "RASCUNHO" -> "Rascunho";
            case "PENDING", "PENDENTE" -> "Pendente";
            case "PENDING_APPROVAL", "PENDENTE_APROVACAO", "PENDENTE DE APROVAÇÃO", "PENDENTE DE APROVACAO" -> "Pendente de aprovação";
            case "PENDING_DISCOUNT_APPROVAL" -> "Aprovação de desconto";
            case "POR_FACTURAR", "POR_FATURAR", "POR FACTURAR", "POR FATURAR" -> "Por faturar";
            case "AWAITING_SEPARATION", "AGUARDA_SEPARACAO", "AGUARDA SEPARAÇÃO", "AGUARDA SEPARACAO" -> "Aguarda separação";
            case "IN_SEPARATION", "EM_SEPARACAO", "EM SEPARAÇÃO", "EM SEPARACAO" -> "Em separação";
            case "SEPARATED", "SEPARADO" -> "Separado";
            case "GUIDE_PENDING", "GUIA_POR_APROVAR", "GUIA POR APROVAR" -> "Guia por aprovar";
            case "GUIDED", "EXPEDIDO_POR_GUIA", "EXPEDIDO POR GUIA" -> "Expedido por guia";
            case "TRANSFER_PENDING", "TRANSFERENCIA_POR_APROVAR", "TRANSFERÊNCIA POR APROVAR" -> "Transferência por aprovar";
            case "TRANSFERRED", "TRANSFERIDO", "TRANSFERIDO PARA A LOJA" -> "Transferido para a loja";
            case "BILLED", "INVOICED", "FACTURADO", "FACTURADA", "FATURADO", "FATURADA" -> "Faturado";
            case "APPROVED", "APROVADO", "APROVADA" -> "Aprovado";
            case "REJECTED", "REJEITADO", "REJEITADA" -> "Rejeitado";
            case "CANCELLED", "CANCELADO", "CANCELADA", "ANULADO", "ANULADA" -> "Cancelado";
            case "PAID", "PAGA", "PAGO" -> "Paga";
            case "PARTIALLY_PAID", "PARCIALMENTE_PAGA", "PARCIALMENTE PAGA" -> "Parcialmente paga";
            case "OVERDUE", "EM_ATRASO", "EM ATRASO" -> "Em atraso";
            case "ORDERED", "ENCOMENDADO" -> "Encomendado";
            case "PARTIALLY_RECEIVED", "PARCIALMENTE_RECEBIDO", "PARCIALMENTE RECEBIDO" -> "Parcialmente recebido";
            case "RECEIVED", "RECEBIDO" -> "Recebido";
            case "RECEIVED_WITH_DISCREPANCY", "RECEBIDO C/ DIVERGÊNCIA", "RECEBIDO C/ DIVERGENCIA" -> "Recebido c/ divergência";
            case "COMPLETED", "CONCLUIDO", "CONCLUÍDO", "CONCLUIDA", "CONCLUÍDA" -> "Concluído";
            case "SUSPENDED", "SUSPENSO", "SUSPENSA" -> "Suspenso";
            case "EXPIRED", "EXPIRADO", "EXPIRADA" -> "Expirado";
            case "OPERATIONAL", "OPERACIONAL" -> "Operacional";
            case "MAINTENANCE", "MANUTENCAO", "MANUTENÇÃO" -> "Manutenção";
            case "INSPECTION", "INSPECCAO", "INSPECÇÃO" -> "Inspecção";
            case "OUT_OF_SERVICE", "FORA_DE_SERVICO", "FORA DE SERVIÇO" -> "Fora de serviço";
            case "SOLD", "VENDIDO" -> "Vendido";
            case "PLANEADA" -> "Planeada";
            case "EM_PRODUCAO", "EM PRODUÇÃO", "EM PRODUCAO" -> "Em produção";
            case "ISSUED", "EMITIDA", "EMITIDO" -> "Emitida";
            case "SHIPPED", "ENVIADO", "EM TRANSITO", "EM TRÂNSITO", "IN_TRANSIT" -> "Em trânsito";
            case "DELIVERED", "ENTREGUE" -> "Entregue";
            case "MATCHED", "CONCILIADO" -> "Conciliado";
            case "UNMATCHED", "POR_CONCILIAR", "POR CONCILIAR" -> "Por conciliar";
            // Tipos de falta (§B2)
            case "PENDING_JUSTIFICATION", "POR JUSTIFICAR" -> "Por justificar";
            case "JUSTIFIED", "JUSTIFICADA" -> "Justificada";
            case "UNJUSTIFIED", "INJUSTIFICADA" -> "Injustificada";
            case "SICK", "BAIXA MEDICA", "BAIXA MÉDICA" -> "Baixa médica";
            case "MATERNITY", "MATERNIDADE" -> "Maternidade";
            case "UNPAID_LEAVE", "LICENCA SEM VENCIMENTO", "LICENÇA SEM VENCIMENTO" -> "Licença sem vencimento";
            // Tipos de movimento de stock
            case "PURCHASE", "COMPRA" -> "Compra";
            case "ENTRY", "ENTRADA" -> "Entrada";
            case "SALE", "VENDA" -> "Venda";
            case "TRANSFER", "TRANSFERENCIA", "TRANSFERÊNCIA" -> "Transferência";
            case "ADJUSTMENT", "AJUSTE" -> "Ajuste";
            case "RETURN", "DEVOLUCAO", "DEVOLUÇÃO" -> "Devolução";
            case "SUPPLIER_RETURN" -> "Devolução a fornecedor";
            case "REVERSAL", "ESTORNO" -> "Estorno";
            case "ESGOTADO" -> "Esgotado";
            case "CRITICO", "CRÍTICO" -> "Crítico";
            case "BAIXO" -> "Baixo";
            case "TERMINATED", "RESCINDIDO", "DEMITIDO" -> "Rescindido";
            case "SUPERADMIN" -> "SuperAdmin";
            case "DEBIT", "DEBITO", "DÉBITO" -> "Débito";
            case "CREDIT", "CREDITO", "CRÉDITO" -> "Crédito";
            default -> status.trim().replace('_', ' ');
        };
    }

    /** Codes offered in lists, with the same words as the web portal (enumLabels.ts). */
    private static final java.util.Map<String, String> LIST_CODES = java.util.Map.ofEntries(
            java.util.Map.entry("RETURN", "Devolução"), java.util.Map.entry("DISCOUNT", "Desconto"),
            java.util.Map.entry("ERROR", "Erro de faturação"), java.util.Map.entry("CANCELLATION", "Anulação"),
            java.util.Map.entry("FREIGHT", "Frete"), java.util.Map.entry("SURCHARGE", "Sobretaxa"),
            java.util.Map.entry("CORRECTION", "Correcção"), java.util.Map.entry("OTHER", "Outro"),
            java.util.Map.entry("LOW", "Baixa"), java.util.Map.entry("NORMAL", "Normal"),
            java.util.Map.entry("HIGH", "Alta"), java.util.Map.entry("URGENT", "Urgente"),
            java.util.Map.entry("EMPLOYEE", "Funcionário"), java.util.Map.entry("SELLER", "Vendedor"),
            java.util.Map.entry("MANAGER", "Gestor"), java.util.Map.entry("ADMIN", "Administrador"),
            java.util.Map.entry("ACTIVE", "Activo"), java.util.Map.entry("SUSPENDED", "Suspenso"),
            java.util.Map.entry("TERMINATED", "Rescindido"), java.util.Map.entry("OPEN", "Aberto"),
            java.util.Map.entry("IN_PROGRESS", "Em curso"), java.util.Map.entry("RESOLVED", "Resolvido"),
            java.util.Map.entry("CLOSED", "Fechado"), java.util.Map.entry("TRIAL", "Período experimental"),
            java.util.Map.entry("BASIC", "Básico"), java.util.Map.entry("PRO", "Profissional"),
            java.util.Map.entry("ENTERPRISE", "Empresarial"), java.util.Map.entry("SERVICES", "Serviços"),
            java.util.Map.entry("RENT", "Rendas"), java.util.Map.entry("NON_RESIDENT", "Não residente"),
            java.util.Map.entry("SEM_TERMO", "Sem termo"), java.util.Map.entry("TERMO_CERTO", "Termo certo"),
            java.util.Map.entry("TERMO_INCERTO", "Termo incerto"), java.util.Map.entry("TEMPORARIO", "Temporário"),
            java.util.Map.entry("ESTAGIO", "Estágio"), java.util.Map.entry("PASSAPORTE", "Passaporte"),
            java.util.Map.entry("CERTIFICADO", "Certificado"), java.util.Map.entry("OUTRO", "Outro"),
            java.util.Map.entry("DEVEDORA", "Devedora"), java.util.Map.entry("CREDORA", "Credora"));

    /** Label of a code offered in a list; the text itself when it is not a known code. */
    static String codeLabel(String code) {
        String taxType = taxType(code);
        return taxType != null ? taxType : LIST_CODES.getOrDefault(code, code);
    }

    /** Tax type in plain language; {@code null} when it is not a tax type. */
    static String taxType(String type) {
        return switch (type == null ? "" : type) {
            case "IVA_STANDARD" -> "IVA normal";
            case "IVA_REDUCED" -> "IVA reduzido";
            case "IVA_ZERO" -> "IVA zero";
            case "IVA_EXEMPT" -> "IVA isento";
            case "WITHHOLDING" -> "Retenção na fonte";
            case "CORPORATE_INCOME" -> "IRPC";
            case "EXCISE" -> "Consumo específico";
            default -> null;
        };
    }
}
