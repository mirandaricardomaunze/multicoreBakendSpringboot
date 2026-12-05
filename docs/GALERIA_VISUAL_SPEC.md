# Galeria visual de todos os ecrãs

**Código:** SPEC-GALERIA-VISUAL  
**Módulo:** `desktop` (testes)  
**Data:** 2026-11-16  
**Estado:** APROVADO / IMPLEMENTADO  
**Ferramenta:** `desktop/src/test/java/mz/multicore/erp/gui/VisualGalleryTest.java`  
**Relacionado:** `AllScreensHeaderAuditTest` (ECR-11), `ScreenFactory`

## 1. Problema

Os defeitos mais graves das últimas rondas só se viam a olho e passaram pelos testes:

- o "Mais" dos separadores tinha 2 px de altura;
- onze botões tinham texto ou ícone branco sobre o contorno claro;
- diálogos eram maiores do que o ecrã;
- a contagem do Fecho de Caixa ficava cortada por um scroll horizontal.

Para os ver era preciso abrir cada ecrã e cada diálogo à mão, em cada tema.

## 2. Regras

1. **Uma imagem de cada estado.** A galeria guarda uma imagem de cada ecrã da janela principal, de cada ecrã
   de sector, de cada separador de primeiro nível e de cada diálogo próprio (classes que estendem `JDialog`).
2. **Como num portátil comum.** Os ecrãs são desenhados a 1270×720, o que corresponde a um ecrã de 1366×720
   com o menu recolhido. Os diálogos são desenhados no tamanho deles, até ao máximo que o `fitOnScreen`
   permite.
3. **Três temas:** claro, escuro e alto contraste. Os números seguem o formato pt-MZ, como na app.
4. **Mesmos ecrãs que a auditoria.** Os ecrãs são construídos pelo `ScreenFactory`, partilhado com o
   `AllScreensHeaderAuditTest`, com clientes simulados. Por isso as tabelas aparecem vazias.
5. **Só a pedido.** A galeria demora alguns minutos e não corre na suite normal:

   ```
   mvn -o -pl desktop -am test -Dtest=VisualGalleryTest -Dgallery=true
   ```

6. **Saída** em `desktop/target/gallery`:
   - `<tema>/*.png`, as imagens em tamanho real;
   - `web/<tema>/*.jpg`, cópias a 75 % para a página de revisão;
   - `manifest.json`, com tema, grupo, nome, separador, ficheiro e tamanho de cada imagem;
   - `failures.txt`, com o que não foi possível construir.

   Um construtor que abra uma janela modal é desbloqueado ao fim de 10 s e fica registado em `failures.txt`.

## 3. Galeria ao vivo, com dados de revisão

A galeria acima mostra todas as tabelas vazias e não inclui os ecrãs que só existem dentro da janela principal.
Para julgar a apresentação a sério, há uma segunda galeria, a `LiveGalleryTest`:

1. **A janela principal verdadeira.** O teste arranca o contexto do desktop, entra num backend de revisão e
   fotografa a janela inteira, com o menu, a topbar e o caminho, a 1366×768 (portátil comum, menu recolhido).
   Inclui o Login, o Painel Inicial, o POS, todos os módulos, os ecrãs de sector e cada separador de primeiro
   nível, nos três temas.
2. **Dados de revisão, nunca a base de trabalho.** Um backend próprio, com base H2 nova, numa porta à parte:

   ```
   java -jar backend/target/multicore-backend-1.0.0.jar --server.port=8091 \
        --spring.datasource.url=jdbc:h2:file:<pasta temporária>/gallerydb --app.seed-demo-data=true
   python -I scripts/empresa-exemplo.py 8091 --volume   # nomes longos, valores altos, 269 faturas
   python -I scripts/galeria-dados.py 8091              # loja normal: categorias, stock baixo, RH, POS
   mvn -o -pl desktop -am test -Dtest=LiveGalleryTest -Dsurefire.failIfNoSpecifiedTests=false \
       -Dgallery.live=http://127.0.0.1:8091 [-Dgallery.themes=light]
   ```

   Os dados passam pela API, com as mesmas regras de negócio que a loja. O URL entra como argumento e o teste
   confirma que é o backend usado: como propriedade por omissão, o `application-desktop.properties` sobrepunha-se
   e a galeria fotografava o backend de trabalho.
3. **Espera pelos dados.** Cada imagem só é tirada quando os carregamentos centrais da janela (`loadAsync`)
   terminaram e passou um período de calma.
4. **Não mexe nas preferências da pessoa.** A empresa activa vem das Preferences (registo do Windows, partilhado
   com a app instalada). O teste aponta-a para a empresa de revisão e repõe a escolha anterior no fim.
5. **Saída** em `desktop/target/gallery/live/<tema>/NN_<ecrã>__<separador>.png`, `manifest.json` e `failures.txt`.

Limite conhecido: os documentos criados pela API ficam todos com a data do dia, por isso os gráficos por mês mostram
um só ponto.

## 4. Uso

Depois de uma ronda visual, gerar a galeria e rever as imagens, por tema, antes de pedir revisão ao
responsável. Os defeitos encontrados assim em 2026-11-16 foram:

- Fecho de Caixa e Passagem de Turno: a contagem cortada por um scroll horizontal (largura passou a 820 px);
- a etiqueta "Operador Seguinte" branca no tema claro;
- o campo do telemóvel esticado na renovação de subscrição.

Ronda de 2026-12-05 (378 imagens, revistas por tema). Corrigido:

- botões desactivados cinzento-claro e ilegíveis no Alto Contraste (preenchimento passa a `subtleFill`);
- spinners, campos formatados e listas mais claros que os outros campos no Escuro e Alto Contraste
  (`UiInputColors`); caixas de verificação cinzento sobre cinzento no Alto Contraste;
- ano "2.026" em seis spinners feitos à mão (`UIHelper.createYearSpinner`);
- montantes em formato americano no câmbio (`MultiCurrencyEngine`) e "nu MT" por `%.2f` de um nulo na contingência;
- "MT MZN" repetido no progresso das metas;
- "+1/+5" brancos no fecho cego, etiqueta de volume branca com texto do tema, faixa clara com texto branco na
  Previsão, ícones dos KPI pouco visíveis no Alto Contraste;
- botões principais azuis (Previsão, Assinatura, Ranking, Diagnóstico), ecrãs sem acção verde (Descontos, Despesas,
  Quebras, Cópias), acções sobre a linha seleccionada como verde (Radar de Validades, Retenções, Cessações): o estado
  vazio oferecia-as sem nada seleccionado;
- "Actualizar" passa sempre a primeiro no cabeçalho (`TableHeaderActions`);
- pesquisa da barra de filtros alarga até mostrar a dica inteira, até 300 px (`SingleRowFilterLayout`);
- paginação da Qualidade igual à das outras tabelas; formulário de equipamento, etiquetas de prateleira, atalhos de
  teclado e cópias de segurança sem campos cortados;
- "cadastrado" passa a "registado"; estados em maiúsculas cruas nos filtros de Adiantamentos e Consignação.

A galeria passa `BigDecimal.ZERO` aos construtores que pedem um valor: um `BigDecimal` simulado devolvia `null` em
`setScale` e o diálogo de câmbio não se construía.
