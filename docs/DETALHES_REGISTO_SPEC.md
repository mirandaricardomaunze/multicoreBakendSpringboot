# Detalhes de um registo ("Ver detalhes") — Especificação e harness

**Última actualização:** 2026-12-05

## Problema

O modal que abre em "Ver detalhes" (menu de contexto ou duplo clique em qualquer tabela) parecia uma ferramenta de
programador. Na revisão de 2026-12-05, numa fatura real, mostrava:

- valores em bruto ("1650.00") onde a tabela mostra "1.650,00 MT";
- os campos baralhados (a tabela de propriedades guardava uma ordenação por valor);
- "APROVADO" num bloco azul cheio, quando o estado é texto colorido e Aprovado é verde;
- cardinais e jargão: "Linha #1", "Empresa #2", "Atributo destacado", "11 atributos", "Tenant", "Motor Canónico";
- um separador "Rastreabilidade & Auditoria" que mostrava quem estava a consultar, não quem alterou o registo;
- "Copiar JSON", "Exportar TXT" e uma pré-visualização em texto de terminal.

## Decisões (responsável, 2026-12-05)

- O modal é limpo, sem cardinais, e lê-se sem conhecimentos técnicos.
- O histórico é o **histórico real** do registo.
- A exportação é em **PDF**.

## Regras

| Id | Regra |
|----|-------|
| DR-01 | Sem cardinais nem palavras técnicas: título é o próprio registo ("FT-2026/2"), a linha de baixo diz quem e quando ("Consumidor Final · 13/11/2026"). Identificadores internos (id da base de dados) não aparecem. |
| DR-02 | Os campos aparecem pela ordem das colunas da tabela e com a mesma formatação (`CellText`): "1.650,00 MT", "13/11/2026". A ficha é um formulário simples, rótulo e valor, sem filtro nem contagem. |
| DR-03 | O estado é texto colorido numa pílula discreta, com o vocabulário comum (`StatusTone`): "Aprovado" a verde. Sem estado, a pílula não aparece. |
| DR-04 | O separador "Histórico" mostra os eventos da empresa activa que citam a referência do registo (data, o que aconteceu, por quem, descrição), mais recentes primeiro. `GET /api/audit/logs/reference?ref=…`. |
| DR-05 | A referência é procurada como palavra inteira: FT-2026/2 não traz os eventos de FT-2026/20. Referências com menos de 3 caracteres não devolvem nada. |
| DR-06 | Só se procura uma referência real: um número de documento (letras e algarismos) ou o nome de um cliente ou artigo conhecido. Para outros registos diz "Ainda não existe nenhum histórico para este registo." Sem permissão (403), diz que o perfil não tem acesso. Sem eventos, ou se o histórico não puder ser lido, diz "Ainda não existe nenhum histórico para FT-2026/2." (decisão do responsável, 2026-12-06). |
| DR-07 | "Copiar" põe no clipboard um texto limpo: título, linha de contexto, "Campo: valor" e o histórico. |
| DR-08 | "Exportar PDF" (botão verde) gera o PDF com o cabeçalho da empresa pelo mesmo serviço da exportação de tabelas (`/api/print`), com os campos e o histórico. |

## Harness

| Id | Teste |
|----|-------|
| DR-01, DR-02 | `RecordDetailsCleanHarnessTest.dr01_dr02_fieldsFollowTheColumnsAndTheTableFormatting`, `dr01_noCardinalsNorDeveloperWordsInTheDialogSources` |
| DR-04, DR-05 | `AuditLogReferenceHistoryTest` (backend) |
| DR-06 | `RecordDetailsCleanHarnessTest.dr06_onlyRealReferencesAreSearched` |
| DR-07, DR-08 | `RecordDetailsCleanHarnessTest.dr07_dr08_copyAndPdfAreCleanAndCarryTheHistory` |

Limite conhecido: os eventos de auditoria não têm coluna de entidade. O histórico depende de cada evento citar o
número do documento na descrição, como fazem emissão, anulação, pagamento e alteração de encomendas.
