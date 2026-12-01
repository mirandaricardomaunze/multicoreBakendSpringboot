# SPEC-ICF-001: Módulo de Inventário & Contagem Física de Stock

## 1. Visão Geral e Objectivos de Negócio

O módulo de **Inventário & Contagem Física de Stock** do Multicore ERP assegura o controlo rigoroso, a auditoria periódica e a reconciliação entre o stock lógico (registado no sistema) e o stock físico existente no armazém ou loja.

### Requisitos Principais:
1. **Sessões de Inventário Auditáveis (`InventorySession`):** Abertura de inventários com numeração própria (`INV-YYYY/N`), descrição, filtro opcional de categoria e estado auditável (`DRAFT`, `IN_PROGRESS`, `CLOSED`, `CANCELLED`).
2. **Contagem Cega (Blind Counting):** Configuração que esconde a quantidade esperada dos operadores de contagem no desktop até ao momento do fecho, prevenindo manipulações e contagens viciadas.
3. **Leitura Rápida por Código de Barras / SKU / Pesquisa:** Adição e atualização instantânea de contagem por scanner de código de barras ou digitação.
4. **Cálculo da Variação e Impacto Financeiro:**
   - $\text{Diferença} = \text{Quantidade Contada} - \text{Quantidade Esperada}$
   - $\text{Valor Sobra} = \sum (\text{Diferença Positiva} \times \text{Preço de Custo})$
   - $\text{Valor Falta} = \sum (|\text{Diferença Negativa}| \times \text{Preço de Custo})$
   - $\text{Variação Líquida} = \text{Valor Sobra} - \text{Valor Falta}$
5. **Reconciliação Automática de Stock ao Fechar:** No fecho da sessão pelo gestor, o sistema gera automaticamente os movimentos de ajuste no stock lógico (`StockMovement`), igualando o stock lógico ao stock contado.
6. **Dossiê Oficial em PDF A4:** Emissão de relatório impresso assinado com discriminação de itens, divergências e valores financeiros.

---

## 2. Diagrama de Estados do Inventário

```
[ DRAFT ] ──( Iniciar Contagem )──> [ IN_PROGRESS ] ──( Concluir & Ajustar Stock )──> [ CLOSED ]
    │                                     │
    └───( Cancelar )──────────────────────┴──( Cancelar )─────────────────────────> [ CANCELLED ]
```

---

## 3. Modelo Contratual e DTOs

- `InventoryStatus`: Enum (`DRAFT`, `IN_PROGRESS`, `CLOSED`, `CANCELLED`).
- `InventoryItemDTO`: Detalhe de cada produto na contagem física.
- `InventorySessionDTO`: Cabeçalho da sessão de inventário com valores agregados de sobras e faltas.
- `CreateInventorySessionRequest`: Requisição para abrir inventário.
- `UpdateInventoryItemCountRequest`: Registo de quantidade contada ou incremento via código de barras.

---

## 4. Um só inventário e diferença à vista do gestor (decisão do responsável, 2026-11-29)

O utilizador não percebia o módulo: em Stock havia dois "Inventário Físico" (o separador, com sessões
`InventoryPhysicalSession`, e um botão com o diálogo simples `InventoryCount`), e ao escrever o contado
a diferença não aparecia. Decidido:

### 4.1 Um só caminho
- Fica **só o separador "Inventário Físico"** do Stock. O botão "Inventário Físico" e o diálogo do
  `StockInventoryCountActions` saem do desktop.
- A **folha de contagem para imprimir** (sem quantidades do sistema) passa para o separador, com escolha
  de armazém, reutilizando o `InventoryCountSheetPrintService` que já existe.
- Nada se apaga: as contagens antigas (`inventory_counts`) ficam na base de dados e os endpoints
  `/api/inventory-counts` mantêm-se para versões antigas do desktop.

### 4.2 Quem vê a diferença (substitui a caixa "Activar Contagem Cega")
- **ADMIN e MANAGER** vêem sempre o esperado, a diferença e o impacto em dinheiro, e vêem-nos
  **actualizar logo ao escrever** o contado.
- **Restantes perfis (quem conta)** nunca vêem o esperado, a diferença nem o impacto enquanto a sessão
  não está `CLOSED`. A regra é aplicada **no servidor**: o `InventoryItemDTO`/`InventorySessionDTO`
  enviado a estes perfis leva esses campos vazios (não basta esconder no ecrã). Depois de `CLOSED`,
  todos vêem o resultado.
- A caixa "Activar Contagem Cega" sai do diálogo de abertura; a coluna `blind_counting` deixa de decidir
  (fica na base de dados, ignorada). O PDF do dossiê segue a mesma regra por perfil.

### 4.3 Escrever o contado
- Aceita vírgula ou ponto decimal (`10,5` = `10.5`), até 3 casas; negativo ou texto inválido → aviso no
  campo, em PT-MZ, e o valor não é enviado. Nunca se ignora um valor em silêncio.
- Para o gestor, a diferença (contado − esperado) e o impacto (diferença × custo unitário) actualizam na
  linha **no momento** em que o valor é aceite, e os KPIs da sessão (contados, sobras, faltas, variação)
  actualizam a seguir; depois confirma-se com a resposta do servidor. Falha do servidor → a linha volta
  ao valor anterior e aparece a mensagem de erro.
- Formatação com o formato numérico do projecto (`1.460,00`), não com `String.format("%.2f")`.

### 4.4 Saber que ficou guardado
- Não há botão "Guardar": cada contado é gravado sozinho ao carregar Enter na tabela ou em "Registar".
- Depois de cada gravação aceite, a linha mostra a confirmação **"Guardado"** (por exemplo, um visto e a hora
  na coluna Notas ou numa linha de estado por baixo da tabela) durante alguns segundos; em erro mostra
  "Não guardado" e a mensagem.
- Por cima da tabela, uma frase fixa explica: "As contagens guardam-se sozinhas. No fim, use Ciclo da
  Sessão › Fecho & Acerto para acertar o stock."

---

## 5. Fecho seguro: só o contado, por armazém, esperado na hora (decisão do responsável, 2026-11-30)

Problemas encontrados no código em 2026-11-30: (1) no fecho, os artigos não contados tinham contado = 0
e ficavam com o stock a zero; (2) a sessão não tinha armazém — o esperado era a soma de todos os
armazéns e os acertos iam para o primeiro armazém activo; (3) o esperado era fixado na abertura, por
isso vendas durante a contagem davam diferenças falsas; (4) a área HTTP era só de gestão, logo os
funcionários não conseguiam contar. Decidido:

### 5.1 Só se acerta o que foi contado
- Cada linha tem a marca **contado** (`counted`, com `countedAt` e `countedBy`). O contado fica vazio
  até alguém o registar; **0 é uma contagem válida** ("não há nenhum").
- No fecho, **só as linhas contadas** geram acerto. Linhas não contadas nunca mexem no stock.
- "Contados" nos KPIs = número de linhas com a marca. Migração: nas sessões existentes, linhas com
  contado > 0 ou com notas ficam marcadas; as restantes ficam por contar.

### 5.2 Um armazém por inventário
- Abrir uma sessão exige um **armazém activo** da empresa (`warehouse_id`). Só pode haver **uma sessão
  aberta** (`DRAFT`/`IN_PROGRESS`) por armazém; tentar abrir outra → recusado em PT-MZ.
- O esperado é o stock **desse armazém**, e os movimentos de acerto vão **só para esse armazém**.
- Sessões antigas abertas sem armazém não fecham com acerto: mensagem "Esta sessão foi aberta sem
  armazém. Cancele-a e abra outra escolhendo o armazém." Sessões fechadas/canceladas não mudam.
- O dossiê PDF e o ecrã mostram o armazém.

### 5.3 Esperado na hora da contagem
- Ao **definir** o contado de uma linha (escrita na tabela ou "definir quantidade"), o esperado dessa
  linha passa a ser o stock do armazém **nesse momento**, e a diferença = contado − esperado.
- Ao **incrementar** por leitura de código de barras, o esperado é fixado na **primeira** leitura dessa
  linha e não muda nas leituras seguintes.
- No fecho, o acerto de cada linha contada é **a diferença** (movimento `ADJUSTMENT` de +/− diferença),
  não "pôr o stock igual ao contado". Assim, vendas e entradas feitas depois da contagem ficam certas.
- Antes de contada, a linha mostra ao gestor o stock actual do armazém como esperado (informativo).
- A loja continua a vender durante o inventário.

### 5.4 Funcionários contam, gestão decide
- **ADMIN/MANAGER:** abrir, iniciar, fechar com acerto, cancelar, dossiê PDF e folha de contagem.
- **Restantes perfis com acesso ao Stock:** ver as sessões `IN_PROGRESS` (e as `CLOSED`, para ver o
  resultado, §4.2; nunca `DRAFT` nem `CANCELLED`) e **registar contagens**
  (definir, incrementar, notas), sempre sem esperado, diferença nem impacto (§4.2). Não abrem, não
  fecham, não cancelam, não imprimem o dossiê.
- Contagens só em sessões `IN_PROGRESS` (em `DRAFT`, `CLOSED` ou `CANCELLED` → recusado).
- A `ApiRolePolicy` deixa os funcionários usar só as leituras e o registo de contagens de
  `/api/inventory/physical-counting`; o resto continua de gestão, com as guardas também no serviço.

### 5.5 Resumo antes do fecho
- `GET /api/inventory/physical-counting/{id}/close-preview` (gestão) devolve, com **as mesmas regras do
  fecho** (uma só fonte de cálculo): armazém, linhas contadas, linhas a acertar (diferença ≠ 0), linhas
  não contadas ("não serão alteradas"), total de sobras, total de faltas, variação líquida e a lista das
  linhas a acertar (artigo, esperado, contado, diferença, impacto).
- O desktop mostra este resumo e só fecha depois de o gestor confirmar. Sem nenhuma linha contada →
  o fecho é recusado ("Não há artigos contados para acertar.").
