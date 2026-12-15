# Histórico de tasks/current.md até 2026-12-15

Cópia integral do ficheiro antes da limpeza de 2026-12-15. As decisões permanentes 27 a 64
ficam aqui como registo; a regra viva está em cada SPEC e harness indicado.

---

# Tarefa actual

Estado: **estabilização para produção**
Actualizado em: 2026-11-29
Histórico: [até 2026-10-31](archive/current-history-through-2026-10-31.md) ·
[até 2026-10-10](archive/current-history-through-2026-10-10.md)

Este ficheiro contém apenas o contexto necessário para continuar o trabalho actual. Resultados
concluídos devem ser movidos para `tasks/archive/` no fecho de cada fase.

## Trabalho activo

- Alteração de encomendas já com o armazém em 2026-12-05 (`6b72da90`): regras do dono do
  negócio. Encomenda de cliente em `IN_SEPARATION`/`SEPARATED` é alterável só por gestor,
  mantém o número, volta a `IN_SEPARATION` e gera folha de ajuste (V185,
  `SEPARATION_AMENDED`); faturadas continuam bloqueadas (NC/ND). Encomenda a fornecedor com
  recepção parcial: gestor altera o que falta receber, nunca abaixo do recebido. Ver
  `docs/ORDER_EDITOR_SPEC.md` e `docs/EDITABLE_DOCUMENT_EDITORS_SPEC.md`.
- Grafo profissional de entrega em `tasks/graph.yaml`, governado por
  `docs/DELIVERY_GRAPH_SPEC.md`. O `DeliveryGraphHarnessTest` valida dependências, ciclos, estados e
  evidências e gera `backend/target/delivery-graph-report.md` com trabalho executável e bloqueios.
- Migração transversal dos comentários e Javadocs de código para inglês profissional, conforme
  `docs/CODE_COMMENT_LANGUAGE_SPEC.md`. A regra canónica já foi alterada; o legado deve ser revisto
  por domínio, preservando conhecimento fiscal e operacional e removendo comentários redundantes.
- Sectores de actividade (talho, padaria, estaleiro e outros) em `docs/SECTORES_ACTIVIDADE_SPEC.md`,
  aprovada em 2026-11-08. F1 feita (perfil de actividade, unidades de medida, tabelas de preço; V112),
  ainda por rever visualmente no desktop. F2 em curso: material por levantar (talão LV, V120) e granel por
  medição (V121) feitos; faltam unidade nas linhas, obras, frete, adiantamentos e contingência das guias.
  SA-C01 fechado em 2026-11-17: o perfil esconde menus e funcionalidades, o servidor recusa trabalho novo
  fora do perfil (`ActivityCapabilityPolicy`) e cada perfil novo traz as suas categorias.
- Registo profissional de empresas pelo superadmin em `docs/EMPRESA_CADASTRO_PROFISSIONAL_SPEC.md`:
  perfil legal/fiscal/morada (V113), registo atómico com administrador, assinatura e banco, assistente
  em passos. Corrigido o registo de empresa partido desde `513a0ad`. Falta a verificação ao vivo (CP-50..54).
- Sem fase de código em curso. Paridade PostgreSQL e formato numérico concluídos e integrados em
  `main`; ver `docs/POSTGRES_SCHEMA_PARITY_SPEC.md` e `docs/FORMATO_NUMERICO_SPEC.md`.
- Design do ecrã POS revisto em `docs/POS_DESIGN_ECRA_SPEC.md`. A balança real continua sem driver de
  porta série: só existe simulação.
- POS antes do piloto em `docs/POS_PRE_PILOTO_SPEC.md`: simulação de pagamento móvel desligada,
  venda suspensa, cliente limpo entre vendas e desconto F5 corrigido. Faltam o operador M-Pesa/e-Mola,
  a balança e a gaveta.
- Apresentação do Painel Inicial em `docs/DASHBOARD_APRESENTACAO_SPEC.md`.
- Auditoria de faturas, notas, guias e encomendas em `docs/COMERCIAL_DOCUMENTOS_AUDITORIA_SPEC.md`, com decisões em aberto.
- Segurança antes de produção em `docs/SEGURANCA_CONTAS_E_SEGREDOS_SPEC.md` (SC-25 a SC-32): código
  2FA de uso único, senhas de demonstração substituídas, backups antigos e lógicos cifrados. No VPS,
  correr `scripts/validar-producao.sh` antes de receber dados reais.
  Comparação de conteúdo e restauro PostgreSQL isolado validados; ver
  `tasks/archive/2026-11-01-backup-content-verification.md`.
- Em 2026-10-31 o responsável confirmou que não existe base PostgreSQL real, por isso as migrações
  V66, V76, V89 e V96 puderam ser corrigidas no próprio ficheiro.

## Bloqueios antes de produção

- XSD oficial da AT-MZ para validar o SAF-T (`docs/FISCAL_SAFT_VALIDACAO_SPEC.md`).
- Homologação por jurista da conformidade legal e do contrato de licença.
- Execução assinada de `docs/GUIA_ACEITACAO_LOJA.md` numa loja piloto.
- Carga no VPS de produção (`docs/CARGA_POSTGRES_SPEC.md`): 2026-12-10 40 postos sem erros (CG-10/11);
  2026-12-13 artigos diferentes, relatórios e webhooks (CG-12..14) sem erros, depois de corrigir CG-15
  (webhooks esgotavam o pool) e CG-16 (resumo POS a 500 em PostgreSQL). Único limite: 40 postos + 8 gestores
  dá p95 de 2,5 s nas vendas com 1 vCPU; acima de ~20 postos activos subir para 2 vCPU.
- Produção (2026-12-10): deploy automático com smoke OK; `validate-production` corre após cada deploy e
  às 08:00; `== PRODUCAO OK ==` (26/26) após o primeiro backup nocturno de 2026-12-10. Backup automático
  falhava desde 12-06 (permissões, corrigido); `offsite-backup` envia os `.dump.enc` para o R2 às 00:30 UTC;
  `ATTACHMENT_KEY` guardada fora do VPS pelo responsável. Primeiro envio para o R2 confirmado em 2026-12-11 (688 568 bytes, tamanho verificado).

## Decisões permanentes relevantes

36. **Módulos Desacoplados por Lookups (2026-11-13):**
    - Nenhum módulo lê o Repository de outro: leitura por `<Agregado>Lookup` no módulo dono, escrita pelo
      Service/CommandService dono, stock alheio só pelo ledger de movimentos.
    - SPEC em `docs/MODULE_DECOUPLING_SPEC.md`; baseline do CA-07 vazia (era 395) e imposta pelo
      `CleanArchitectureHarnessTest` e `ModuleDecouplingHarnessTest`. Feito pelo Ralph Loop (GOAL-001..005).
37. **KPIs compactos por cima de tabelas (2026-11-13):** `KpiCard.createGrid` é a faixa compacta (56 px);
    só os painéis de indicadores usam `createHeroGrid` (96 px). SPEC em `docs/KPI_FAIXA_COMPACTA_SPEC.md`,
    imposta pelo `KpiStripHarnessTest`.
38. **Caminho na topbar e menu recolhido (2026-11-13):** topbar `Módulo › Separador`; `tableCardTop` numa
    fila e sem título repetido; menu lateral recolhido abaixo de 1440 px salvo escolha do utilizador.
    SPEC em `docs/ECRA_CAMINHO_E_MENU_SPEC.md`, imposta pelo `ScreenChromeHarnessTest`.
39. **Separadores (2026-11-14):** "Mais ▾" em vez de setas, ícones sóbrios com destaque só no activo,
    último separador lembrado na janela principal. SPEC em `docs/SEPARADORES_SPEC.md`, imposta pelo
    `TabStripHarnessTest`.
40. **Tabelas consistentes (2026-11-14):** cabeçalho comum em todos os ecrãs com filtros (uma ou duas filas,
    filtros nunca esmagados); um só botão verde cheio, restantes de contorno, destrutivos com contorno
    vermelho; um só vocabulário de estados (`StatusTone`), estado continua texto colorido; rodapé igual.
    SPECs `docs/ECRA_CAMINHO_E_MENU_SPEC.md` e `docs/TABELAS_CONSISTENCIA_SPEC.md`.
41. **Escala tipográfica e diálogos temáticos (2026-11-14):** todo o texto usa um papel de `Typography`
    (8 tamanhos fechados); nenhum `JOptionPane` fora do `ModernMessageDialog`. SPEC em
    `docs/TIPOGRAFIA_ESCALA_SPEC.md`, imposta pelo `TypographyHarnessTest`.
42. **Validação no próprio campo (2026-11-15):** `throw FieldValidationException.of(campo, msg)` assinala o campo
    (borda vermelha, mensagem por baixo, cursor no campo). SPEC `docs/VALIDACAO_CAMPOS_SPEC.md`, `FieldValidationHarnessTest`.
43. **Tabela a carregar (2026-11-15):** o `loadAsync` central marca as tabelas da área; vazias mostram "A carregar…"
    em vez de "Sem registos.". SPEC `docs/ESTADO_CARREGAR_SPEC.md`, `TableLoadingStateHarnessTest`.
44. **Cores do cromo em três temas (2026-11-15):** `ThemeColors` com valores para claro, escuro e alto contraste;
    proibido `isLight() ? new Color(..) : new Color(..)`. SPEC `docs/CORES_TEMA_SPEC.md`, `ThemeColorsHarnessTest`.
45. **Densidade e espaçamentos (2026-11-15):** a densidade escala letra, altura dos campos e espaços (reconstrói a janela);
    margens só com `Spacing.*`. SPEC `docs/DENSIDADE_ESPACAMENTO_SPEC.md`, `DensitySpacingHarnessTest`.
46. **Memória do ecrã (2026-11-15):** colunas, ordem e ordenação por tabela (`TablePrefs`, "Repor colunas") e
    tamanho/posição da janela (`WindowPrefs`). SPEC `docs/MEMORIA_ECRA_SPEC.md`, `ScreenMemoryHarnessTest`.
47. **Mensagens de erro (2026-11-15):** "Não foi possível {acção}. {motivo}" via `UserErrors`; erros técnicos só no log.
    SPEC `docs/MENSAGENS_ERRO_SPEC.md`, `UserErrorsHarnessTest`.
48. **Teclado nos diálogos (2026-11-15):** Alt+letra automático e único por diálogo; tooltip como nome acessível.
    SPEC `docs/TECLADO_ACESSIBILIDADE_SPEC.md`, `KeyboardAccessHarnessTest`.
49. **Diálogos uniformes (2026-11-15):** moldura única `DialogChrome` (cabeçalho comum, rodapé à direita, verde em
    último); botões com papel `ButtonStyles.main/secondary/destructive`; Enter = botão verde, Esc = fechar
    (`DialogKeys`, nunca Enter numa acção destrutiva); nenhum diálogo maior do que o ecrã (`fitOnScreen`).
    SPEC `docs/TABELAS_CONSISTENCIA_SPEC.md` regras 10, 11, 13 e 14; `DialogButtonsHarnessTest`, `DialogFitHarnessTest`,
    `DialogChromeHarnessTest`.
50. **Separadores com nome curto e "Mais" inteiro (2026-11-14):** `TabShortNames` só muda o que se desenha
    (`getTitleAt` fica com o nome completo); "Mais" com 30 px e barra que pára no início de um separador.
    SPEC `docs/SEPARADORES_SPEC.md` (TAB-07 a TAB-10).
51. **Valores e datas nas células (2026-11-14):** `UiTableCellStyler.formatValue` formata negativos e sinal, alinha
    `un`/`kg` à direita e mostra datas ISO como dd/MM/yyyy. Regra 12, `TableValuesFormatHarnessTest`.
52. **Galeria visual (2026-11-16):** `VisualGalleryTest` (só com `-Dgallery=true`) guarda uma imagem de cada ecrã,
    separador e diálogo nos três temas, para rever o sistema inteiro sem clicar. SPEC `docs/GALERIA_VISUAL_SPEC.md`.
53. **Tabela vazia com o passo seguinte (2026-11-17):** "Sem cotações." + botão principal, derivados do cabeçalho do
    cartão; com filtros, "Nenhum resultado com estes filtros.". SPEC `docs/ESTADO_VAZIO_SPEC.md`.
54. **Ecrãs fora da regra (2026-11-17):** aparência com `SegmentedControl`, "Actualizar" nas listagens que não o tinham,
    seta das listas sem quadrado cinzento, Fecho Cego em português. SPEC `docs/ECRAS_FORA_DA_REGRA_SPEC.md`.
55. **Ortografia anterior ao Acordo (2026-11-17, decisão do responsável):** Actualizar, Seleccione, Activo; "Fatura" fica;
    sem inglês visível. `CONVENTIONS.md` §1, SPEC `docs/ORTOGRAFIA_SPEC.md`, `OrthographyHarnessTest`.
56. **Galeria ao vivo e polimento com dados reais (2026-11-29):** `LiveGalleryTest` fotografa a janela real contra um
    backend de revisão (`scripts/empresa-exemplo.py` + `scripts/galeria-dados.py`). Corrigido o que ela revelou: valores e
    plurais em bruto (FN-12/FN-13, `DisplayCounts`/`DisplayDurations`), auditoria toda em português (`AuditActionCatalog`),
    semente moçambicana, POS com 3 colunas e nomes em 2 linhas (PD-16/17), Painel sem "+100%" nem 100% inventado,
    botões de contorno de raiz, margem única dos módulos (ECR-12), cor dos KPIs só em alertas (KFC-08). SPEC `docs/GALERIA_VISUAL_SPEC.md`.
57. **Sessão expirada (2026-12-04):** um 401 com sessão avisa uma vez e volta ao login, em vez de "O servidor recusou
    o pedido" em todos os ecrãs. SPEC `docs/SESSAO_EXPIRADA_SPEC.md`.
58. **Revisão da galeria nos três temas (2026-12-05):** 378 imagens revistas e corrigidas (desactivados, spinners, formatos,
    botões principais, cortes). Registo em `docs/GALERIA_VISUAL_SPEC.md` §4.
59. **"Ver detalhes" limpo (2026-12-06, decisão do responsável):** sem cardinais nem jargão, valores como na tabela,
    histórico real (`GET /api/audit/logs/reference`) e exportação PDF. SPEC `docs/DETALHES_REGISTO_SPEC.md`.
60. **Recebimentos e métodos de pagamento (2026-12-06):** um só catálogo (`PaymentMethods`, "CASH" lê-se "Numerário") e um
    só formulário (`PaymentForm`). SPEC `docs/PAGAMENTOS_DIALOGO_SPEC.md`.
61. **Diálogos com o mesmo desenho e mensagens próprias (2026-12-06, decisão do responsável):** subtítulo próprio em todos
    os formulários; resultados com número, nome ou valor, sem "com sucesso". SPEC `docs/DIALOGOS_SPEC.md`.
62. **Ícones com cor, não cinzentos (2026-12-06, decisão do responsável):** cor semântica nos botões
    (`ButtonIconPalette`: apagar vermelho, gravar/exportar verde, restantes azul), cor do módulo no menu lateral, cor
    própria em separadores, menus, topbar e cartões KPI (KFC-09; a faixa continua só para alertas). Neutros só lupa,
    fechar, setas de paginação e Cancelar. Desactivado = cor da acção esbatida.
63. **Formulários que não cortam (2026-12-06):** `DialogChrome.frame` desliza o corpo quando não cabe (TC-16b); todas
    as observações usam `NotesArea` (NA-02). Validade do EPI editável (`expiryDate` opcional, QST-03b).
64. **Deploy e actualização dos postos (2026-12-10):** cada push à `main` com CI verde actualiza o VPS
    (`build.yml`, espera o backend `healthy` e corre `deploy-smoke.sh`). O instalador publica-se por Release +
    workflow `publish-installer` (opção `require` fixa a versão mínima). Desktop 1.0.2 publicado e exigido.
    Falha de login nunca mostra o endereço do servidor. SPEC `docs/DEPLOY_VPS_SPEC.md`.

35. **Painel Executivo com Tema e Modais Próprios:**
    - O painel abre no tema da aplicação e acompanha a troca de tema sem fechar.
    - Os modais (Metas, Vendedores) abrem sempre no tema actual do painel, na moldura `ExecutiveTvDialog`.
    - SPEC em `docs/SALA_DE_REUNIOES_TV_SPEC.md` §7 (ET-01 a ET-07); harness em `ExecutiveThemeConsistencyHarnessTest`.

34. **Circuito da Encomenda Validado no Backend:**
    - A faturação directa não aceita pedidos de separação. A conferência exige todas as linhas.
      A folha A4 é `POST`.
    - Faturar e aprovar uma guia respeitam as reservas de outros pedidos. Os estados estão no enum
      `OrderStatus`. Quem pede uma aprovação não a aprova (excepto ADMIN).
    - SPEC em `docs/COMERCIAL_DOCUMENTOS_AUDITORIA_SPEC.md`, "Circuito da encomenda". Harness em
      `OrderStatusTest`, `OrderStockAvailabilityTest`, `DeliveryGuideApprovalReservationTest`,
      `OrderSearchQueryHarnessTest` e `OrderPickingConferenciaHarnessTest`.
    - POS, fatura directa e cotação convertida também respeitam reservas (`SaleStockIssuer`).
    - Crédito: uma encomenda A4 aprovada por gerente ou ADMIN fatura mesmo acima do limite; a Green Lane não.
    - Carga POS repetida em 2026-11-07 (`docs/CARGA_POSTGRES_SPEC.md`): 12.252 vendas, 0 erros. Encontrou e
      corrigiu as corridas do "Consumidor Final" e da série FT na primeira venda do ano (CG-06, CG-07).

33. **Acções Sobre a Linha Seleccionada:**
    - Acções de tabela usam `TableFilter.selectedModelRow(table)`. Com filtro ou da 2.ª página em
      diante, 16 acções agiam sobre outro registo (utilizadores, contratos, contagens, POS, backups).
    - SPEC e harness em `docs/SELECCAO_LINHA_MODELO_SPEC.md` e `SelectedRowModelIndexHarnessTest`.

32. **Números Iguais ao Ecrã Fora da Tabela:**
    - Export PDF e painel de espreitar usam `CellText` (texto do renderer); PDFs e mensagens do
      backend usam `DisplayNumbers` em `contracts`. Nunca `toPlainString()` para pessoas.
    - O painel de espreitar recebe a linha do modelo: 26 ecrãs convertiam-na outra vez e, com filtro,
      mostravam outra linha.
    - SPEC e harness em `docs/FORMATO_NUMERICO_SPEC.md` (FN-07 a FN-11).

31. **Histórico POS com Entregue, Troco e Cliente Não Cadastrado:**
    - A venda já gravava tudo; o histórico mostrava "Consumidor Final" e não tinha o pagamento.
    - Comprador via `InvoiceDTO.buyerName()`; entregue e troco via `GET /api/pos/sales/payments`.
    - SPEC e harness em `docs/POS_HISTORICO_PAGAMENTO_CLIENTE_SPEC.md`, `PosSalePaymentQueryServiceTest`
      e `PosSalesHistoryPaymentHarnessTest`.

30. **Botão Actualizar Unificado:**
    - Todo o "Actualizar" vem de `UIHelper.createRefreshButton(...)`: mesma cor, ícone, dica e nome acessível.
    - Nos cards com `tableCardTop`, fica no cabeçalho como primeira acção, como em Pedidos.
    - SPEC e harness em `docs/BOTAO_ACTUALIZAR_UNIFICADO_SPEC.md` e `RefreshButtonUnificationHarnessTest`.

29. **Cobertura Integral da Política de Permissões HTTP:**
    - Todos os mappings `/api/**` passam a ser inventariados automaticamente pelo contexto Spring.
    - Endpoint sem área explicitamente classificada reprova o build.
    - Fallback de `MANAGER` alinhado com deny-by-default para rotas desconhecidas.
    - SPEC e harness em `docs/API_ROLE_POLICY_COVERAGE_SPEC.md` e `ApiRolePolicyEndpointCoverageHarnessTest`.

28. **Arranque Enxuto do Perfil Vendedor:**
    - O `MainFrame` deixa de construir quinze painéis de gestão quando a sessão activa é `SELLER`.
    - Permanecem apenas Painel do Vendedor, POS, Comercial, Clientes, CRM e Notificações.
    - Cards opcionais e callback de transferências protegidos contra `null`.
    - SPEC e harness em `docs/SELLER_LEAN_STARTUP_SPEC.md` e `SellerLeanStartupHarnessTest`.

27. **Validação Assíncrona de Vales no Pagamento POS:**
    - Removidas as chamadas HTTP síncronas do EDT no botão de verificação e na confirmação.
    - Feedback imediato `A VALIDAR VALE...`, bloqueio de duplo clique e recuperação do modal em erro.
    - Regra partilhada de estado, validade e saldo protegida por `PosVoucherUiHarnessTest`.
    - Especificação em `docs/POS_ASYNC_VOUCHER_VALIDATION_SPEC.md`.

- O backend é headless e é o único módulo que conhece JPA, Flyway e a base de dados.
- O desktop conhece apenas `contracts`, clientes HTTP e integrações locais.
- DTOs HTTP são records em `contracts`; alterações preservam compatibilidade com a versão desktop
  anterior.
- Mensagens visíveis ao utilizador usam português de Moçambique.
- UI Swing segue `docs/UI_DESIGN_SYSTEM.md` e as regras adicionais de `AGENTS.md`.
- Alterações fiscais, contabilísticas, de stock, POS, caixa ou salários exigem confirmação quando a
  regra de negócio não estiver inequivocamente documentada.

## Próximos passos

- Seleccionar uma única dívida técnica por fase e criar a respectiva SPEC quando a mudança afectar
  contrato, fluxo de negócio ou decisão duradoura.
- Executar os testes dirigidos da área alterada.
- Executar `mvn clean compile` antes de concluir alterações de código, quando possível.
- Actualizar este ficheiro apenas com trabalho activo, bloqueios e decisões ainda abertas.

## Arranque da aplicação no Windows

A regra permanente está em `.agents/rules/startup_procedure.md` e em `AGENTS.md`.

1. Encerrar instâncias anteriores de `javaw` que possam bloquear o JAR.
2. Confirmar `http://localhost:8080/actuator/health` com estado `UP`.
3. Iniciar o desktop na sessão interactiva através de `scripts/run_gui.bat` ou da tarefa agendada
   `MulticoreERP`.
4. Usar sempre `-Djava.awt.headless=false -Dspring.profiles.active=desktop`.

## Critério de fecho da fase

- Código compila e os testes dirigidos passam.
- Fronteiras entre módulos permanecem válidas.
- Contratos e mensagens respeitam as convenções.
- A documentação canónica foi actualizada apenas se houve decisão duradoura.
- O resumo da fase foi movido para `tasks/archive/`.
