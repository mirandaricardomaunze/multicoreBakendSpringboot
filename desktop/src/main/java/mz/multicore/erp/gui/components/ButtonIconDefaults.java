package mz.multicore.erp.gui.components;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Icon a text button gets when its screen did not give it one: read from the first word of the label (the action
 * verb, e.g. "Imprimir fatura" → print). A button whose label starts with a word not listed here keeps no icon,
 * so value-like labels ("Hoje", "1", "Todas") are never decorated. Codes follow the vocabulary in
 * .claude/skills/multicore-icons/SKILL.md.
 */
final class ButtonIconDefaults {

    /** Client property that turns the automatic icon off for one button. */
    static final String NO_AUTO_ICON = "button.noAutoIcon";

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    private static final Map<String, String> BY_VERB = Map.ofEntries(
            // create / add
            Map.entry("novo", "fas-plus"), Map.entry("nova", "fas-plus"), Map.entry("adicionar", "fas-plus"),
            Map.entry("acrescentar", "fas-plus"), Map.entry("criar", "fas-plus"), Map.entry("registar", "fas-plus"),
            Map.entry("lancar", "fas-plus"), Map.entry("inserir", "fas-plus"),
            // edit / change
            Map.entry("editar", "fas-edit"), Map.entry("alterar", "fas-edit"), Map.entry("corrigir", "fas-edit"),
            Map.entry("mudar", "fas-exchange-alt"), Map.entry("definir", "fas-sliders-h"),
            Map.entry("ajustar", "fas-sliders-h"), Map.entry("ajuste", "fas-sliders-h"),
            Map.entry("acertar", "fas-balance-scale"), Map.entry("atribuir", "fas-user-tag"),
            Map.entry("remarcar", "fas-calendar-alt"), Map.entry("marcar", "fas-check"),
            // remove / destroy
            Map.entry("remover", "fas-trash"), Map.entry("eliminar", "fas-trash"), Map.entry("apagar", "fas-trash"),
            Map.entry("retirar", "fas-minus-circle"), Map.entry("descartar", "fas-trash"),
            Map.entry("anular", "fas-ban"), Map.entry("revogar", "fas-ban"), Map.entry("cessar", "fas-ban"),
            Map.entry("desactivar", "fas-toggle-off"), Map.entry("desativar", "fas-toggle-off"),
            Map.entry("activar", "fas-toggle-on"), Map.entry("ativar", "fas-toggle-on"),
            Map.entry("rejeitar", "fas-times-circle"), Map.entry("limpar", "fas-eraser"),
            // save / confirm
            Map.entry("guardar", "fas-save"), Map.entry("gravar", "fas-save"), Map.entry("confirmar", "fas-check"),
            Map.entry("aprovar", "fas-check-circle"), Map.entry("autorizar", "fas-check-circle"),
            Map.entry("concordar", "fas-check"), Map.entry("concluir", "fas-check-double"),
            Map.entry("finalizar", "fas-check-double"), Map.entry("resolver", "fas-check-circle"),
            Map.entry("aplicar", "fas-check"), Map.entry("conferir", "fas-clipboard-check"),
            Map.entry("verificar", "fas-clipboard-check"), Map.entry("assumir", "fas-hand-paper"),
            // close / navigate
            Map.entry("fechar", "fas-times"), Map.entry("cancelar", "fas-times"), Map.entry("sair", "fas-sign-out-alt"),
            Map.entry("voltar", "fas-arrow-left"), Map.entry("anterior", "fas-chevron-left"),
            Map.entry("seguinte", "fas-chevron-right"), Map.entry("proximo", "fas-chevron-right"),
            Map.entry("proceder", "fas-arrow-right"), Map.entry("passar", "fas-arrow-right"),
            Map.entry("entrar", "fas-sign-in-alt"),
            // open / view / search
            Map.entry("abrir", "fas-folder-open"), Map.entry("ver", "fas-eye"), Map.entry("pre-visualizar", "fas-eye"),
            Map.entry("pesquisar", "fas-search"), Map.entry("procurar", "fas-search"), Map.entry("filtrar", "fas-filter"),
            Map.entry("escolher", "fas-hand-pointer"), Map.entry("analisar", "fas-chart-line"),
            Map.entry("historico", "fas-history"), Map.entry("diagnostico", "fas-stethoscope"),
            Map.entry("relatorio", "fas-chart-bar"), Map.entry("ficha", "fas-id-card"),
            Map.entry("dossie", "fas-folder"),
            // print / export / documents
            Map.entry("imprimir", "fas-print"), Map.entry("reimprimir", "fas-print"), Map.entry("re-imprimir", "fas-print"),
            Map.entry("exportar", "fas-file-export"), Map.entry("importar", "fas-file-import"),
            Map.entry("pdf", "fas-file-pdf"), Map.entry("etiquetas", "fas-tags"), Map.entry("gerar", "fas-cogs"),
            Map.entry("emitir", "fas-file-invoice"), Map.entry("faturar", "fas-file-invoice"),
            Map.entry("facturar", "fas-file-invoice"), Map.entry("copiar", "fas-copy"), Map.entry("anexar", "fas-paperclip"),
            Map.entry("descarregar", "fas-download"), Map.entry("carregar", "fas-upload"),
            // send / sync
            Map.entry("enviar", "fas-paper-plane"), Map.entry("reenviar", "fas-paper-plane"),
            Map.entry("submeter", "fas-paper-plane"), Map.entry("re-submeter", "fas-paper-plane"),
            Map.entry("pedir", "fas-paper-plane"), Map.entry("actualizar", "fas-sync-alt"),
            Map.entry("atualizar", "fas-sync-alt"), Map.entry("sincronizar", "fas-sync-alt"),
            Map.entry("renovar", "fas-redo"), Map.entry("recalcular", "fas-calculator"),
            Map.entry("calcular", "fas-calculator"), Map.entry("simular", "fas-calculator"),
            Map.entry("repor", "fas-undo"), Map.entry("desfazer", "fas-undo"), Map.entry("restaurar", "fas-undo"),
            Map.entry("reiniciar", "fas-redo"), Map.entry("reabrir", "fas-lock-open"), Map.entry("tentar", "fas-redo"),
            Map.entry("testar", "fas-vial"), Map.entry("sugerir", "fas-lightbulb"), Map.entry("processar", "fas-cogs"),
            Map.entry("iniciar", "fas-play"), Map.entry("preparar", "fas-tasks"), Map.entry("estruturar", "fas-sitemap"),
            Map.entry("conciliar", "fas-balance-scale"), Map.entry("auto-conciliar", "fas-balance-scale"),
            Map.entry("ler", "fas-barcode"), Map.entry("capturar", "fas-camera"),
            // money / stock / logistics
            Map.entry("receber", "fas-money-bill-wave"), Map.entry("cobrar", "fas-money-bill-wave"),
            Map.entry("pagar", "fas-money-bill-wave"), Map.entry("amortizar", "fas-money-bill-wave"),
            Map.entry("reembolso", "fas-undo-alt"), Map.entry("devolver", "fas-undo-alt"),
            Map.entry("sangria", "fas-exchange-alt"), Map.entry("transferencias", "fas-exchange-alt"),
            Map.entry("entregar", "fas-truck"), Map.entry("entrega", "fas-truck"), Map.entry("levantar", "fas-box-open"),
            Map.entry("apontar", "fas-map-marker-alt"), Map.entry("tara", "fas-weight"), Map.entry("venda", "fas-cash-register"));

    private ButtonIconDefaults() {}

    /** Icon code for the action a label names, or {@code null} when the label does not start with a known action. */
    static String iconFor(String label) {
        if (label == null) return null;
        String text = label.strip();
        if (text.isEmpty() || text.startsWith("<")) return null;
        int end = 0;
        while (end < text.length() && !Character.isWhitespace(text.charAt(end))) end++;
        String word = ACCENTS.matcher(Normalizer.normalize(text.substring(0, end), Normalizer.Form.NFD)).replaceAll("");
        word = word.toLowerCase(Locale.ROOT).replaceAll("[^a-z-]", "");
        return BY_VERB.get(word);
    }

    /** Gives the button its action's icon when the screen set none; an icon set by the screen always wins. */
    static void applyTo(ModernButton button) {
        if (button.getIcon() != null || Boolean.TRUE.equals(button.getClientProperty(NO_AUTO_ICON))) return;
        String code = iconFor(button.getText());
        if (code != null) button.setIcon(UIHelper.icon(code, UIHelper.ICON_SM));
    }

    /** All mapped codes, so a test can prove each one exists in the icon font. */
    static java.util.Collection<String> codes() { return BY_VERB.values(); }
}
