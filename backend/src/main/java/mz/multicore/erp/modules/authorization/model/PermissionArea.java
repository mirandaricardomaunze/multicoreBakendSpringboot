package mz.multicore.erp.modules.authorization.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import static mz.multicore.erp.modules.authorization.model.PermissionAction.APPROVE;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.CANCEL;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.CREATE;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.EXPORT;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.GRANT_CREDIT;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.UPDATE;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.VIEW;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.VIEW_ALL;

/**
 * The parts of the ERP a role is granted separately: the rows of the permission matrix. Every area but
 * {@link #DOCUMENTS} can be viewed; the constants list the other actions that exist in it. Keys are stored with the
 * roles, so an existing key never changes.
 */
public enum PermissionArea {

    DASHBOARD("dashboard", "Painel operacional"),

    // Sales
    CLIENTS("clients", "Clientes", CREATE, UPDATE, CANCEL, EXPORT, GRANT_CREDIT),
    CRM("crm", "CRM e assistência", CREATE, UPDATE, CANCEL),
    /** Opens no route: widens what quotations, orders, invoices and POS sales show to the documents of every user. */
    DOCUMENTS("documents", "Documentos de venda", EnumSet.of(VIEW_ALL)),
    QUOTATIONS("quotations", "Cotações", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    ORDERS("orders", "Encomendas", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    INVOICES("invoices", "Faturas", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    CREDIT_NOTES("creditNotes", "Notas de crédito", CREATE, CANCEL, APPROVE, EXPORT),
    DEBIT_NOTES("debitNotes", "Notas de débito", CREATE, CANCEL, APPROVE, EXPORT),
    DELIVERY_GUIDES("deliveryGuides", "Guias de remessa", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    RECEIPTS("receipts", "Recibos", CREATE, CANCEL, EXPORT),
    RECEIVABLES("receivables", "Contas a receber", CREATE, UPDATE, EXPORT),
    ADVANCES("advances", "Sinais e adiantamentos", CREATE, UPDATE, CANCEL),
    RECURRING_CONTRACTS("recurringContracts", "Contratos recorrentes", CREATE, UPDATE),
    PROJECTS("projects", "Projectos de clientes", CREATE, UPDATE, CANCEL),
    CUSTOM_ORDERS("customOrders", "Encomendas por medida", CREATE, UPDATE),
    CONSIGNMENTS("consignments", "Consignações", CREATE, UPDATE),
    PICKUPS("pickups", "Levantamentos", CREATE, UPDATE, CANCEL),
    PROMOTIONS("promotions", "Promoções", CREATE, UPDATE),
    PRICE_LISTS("priceLists", "Listas de preços", UPDATE, CANCEL),
    POS("pos", "POS e caixa", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    COMMERCIAL_MOVEMENTS("commercialMovements", "Movimentos comerciais", EXPORT),
    CUSTOMER_PORTAL("customerPortal", "Portal do cliente"),

    // Products, stock and purchases
    PRODUCTS("products", "Produtos e categorias", CREATE, UPDATE, CANCEL, EXPORT),
    INVENTORY("inventory", "Stock e armazéns", CREATE, UPDATE, EXPORT),
    STOCK_MOVEMENTS("stockMovements", "Movimentos de stock", CREATE, EXPORT),
    STOCK_COUNTS("stockCounts", "Contagens de stock", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    STOCK_TRANSFERS("stockTransfers", "Transferências de stock", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    STOCK_WASTE("stockWaste", "Quebras de stock", CREATE, APPROVE, EXPORT),
    EXPIRY("expiry", "Validades", CREATE, UPDATE),
    BULK_STOCK("bulkStock", "Stock a granel", CREATE, UPDATE, APPROVE),
    WEIGHBRIDGE("weighbridge", "Báscula", CREATE, UPDATE),
    RETURNABLES("returnables", "Vasilhame", CREATE, UPDATE),
    BUTCHERY("butchery", "Desmancha de carcaças", CREATE, UPDATE, CANCEL),
    PURCHASES("purchases", "Compras", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    SUPPLIERS("suppliers", "Fornecedores", CREATE, UPDATE, EXPORT),
    /** Purchase costs, margins and stock valuation, on any screen that shows them. */
    COSTS("costs", "Custos e margens"),

    // Production and operations
    RECIPES("recipes", "Fichas de produção", CREATE, UPDATE),
    MANUFACTURING("manufacturing", "Ordens de produção", CREATE, UPDATE, CANCEL),
    PRODUCTION_PLANS("productionPlans", "Planos de produção", CREATE, UPDATE),
    FLEET("fleet", "Frota", CREATE, UPDATE),
    PROTECTIVE_EQUIPMENT("protectiveEquipment", "Equipamento de protecção", CREATE, UPDATE, EXPORT),
    ASSETS("assets", "Activos", CREATE, UPDATE),

    // Finance and people
    FINANCE("finance", "Tesouraria", CREATE, UPDATE, CANCEL, EXPORT),
    ACCOUNTING("accounting", "Contabilidade", CREATE, UPDATE, CANCEL, EXPORT),
    FISCAL("fiscal", "Impostos e retenções", CREATE, UPDATE, CANCEL, EXPORT),
    EMPLOYEES("employees", "Funcionários", CREATE, UPDATE, CANCEL, EXPORT),
    ATTENDANCE("attendance", "Assiduidade e férias", CREATE, UPDATE, CANCEL, APPROVE),
    PAYROLL("payroll", "Salários", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    OCCUPATIONAL_HEALTH("occupationalHealth", "Saúde ocupacional", CREATE, UPDATE),
    PERFORMANCE("performance", "Metas e prémios", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),

    // Management and administration
    APPROVALS("approvals", "Fila de aprovações", APPROVE),
    REPORTS("reports", "Relatórios", EXPORT),
    EXCEPTIONS("exceptions", "Relatório de excepções", EXPORT),
    AI_ASSISTANT("aiAssistant", "Assistente de IA", CREATE, UPDATE, CANCEL, APPROVE, EXPORT),
    AUDIT("audit", "Auditoria", EXPORT),
    PERMISSION_DENIALS("permissionDenials", "Recusas de permissão"),
    SUPPORT("support", "Pedidos de suporte", CREATE),
    BUSINESS_UNITS("businessUnits", "Unidades de negócio", CREATE, UPDATE),
    COMPANY_SETTINGS("companySettings", "Configurações da empresa", UPDATE),
    DOCUMENT_SETTINGS("documentSettings", "Modelos de documentos", UPDATE),
    EXCHANGE_RATES("exchangeRates", "Moedas e câmbios", CREATE, UPDATE),
    ONLINE_SHOP("onlineShop", "Loja online", UPDATE),
    SUBSCRIPTION("subscription", "Subscrição", UPDATE),
    USERS("users", "Utilizadores", CREATE, UPDATE),
    ROLES("roles", "Perfis", CREATE, UPDATE, CANCEL),
    INTEGRATIONS("integrations", "Integrações", CREATE, UPDATE, CANCEL),
    DATA_IMPORT("dataImport", "Importação de dados", CREATE),
    BACKUP("backup", "Cópias de segurança", CREATE);

    private final String key;
    private final String label;
    private final Set<PermissionAction> actions;

    PermissionArea(String key, String label, PermissionAction... besidesView) {
        this(key, label, EnumSet.of(VIEW, besidesView));
    }

    PermissionArea(String key, String label, Set<PermissionAction> actions) {
        this.key = key;
        this.label = label;
        this.actions = Collections.unmodifiableSet(actions);
    }

    /** Stable identifier, the first half of a permission key. */
    public String key() {
        return key;
    }

    /** Text shown to the user. */
    public String label() {
        return label;
    }

    /** The actions that exist in this area, in matrix order. */
    public Set<PermissionAction> actions() {
        return actions;
    }

    /** Whether the area opens nothing to a company's own role: managing users and roles is never granted by a role. */
    public boolean isAdministratorOnly() {
        return this == USERS || this == ROLES;
    }
}
