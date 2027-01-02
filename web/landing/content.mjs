/**
 * Public page content: data only, no markup (docs/LANDING_SPEC.md). render.mjs turns it into web/index.html.
 * Every claim here must be true today: features that are not live (e.g. mobile money) stay out until they are.
 */
export const CONTENT = {
  contact: {
    whatsapp: '258847750120',
    phoneDisplay: '+258 84 775 0120',
    email: 'mirandamaunze122@gmail.com',
    address: 'Rua do Comércio, Machava Sede, Maputo',
    whatsappMessage: 'Olá, gostaria de uma demonstração do Multicore ERP.',
    emailSubject: 'Demonstração do Multicore ERP',
  },
  heroPhrases: ["num só sistema.", "do caixa ao stock.", "em qualquer lugar.", "seguro e organizado.", "sempre actualizado."],
  heroTicks: ["IVA e SAF-T", "Várias empresas e lojas", "Em português, em meticais"],
  modules: [
    { icon: "cart", title: "Vendas e caixa (POS)", text: "Venda rápida ao balcão, talões, vários meios de pagamento, fecho cego de caixa e Relatório Z." },
    { icon: "receipt", title: "Facturação", text: "Facturas, recibos, notas de crédito e débito, cotações e encomendas de clientes." },
    { icon: "cube", title: "Stock e armazéns", text: "Vários armazéns, transferências, lotes e validades, inventário físico e alertas de esgotados." },
    { icon: "truck", title: "Compras e fornecedores", text: "Encomendas, recepção de mercadoria, contas a pagar e antiguidade de saldos." },
    { icon: "banknotes", title: "Tesouraria", text: "Caixa e bancos, pagamentos e recebimentos, reconciliação bancária e adiantamentos." },
    { icon: "calculator", title: "Contabilidade", text: "Plano de contas, lançamentos, orçamentos e relatórios contabilísticos." },
    { icon: "users", title: "Recursos humanos", text: "Colaboradores, salários e recibos, férias, contratos e área pessoal de cada colaborador." },
    { icon: "building", title: "Multiempresa", text: "Várias empresas e lojas no mesmo sistema, cada uma com os seus dados e permissões." },
  ],
  sectors: ["Talho e báscula", "Vasilhame", "Produção e fabrico", "Obras", "Gestão de frotas", "Consignação e rota de distribuição", "Loja online", "CRM e assistência técnica"],
  security: [
    { icon: "lock", title: "Ligação cifrada", text: "Todo o tráfego entre a loja, o navegador e o servidor passa por HTTPS." },
    { icon: "key", title: "Verificação em dois passos", text: "Código no telemóvel para entrar, obrigatório para administradores." },
    { icon: "shield", title: "Permissões por perfil", text: "Cada utilizador vê e faz só o que a sua função permite: caixa, gestão, contabilidade." },
    { icon: "cloud", title: "Cópias de segurança diárias", text: "Cifradas e guardadas também fora do servidor, com ensaios de reposição." },
    { icon: "audit", title: "Registo de alterações", text: "Quem fez o quê e quando. Reimpressões de documentos exigem autorização." },
  ],
  steps: [
    { title: "Fale connosco", text: "Por WhatsApp, telefone ou email. Conte-nos como funciona o seu negócio." },
    { title: "Veja uma demonstração", text: "Mostramos o sistema a trabalhar com casos parecidos com os seus." },
    { title: "Comece a trabalhar", text: "Configuramos consigo as empresas, os produtos e os utilizadores." },
  ],
  posPoints: ["Leitor de código de barras e pesquisa de produtos", "Vendas em espera, devoluções e descontos por linha", "Impressora de talões e gaveta de dinheiro", "Fecho de caixa com Relatório Z"],
  pains: [
    { before: "Vendas apontadas num caderno e somadas à mão no fim do dia.", after: "Cada venda registada no caixa, com talão e total do dia à vista." },
    { before: "Diferenças no caixa que ninguém consegue explicar.", after: "Fecho cego de caixa e Relatório Z, operador a operador." },
    { before: "O stock do sistema não bate com o da prateleira.", after: "Entradas, saídas e transferências com alertas de esgotados." },
    { before: "Folhas de Excel para o IVA e para o contabilista.", after: "IVA, SAF-T e contabilidade a partir das mesmas vendas." },
  ],
  flowSale: { label: "Venda no caixa", item: "2 × Arroz 5 kg", total: "1 300,00 MT" },
  flow: [
    { icon: "cube", title: "Stock", text: "Saem 2 unidades do armazém da loja." },
    { icon: "banknotes", title: "Tesouraria", text: "Entram 1 300,00 MT no caixa." },
    { icon: "calculator", title: "Contabilidade", text: "Lançamento da venda e do IVA." },
    { icon: "receipt", title: "Relatórios", text: "Vendas do dia e produtos mais vendidos." },
  ],
  faq: [
    { q: "Preciso de instalar alguma coisa?", a: "No balcão usa-se o programa da loja, em Windows, ligado à impressora de talões, à gaveta e ao leitor de código de barras. A gestão, os relatórios e as aprovações abrem no navegador, em qualquer computador ou telemóvel, sem instalar nada." },
    { q: "Serve para várias lojas ou empresas?", a: "Sim. Várias empresas e lojas no mesmo sistema, cada uma com os seus dados, armazéns e utilizadores." },
    { q: "Emite facturas com IVA e o ficheiro SAF-T?", a: "Sim. Facturas, recibos, notas de crédito e débito com IVA, e a exportação do ficheiro SAF-T." },
    { q: "Cada funcionário vê tudo?", a: "Não. Cada utilizador tem um perfil, e só vê e faz o que a sua função permite: caixa, stock, gestão ou contabilidade." },
    { q: "Os dados da minha empresa ficam seguros?", a: "A ligação é cifrada, a entrada pode exigir um código no telemóvel e há cópias de segurança diárias, cifradas e guardadas também fora do servidor." },
    { q: "Como começamos?", a: "Fale connosco por WhatsApp, telefone ou email. Mostramos o sistema a trabalhar e configuramos consigo as empresas, os produtos e os utilizadores." },
  ],
  // Real customers only, with their permission: { quote, name, role, company }. The section stays out while this is empty.
  testimonials: [],
  people: [
    { photo: "cashier", alt: "Operadora de caixa a registar uma venda no balcão", title: "No balcão", text: "Vendas rápidas, talão impresso e caixa fechado sem diferenças." },
    { photo: "business", alt: "Empresária a preparar encomendas ao computador", title: "No stock", text: "Entradas, saídas, transferências e alertas de esgotados." },
    { photo: "management", alt: "Gestora a trabalhar no computador e no telemóvel", title: "Na gestão", text: "Relatórios e aprovações no computador ou no telemóvel." },
    { photo: "team", alt: "Equipa numa reunião de trabalho", title: "Na equipa", text: "Vários utilizadores, cada um com as suas permissões." },
  ],
};
