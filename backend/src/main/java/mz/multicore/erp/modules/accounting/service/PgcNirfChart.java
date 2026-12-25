package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.modules.accounting.model.AccountNature;

import java.util.List;

/**
 * Source chart of accounts: <b>PGC-NIRF</b> (Plano Geral de Contabilidade de Moçambique),
 * in the subset that a shop/grocery store actually uses.
 *
 * <p>It is not the complete official chart (which has hundreds of accounts): it is the subset that covers
 * what this ERP records: sales, purchases, VAT, cash, bank, customers, suppliers, inventory
 * and staff. The accountant adds the rest through the chart of accounts screen; the code structure
 * is the same, so nothing has to be redone.
 *
 * <p><b>Nature per account, not per class:</b> Customers (21) and Suppliers (22) are both
 * class 2 and have opposite natures. See {@code AccountClass.defaultNature()}.
 */
public final class PgcNirfChart {

    private PgcNirfChart() {}

    /** One line of the seeded chart. {@code postable} false = parent account, only aggregates. */
    public record Seed(String code, String name, AccountNature nature, boolean postable) {}

    /** Contas usadas pelos lançamentos automáticos — referidas por código, nunca por nome. */
    public static final String CAIXA = "1101";
    public static final String BANCO = "1201";
    public static final String CLIENTES = "2101";
    public static final String FORNECEDORES = "2201";
    public static final String IVA_LIQUIDADO = "2431";      // IVA a entregar ao Estado (vendas)
    public static final String IVA_DEDUTIVEL = "2432";      // IVA suportado (compras)
    public static final String IRPS_RETIDO = "2421";        // IRPS retido ao pessoal, a entregar
    public static final String INSS_A_ENTREGAR = "2451";    // segurança social, as duas quotas
    public static final String PESSOAL_REMUNERACOES = "2601";
    public static final String PESSOAL_OUTROS_DESCONTOS = "2602";
    public static final String MERCADORIAS = "3201";
    public static final String CMVMC = "6101";              // custo das mercadorias vendidas
    public static final String CUSTOS_PESSOAL = "6301";
    public static final String ENCARGOS_PESSOAL = "6302";   // Employer INSS: company cost
    public static final String VENDAS = "7101";
    public static final String OUTROS_PROVEITOS_OPERACIONAIS = "7501";
    public static final String PRODUTOS_ACABADOS = "3401";
    public static final String AMORTIZACOES_ACUMULADAS = "2801";
    public static final String FROTA_COMBUSTIVEIS = "6221";
    public static final String FROTA_CONSERVACAO = "6222";   // fleet maintenance (V184)
    public static final String DEPRECIACAO_EXERCICIO = "6501";
    public static final String VARIACAO_PRODUCAO = "7301";
    public static final String RESULTADOS_TRANSITADOS = "5901"; // offsetting account for the opening inventory
    public static final String FSE = "6201";                    // fornecimentos e serviços de terceiros
    public static final String EXCHANGE_LOSS = "6601";          // diferenças de câmbio desfavoráveis
    public static final String EXCHANGE_GAIN = "7601";          // diferenças de câmbio favoráveis
    public static final String FALTAS_CAIXA = "6801";           // till shortages at close (V186); surpluses go to 7501

    public static List<Seed> accounts() {
        return List.of(
                // Classe 1 — Meios circulantes financeiros
                new Seed("1", "Meios circulantes financeiros", AccountNature.DEVEDORA, false),
                new Seed("11", "Caixa", AccountNature.DEVEDORA, false),
                new Seed(CAIXA, "Caixa geral", AccountNature.DEVEDORA, true),
                new Seed("12", "Depósitos à ordem", AccountNature.DEVEDORA, false),
                new Seed(BANCO, "Banco — conta à ordem", AccountNature.DEVEDORA, true),

                // Classe 2 — Terceiros
                new Seed("2", "Terceiros", AccountNature.DEVEDORA, false),
                new Seed("21", "Clientes", AccountNature.DEVEDORA, false),
                new Seed(CLIENTES, "Clientes — conta corrente", AccountNature.DEVEDORA, true),
                new Seed("22", "Fornecedores", AccountNature.CREDORA, false),
                new Seed(FORNECEDORES, "Fornecedores — conta corrente", AccountNature.CREDORA, true),
                new Seed("24", "Estado e outros entes públicos", AccountNature.CREDORA, false),
                new Seed("242", "Retenções de impostos sobre rendimentos", AccountNature.CREDORA, false),
                new Seed(IRPS_RETIDO, "IRPS retido ao pessoal", AccountNature.CREDORA, true),
                new Seed("243", "Imposto sobre o valor acrescentado", AccountNature.CREDORA, false),
                new Seed(IVA_LIQUIDADO, "IVA liquidado (vendas)", AccountNature.CREDORA, true),
                new Seed(IVA_DEDUTIVEL, "IVA dedutível (compras)", AccountNature.DEVEDORA, true),
                new Seed("245", "Contribuições para a segurança social", AccountNature.CREDORA, false),
                new Seed(INSS_A_ENTREGAR, "INSS a entregar", AccountNature.CREDORA, true),
                new Seed("26", "Pessoal", AccountNature.CREDORA, false),
                new Seed(PESSOAL_REMUNERACOES, "Remunerações a pagar", AccountNature.CREDORA, true),
                new Seed(PESSOAL_OUTROS_DESCONTOS, "Outros descontos ao pessoal", AccountNature.CREDORA, true),
                new Seed("28", "Amortizações acumuladas", AccountNature.CREDORA, false),
                new Seed(AMORTIZACOES_ACUMULADAS, "Amortizações acumuladas de activos tangíveis", AccountNature.CREDORA, true),

                // Classe 3 — Existências
                new Seed("3", "Existências", AccountNature.DEVEDORA, false),
                new Seed("32", "Mercadorias", AccountNature.DEVEDORA, false),
                new Seed(MERCADORIAS, "Mercadorias em armazém", AccountNature.DEVEDORA, true),
                new Seed("34", "Produtos acabados e intermédios", AccountNature.DEVEDORA, false),
                new Seed(PRODUTOS_ACABADOS, "Produtos acabados em armazém", AccountNature.DEVEDORA, true),

                // Classe 5 — Capital
                new Seed("5", "Capital, reservas e resultados transitados", AccountNature.CREDORA, false),
                new Seed("51", "Capital social", AccountNature.CREDORA, false),
                new Seed("5101", "Capital social", AccountNature.CREDORA, true),
                new Seed("59", "Resultados transitados", AccountNature.CREDORA, false),
                new Seed(RESULTADOS_TRANSITADOS, "Resultados transitados", AccountNature.CREDORA, true),

                // Classe 6 — Custos e perdas
                new Seed("6", "Custos e perdas", AccountNature.DEVEDORA, false),
                new Seed("61", "Custo das mercadorias vendidas e matérias consumidas", AccountNature.DEVEDORA, false),
                new Seed(CMVMC, "Custo das mercadorias vendidas", AccountNature.DEVEDORA, true),
                new Seed("62", "Fornecimentos e serviços de terceiros", AccountNature.DEVEDORA, false),
                new Seed("6201", "Fornecimentos e serviços de terceiros", AccountNature.DEVEDORA, true),
                new Seed(FROTA_COMBUSTIVEIS, "Combustíveis e lubrificantes da frota", AccountNature.DEVEDORA, true),
                new Seed(FROTA_CONSERVACAO, "Conservação e reparação da frota", AccountNature.DEVEDORA, true),
                new Seed("63", "Custos com o pessoal", AccountNature.DEVEDORA, false),
                new Seed(CUSTOS_PESSOAL, "Remunerações do pessoal", AccountNature.DEVEDORA, true),
                new Seed(ENCARGOS_PESSOAL, "Encargos sobre remunerações (INSS patronal)",
                        AccountNature.DEVEDORA, true),
                new Seed("65", "Amortizações do exercício", AccountNature.DEVEDORA, false),
                new Seed(DEPRECIACAO_EXERCICIO, "Amortizações e depreciações do exercício", AccountNature.DEVEDORA, true),
                // 66/6601 and 76/7601: companies that already had a chart receive them through migration V142.
                new Seed("66", "Custos financeiros", AccountNature.DEVEDORA, false),
                new Seed(EXCHANGE_LOSS, "Diferenças de câmbio desfavoráveis", AccountNature.DEVEDORA, true),
                // 68/6801: companies that already had a chart receive them through migration V186.
                new Seed("68", "Outros custos operacionais", AccountNature.DEVEDORA, false),
                new Seed(FALTAS_CAIXA, "Faltas de caixa", AccountNature.DEVEDORA, true),

                // Classe 7 — Proveitos e ganhos
                new Seed("7", "Proveitos e ganhos", AccountNature.CREDORA, false),
                new Seed("71", "Vendas", AccountNature.CREDORA, false),
                new Seed(VENDAS, "Vendas de mercadorias", AccountNature.CREDORA, true),
                new Seed("72", "Prestações de serviços", AccountNature.CREDORA, false),
                new Seed("7201", "Prestações de serviços", AccountNature.CREDORA, true),
                new Seed("73", "Variação de produção", AccountNature.CREDORA, false),
                new Seed(VARIACAO_PRODUCAO, "Variação da produção industrial", AccountNature.CREDORA, true),
                new Seed("75", "Outros proveitos operacionais", AccountNature.CREDORA, false),
                new Seed(OUTROS_PROVEITOS_OPERACIONAIS, "Outros proveitos operacionais",
                        AccountNature.CREDORA, true),
                new Seed("76", "Proveitos financeiros", AccountNature.CREDORA, false),
                new Seed(EXCHANGE_GAIN, "Diferenças de câmbio favoráveis", AccountNature.CREDORA, true),

                // Classe 8 — Resultados
                new Seed("8", "Resultados", AccountNature.CREDORA, false),
                new Seed("81", "Resultados operacionais", AccountNature.CREDORA, false),
                new Seed("8101", "Resultados operacionais", AccountNature.CREDORA, true));
    }
}
