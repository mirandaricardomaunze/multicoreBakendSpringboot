/**
 * Kit de UI partilhado — transposição para a web dos componentes do desktop
 * (manager/desktop/.../gui/components: ModernButton, ModernPanel, KpiCard, DocumentTable/TableFilter,
 *  ModernFormDialog, ModernMessageDialog, InlineFeedbackPanel, styleTabbedPaneMulticore).
 *
 * Regras (manager/docs/UI_DESIGN_SYSTEM.md e specs UI_*):
 *  - campos e botões partilham a altura canónica (38 px no Padrão — `h-control`);
 *  - tabelas vivem dentro do cartão: filtros/acções no topo, paginação/contagem no rodapé (Table-Card Containment);
 *  - linhas com coluna "Estado" ganham um tom subtil da cor semântica (COR_ESTADO_LINHAS_SPEC);
 *  - KPIs: faixa compacta por omissão, `hero` só em painéis; a cor da faixa só aparece num alerta (KPI_FAIXA_COMPACTA_SPEC);
 *  - abas com linha de acento violeta de 3 px (MULTICORE_UI_POLISH_SPEC);
 *  - diálogos com cabeçalho temático e badge colorido (ModernFormDialog); destrutivos a vermelho com verbo explícito;
 *  - abaixo de `md`, tabelas viram lista de cartões e diálogos ocupam o ecrã (folha inferior).
 * Nunca usar <button>/<input> crus nem window.confirm nas páginas.
 *
 * Um ficheiro por responsabilidade (docs/WEB_ARCHITECTURE_SPEC.md §4); este índice só reexporta.
 * Regras de uso: docs/WEB_UI_CONSISTENCY_SPEC.md — verificadas por `npm run harness`.
 */
export * from './tokens';
export * from './button';
export * from './fields';
export * from './choice';
export * from './filters';
export * from './layout';
export * from './tabs';
export * from './status';
export * from './feedback';
export * from './table';
export * from './dialogs';
export * from './menu';
export * from './details';
export * from './reveal';
export * from './toaster';
