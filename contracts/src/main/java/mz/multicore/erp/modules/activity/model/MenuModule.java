package mz.multicore.erp.modules.activity.model;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * General menu module a company may hide ({@code docs/MODULOS_VISIVEIS_SPEC.md}). {@link #code()} is the navigation
 * card of the desktop and the route of the web app. Essential modules (dashboard, sales, customers, treasury, tax,
 * approvals, notifications, settings) are not listed, so they can never be hidden.
 */
public enum MenuModule {
    POS("pos", "POS — Caixa", "Venda ao balcão, caixa e talões."),
    PURCHASES("compras", "Compras", "Fornecedores, encomendas e recepção."),
    STOCK("stock", "Stock", "Artigos, lotes, inventário e transferências."),
    WAREHOUSES("armazens", "Armazéns", "Armazéns e localizações."),
    CATEGORIES("categorias", "Categorias", "Famílias de artigos."),
    MOVEMENTS("movimentos", "Movimentos", "Histórico de movimentos comerciais."),
    MANUFACTURING("manufacturing", "Produção & Fabrico", "Fichas técnicas e ordens de produção.",
            profile -> profile.capabilities().contains(ActivityCapability.PRODUCTION)),
    FLEET("fleet", "Gestão de Frotas", "Viaturas, manifestos e combustível.",
            profile -> profile.capabilities().contains(ActivityCapability.DELIVERIES)),
    ASSISTANT("assistente_ia", "Assistente de Gestão", "Perguntas e resumos sobre o negócio."),
    HR("hr", "Recursos Humanos", "Colaboradores, salários e férias."),
    QUALITY("quality", "Qualidade & HST", "Equipamento de protecção e segurança no trabalho.",
            profile -> profile == ActivityProfile.BLOCK_FACTORY),
    PERFORMANCE("desempenho", "Desempenho", "Metas e prémios de vendas.", profile -> false),
    CRM("crm", "CRM & Assistência", "Pedidos de assistência e folhas de obra.",
            profile -> profile == ActivityProfile.SERVICES),
    EXCEPTIONS("excepcoes", "Excepções", "Relatório anti-fraude."),
    RECURRING("recurring", "Avenças & Contratos", "Facturação mensal por contrato.",
            profile -> profile == ActivityProfile.SERVICES),
    ACCOUNTING("contabilidade", "Contabilidade", "Lançamentos, razão e balancete."),
    ASSETS("assets", "Activos & Património", "Bens da empresa e amortizações.", profile -> false),
    FORENSIC_AUDIT("auditoria_forense", "Auditoria Forense", "Registo de quem fez o quê.");

    private final String code;
    private final String label;
    private final String description;
    private final boolean optional;
    private final Predicate<ActivityProfile> suggested;

    /** Module suggested to every business. */
    MenuModule(String code, String label, String description) {
        this(code, label, description, false, profile -> true);
    }

    /** Optional module: suggested only to the sectors that use it. */
    MenuModule(String code, String label, String description, Predicate<ActivityProfile> suggested) {
        this(code, label, description, true, suggested);
    }

    MenuModule(String code, String label, String description, boolean optional, Predicate<ActivityProfile> suggested) {
        this.code = code;
        this.label = label;
        this.description = description;
        this.optional = optional;
        this.suggested = suggested;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public boolean optional() {
        return optional;
    }

    public List<ActivityProfile> suggestedProfiles() {
        return Arrays.stream(ActivityProfile.values()).filter(suggested).toList();
    }

    public static Optional<MenuModule> byCode(String code) {
        return Arrays.stream(values()).filter(module -> module.code.equals(code)).findFirst();
    }
}
