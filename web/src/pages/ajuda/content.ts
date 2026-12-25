/**
 * Conteúdo do Guia rápido (ajuda integrada). Só texto: a página escolhe o que mostrar conforme os módulos do perfil.
 * Os nomes dos botões são os do ecrã (os mesmos que os agentes de teste usam) — ao mudar um botão, mudar aqui também.
 */
export interface GuideTip { title: string; text: string }
export interface GuideTopic { card: string; steps: string[] }

/** Regras que valem em todas as páginas (WEB_UI_CONSISTENCY_SPEC). */
export const BASICS: GuideTip[] = [
  { title: 'Menu e pesquisa', text: 'O menu à esquerda mostra os módulos do seu perfil; marque os que usa mais com a estrela. Ctrl K abre a pesquisa para saltar para qualquer página.' },
  { title: 'Tabelas e acções', text: 'Clique numa linha para a seleccionar. As acções dessa linha (editar, aprovar, imprimir…) estão no botão "Acções" por cima da tabela.' },
  { title: 'Ver detalhes', text: 'Duplo clique na linha, ou "Acções › Ver detalhes", abre a ficha completa — num documento, com os artigos e os totais.' },
  { title: 'Formulários', text: 'Os campos com * são obrigatórios. "Cancelar" fecha sem gravar; o botão à direita grava. Os erros aparecem no canto do ecrã, em português.' },
  { title: 'Artigos', text: 'Pesquise, bipe o código de barras ou use "Adicionar linha". Se o artigo já estiver na lista, a quantidade é somada à mesma linha.' },
  { title: 'Empresa, tema e conta', text: 'No topo troca de empresa e muda o tema (claro/escuro). No seu nome, à direita: o seu perfil, a senha e Sair.' },
];

/** Passos principais de cada módulo (o card é o da rota: /comercial, /stock…). */
export const TOPICS: GuideTopic[] = [
  { card: 'dashboard', steps: ['Resumo do dia: vendas, valores a receber, stock em alerta e pendentes.', 'Mude o período no topo para comparar com dias ou meses anteriores.'] },
  { card: 'pos', steps: ['"Abrir Caixa" e indique o dinheiro inicial na gaveta.', 'Bipe ou pesquise os artigos; ajuste a quantidade na lista.', '"Finalizar Venda (F10)", escolha o pagamento e confirme.', 'No fim do dia, "Fechar Caixa (F12)" e conte o dinheiro.'] },
  { card: 'comercial', steps: ['Cotação: "Nova Cotação" › cliente e artigos › "Guardar Cotação" (fica em Rascunho) › "Marcar como enviada". Aceite pelo cliente: seleccione-a › "Converter em Encomenda" (botão ao lado de Acções).', 'Fatura: "Nova Fatura" › cliente e artigos › "Emitir Fatura". Imprimir: Acções › "Imprimir PDF".', 'Receber: seleccione a fatura › "Liquidar (RC)" (ao lado de Acções) e indique o valor.', 'Devolução ou correcção: separador Notas de Crédito › "Emitir Nota".'] },
  { card: 'compras', steps: ['"Nova Encomenda" ao fornecedor › armazém e artigos › "Emitir Encomenda".', 'Quando a mercadoria chega: seleccione a encomenda › Acções › "Receber" — entra no stock.', 'Fatura do fornecedor: "Registar Compra". O que falta pagar está em Contas a Pagar.'] },
  { card: 'stock', steps: ['"Registar Produto": código, nome, preço, IVA e embalagens por caixa.', 'Mover entre armazéns: "Nova Transferência" › "Guardar Rascunho" › aprovar, despachar e receber no destino.', 'Contagem: Inventário Físico › "Nova Sessão" › contar › "Fechar e Acertar".', 'Partidos ou estragados: "Registar Quebra".'] },
  { card: 'clientes', steps: ['"Novo Cliente": nome, NUIT, contactos, prazo de pagamento e limite de crédito.', 'Seleccione o cliente › Acções › "Ver Ficha" ou "Editar".', 'Dívidas e extracto: separadores Risco de Crédito e Conta Corrente.'] },
  { card: 'approvals', steps: ['Aqui chegam os documentos acima dos limites (ex.: desconto acima de 10%).', 'Seleccione o pedido › Acções › "Decidir" › Aprovar, ou Rejeitar com o motivo.'] },
  { card: 'hr', steps: ['"Novo colaborador" e depois "Novo contrato".', 'Salários: "Gerar recibo" › aprovar › "Pagar".', 'Férias e faltas: aprove os pedidos nos separadores Férias e Faltas.'] },
  { card: 'meu-perfil', steps: ['Consulte os seus recibos de salário e o saldo de férias.', '"Pedir férias" › datas de início e fim › "Enviar pedido". Recebe aviso quando for decidido.'] },
  { card: 'contabilidade', steps: ['"Novo Lançamento": o débito tem de ser igual ao crédito.', 'No fim do mês, "Fechar Mês" bloqueia novos lançamentos nesse mês; "Reabrir" se for preciso corrigir.', 'Balancete, razão e demonstrações no separador Demonstrações.'] },
  { card: 'financeiro', steps: ['Saldos de bancos e caixa, reconciliação bancária, câmbios e previsão de tesouraria.'] },
  { card: 'fiscal', steps: ['Apuramento do IVA do período, retenções e exportação SAF-T para a Autoridade Tributária.'] },
  { card: 'config', steps: ['Utilizadores: "Novo Utilizador" com o perfil (Gestor, Vendedor, Colaborador). No primeiro acesso a pessoa troca a senha.', 'Dados da empresa, cópias de segurança, licença e integrações.'] },
  { card: 'notifications', steps: ['Avisos do sistema: stock baixo, validades, aprovações e pedidos que precisam de si.'] },
];
