# Guia de aceitação — loja piloto

> Folha de **validação no terreno** para declarar o Multicore aceite para uso profissional numa loja real.
> O sistema corre no servidor do fornecedor (VPS com PostgreSQL); na loja só se instala o programa dos
> postos. Executar no fim do piloto, por ordem, com dados reais de pelo menos **5 dias de vendas**.
> Assinalar, anotar e assinar.
>
> Para o primeiro dia de uso há uma lista mais curta, separada, só de arranque. Este guia é o fecho do piloto.
> Balança e báscula têm guia próprio: [ACEITACAO_LOJA_PILOTO_SECTORES.md](ACEITACAO_LOJA_PILOTO_SECTORES.md).

**Loja:** _______________________ **NUIT:** ______________ **Postos:** ____

**Piloto de:** ____/____/______ **a:** ____/____/______ **Versão do programa (Ajuda › Sobre):** ________

**Pelo fornecedor:** _______________________ **Pela loja:** _______________________

Legenda: **☐ Por fazer · ✅ Passou · ❌ Falhou (anotar no registo de defeitos) · N/A Não se aplica**.
Os itens marcados com **(C)** são críticos: um ❌ num deles impede a aceitação.

---

## 1. Instalação e acesso

| ☐ | Teste | Como fazer | Esperado |
|---|-------|-----------|----------|
| ☐ | Instalar um posto novo (C) | Descarregar o instalador do endereço do servidor (`/downloads`) e instalar | Instala sem pedir outros programas; abre no ecrã de entrada |
| ☐ | Licença aceite | Primeira entrada do gestor da loja | Licença apresentada; depois de aceite, a janela principal abre |
| ☐ | Actualização automática | Quando sair uma versão nova durante o piloto | Aparece o aviso na barra de estado; um clique actualiza; a versão em *Sobre* muda |
| ☐ | Um utilizador por pessoa (C) | Lista de utilizadores da empresa | Cada pessoa tem o seu; nenhuma senha partilhada nem de demonstração |
| ☐ | Sessão expirada | Deixar um posto sem uso até a sessão expirar e tentar trabalhar | Um só aviso e volta ao ecrã de entrada, sem erros em todos os ecrãs |

**Anotações:** ______________________________________________

---

## 2. Equipamento do balcão

| ☐ | Teste | Como fazer | Esperado |
|---|-------|-----------|----------|
| ☐ | Leitor de código de barras (C) | No POS (<kbd>F3</kbd>), passar o leitor sobre um produto | O artigo entra no carrinho sozinho, uma só vez |
| ☐ | Impressora de talões (C) | Finalizar uma venda | Talão alinhado e legível: loja, NUIT, artigos, IVA, total, entregue e troco |
| ☐ | Impressora A4 | Imprimir uma fatura e uma guia | PDF completo, nada cortado |
| ☐ | Gaveta de dinheiro | Configurações › Gaveta deste Posto: escolher a impressora, **Testar Abertura** e gravar. Depois, uma venda a numerário, uma por cartão e uma a numerário sem rede | Abre no teste e nas duas vendas a numerário; não abre na venda por cartão |

**Anotações:** ______________________________________________

---

## 3. Vendas no POS

| ☐ | Teste | Como fazer | Esperado |
|---|-------|-----------|----------|
| ☐ | Abertura de caixa (C) | Lançar o fundo de maneio contado | "Caixa aberta por …" com o valor certo |
| ☐ | Numerário com troco (C) | <kbd>F10</kbd>, entregue maior que o total | Troco certo, no ecrã e no talão |
| ☐ | Cartão (C) | Pagar a cartão | Método "Cartão" no histórico (<kbd>F11</kbd>) |
| ☐ | M-Pesa / e-Mola | Registar à mão com a referência da mensagem | Venda com o método e a referência; **sem ligação directa ao operador no piloto** |
| ☐ | Desconto até 10% | <kbd>F5</kbd> pelo vendedor | Aplicado sem pedir gerente |
| ☐ | Desconto acima de 10% (C) | <kbd>F5</kbd> pelo vendedor | Pede o PIN de um gerente; sem ele não aplica |
| ☐ | Fatura com NUIT do cliente (C) | <kbd>F4</kbd> seleccionar ou criar o cliente | Documento com o nome e o NUIT do cliente |
| ☐ | Venda em espera | Suspender, atender outro cliente, retomar | Nenhum artigo perdido nem duplicado |
| ☐ | Devolução (C) | <kbd>F8</kbd> sobre um talão real | Nota de crédito ou vale emitido; o stock do artigo volta |
| ☐ | Sangria e suprimento | <kbd>F9</kbd> Caixa | O valor esperado na gaveta acompanha o movimento |
| ☐ | Fecho cego (C) | <kbd>F12</kbd>; o vendedor conta sem ver o esperado | Diferença zero ou explicada |

**Anotações:** ______________________________________________

---

## 4. Documentos comerciais

| ☐ | Teste | Como fazer | Esperado |
|---|-------|-----------|----------|
| ☐ | Fatura A4 a crédito | Emitir a um cliente com prazo | Aparece em Contas a Receber com a data de vencimento |
| ☐ | Recebimento | Receber parte e depois o resto | Saldo do cliente baixa; a fatura fica liquidada no fim |
| ☐ | Nota de crédito e de débito | Emitir sobre uma fatura | Referenciam a fatura de origem; totais do cliente corrigidos |
| ☐ | Encomenda e guia | Encomenda → separação → guia → fatura | Cada passo com o seu número; o stock só sai uma vez |
| ☐ | Fatura emitida não se altera (C) | Tentar alterar uma fatura emitida | Recusado; o caminho é nota de crédito ou débito |

**Anotações:** ______________________________________________

---

## 5. Conferência de totais (dias reais)

Fazer em **3 dias diferentes** do piloto, depois do fecho de caixa:

| Dia | Vendas do dia = soma dos documentos (C) | Por método = talões do cartão + referências M-Pesa (C) | Numerário contado = esperado | Contas a Receber = faturas por liquidar |
|-----|-----------|-----------|-----------|-----------|
| ____/____ | ☐ | ☐ | ☐ | ☐ |
| ____/____ | ☐ | ☐ | ☐ | ☐ |
| ____/____ | ☐ | ☐ | ☐ | ☐ |

**Diferenças encontradas e explicação:** ______________________________________________

---

## 6. Stock

| ☐ | Teste | Como fazer | Esperado |
|---|-------|-----------|----------|
| ☐ | Contagem por amostra (C) | Contar 10 artigos na prateleira | Sistema = prateleira (ou diferença explicada por quebra registada) |
| ☐ | Entrada de mercadoria | Receber uma compra do fornecedor | Stock sobe o recebido; custo actualizado |
| ☐ | Entrada por caixas | Dar entrada de N caixas (unidades por caixa definidas) | Quantidade = N × unidades por caixa |
| ☐ | Validades (FEFO) | Dois lotes com validades diferentes; vender | Sai primeiro o de validade mais próxima |
| ☐ | Alerta de validade | Artigo a vencer em 30 dias ou menos | Aparece no Painel e em Stock |
| ☐ | Inventário | Fazer uma contagem e fechar | Diferenças ajustadas; relatório de inventário imprime |

**Anotações:** ______________________________________________

---

## 7. Ligação e estabilidade

| ☐ | Teste | Como fazer | Esperado |
|---|-------|-----------|----------|
| ☐ | Internet cai a meio de uma venda (C) | Desligar a rede ao carregar em Pagar; voltar a ligar | Aviso claro; a venda existe **uma só vez** no histórico |
| ☐ | Posto parado | 15 minutos sem uso e depois vender | Funciona à primeira |
| ☐ | Depois de suspender o PC | Suspender horas; retomar sem reiniciar; vender | Funciona normalmente |
| ☐ | Velocidade | Durante a hora de mais movimento | Pagar e imprimir em menos de 2 segundos |

**Anotações:** ______________________________________________

---

## 8. Perfis e permissões

| ☐ | Teste | Esperado |
|---|-------|----------|
| ☐ | **Vendedor** vende e consulta, mas não anula documentos nem vê relatórios de gestão (C) | Bloqueado com aviso |
| ☐ | **Gestor** autoriza descontos acima de 10% e devoluções | Permitido |
| ☐ | **Administrador** gere utilizadores e perfis | Permitido; um vendedor não consegue |

---

## 9. Dados e cópias de segurança

Feito pelo fornecedor, na presença ou com evidência entregue à loja:

| ☐ | Teste | Como confirmar | Esperado |
|---|-------|---------------|----------|
| ☐ | Cópia de segurança nocturna (C) | Verificação diária `validate-production` | Verde, com a cópia da noite anterior |
| ☐ | Cópia fora do servidor (C) | Workflow `offsite-backup` | Cópia cifrada enviada no dia |
| ☐ | Restauro provado (C) | Restaurar a cópia de um dia do piloto numa base **separada** e comparar contagens (produtos, documentos, stock) | Números idênticos aos da produção nesse dia |
| ☐ | Exportação para a loja | Exportar clientes, produtos e vendas | A loja recebe os seus dados em Excel ou PDF |

**Data do restauro e contagens comparadas:** ______________________________________________

---

## 10. Fiscal

| ☐ | Teste | Como fazer | Esperado |
|---|-------|-----------|----------|
| ☐ | Exportar SAF-T | Fiscal › IVA › Exportar SAF-T do mês do piloto | Gera o ficheiro `.xml` do período |
| ☐ | Apuramento do IVA | Comparar o mapa de IVA com as faturas do período | Bate certo |
| ☐ | Validar SAF-T contra o XSD oficial da AT-MZ | Validar com o esquema oficial | **Pendente da AT-MZ:** enquanto não passar, a loja mantém o seu meio de faturação legal |

---

## 11. Portal do Gestor

| ☐ | Teste | Esperado |
|---|-------|----------|
| ☐ | Abrir o Portal no telefone do dono | Entra com o seu utilizador; vendas de hoje com o total do fecho de caixa |

---

## Registo de defeitos

Gravidade: **A** impede vender ou dá valor errado · **B** atrapalha mas há alternativa · **C** aspecto ou texto.

| Data | Secção / teste | O que aconteceu | Grav. | Corrigido em (versão) |
|------|---------------|-----------------|-------|-----------------------|
| | | | | |
| | | | | |
| | | | | |
| | | | | |
| | | | | |

---

## Veredito

- ☐ **Aceite para uso profissional:** todos os críticos ✅, nenhum defeito A em aberto e o SAF-T validado contra o XSD oficial.
- ☐ **Aceite com reservas:** todos os críticos ✅ e nenhum defeito A em aberto; o SAF-T ainda não foi validado pela AT-MZ.
  A loja usa o Multicore na operação e mantém o seu meio de faturação legal até a validação fiscal estar feita.
- ☐ **Não aceite:** há crítico ❌ ou defeito A em aberto. Bloqueios: ______________________________________________

**Assinatura (pelo fornecedor):** _______________________ **Data:** ____/____/______

**Assinatura (pela loja):** _______________________ **Carimbo:**
