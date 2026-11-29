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
