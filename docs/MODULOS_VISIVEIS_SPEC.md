# Spec — Módulos visíveis por sector

**Data:** 2027-01-01 · **Estado:** feito, por rever no ecrã
**SPEC mestre:** `docs/SECTORES_ACTIVIDADE_SPEC.md` (SA-C01)

## Problema

O perfil de actividade já esconde os menus de sector (Talho, Obras, Báscula…), mas um gestor continuava a ver todos
os menus gerais, mesmo os que o negócio nunca usa. Uma empresa de serviços via "Gestão de Frotas" e "Produção".

## Decisões

1. **Lista "Módulos do menu"** em Configurações › Perfil de Actividade, por empresa, no desktop e na web. Quem pode
   alterar o perfil pode ligar e desligar módulos.
2. **Essenciais, sempre visíveis** e fora da lista: Painel Inicial, Vendas/Pedidos, Clientes, Tesouraria, Área
   Fiscal, Aprovações, Notificações e Configurações. O servidor recusa escondê-los.
3. **Opcionais, desligados por sugestão** quando nenhum sector escolhido os usa:

   | Módulo | Sugerido quando |
   |---|---|
   | Produção & Fabrico | o sector tem produção |
   | Gestão de Frotas | o sector tem entregas |
   | Avenças & Contratos, CRM & Assistência | Serviços |
   | Qualidade & HST | Fábrica de blocos |
   | Desempenho, Activos & Património | nenhum; liga quem precisar |

4. **Os restantes** (POS, Compras, Stock, RH, Contabilidade…) começam ligados e podem ser desligados.
5. **Um módulo opcional com registos fica ligado** na sugestão e aparece com "já tem registos".
6. **Nada muda sozinho.** Só se esconde um módulo depois de alguém guardar a lista. Sem escolha guardada,
   `hiddenModules` é nulo e o menu fica como era.
7. Numa empresa sem escolha guardada, marcar ou desmarcar um sector aplica a sugestão. Depois de haver escolha, só o
   botão **Usar sugestão** a repõe, para não desfazer o que foi decidido à mão.
8. **Esconder simplifica, não protege.** Não apaga dados nem muda permissões, e o servidor não bloqueia os pedidos do
   módulo. Atalhos e ligações dentro de outros ecrãs do desktop continuam a abrir o módulo. Na web, abrir o endereço
   de um módulo escondido diz que ele não está activo.
9. O módulo escondido sai do menu e da pesquisa global para todos os perfis da empresa.

## Contrato

- `GET /api/activity/catalog` ganha `modules` (código, nome, descrição, opcional, sectores que o sugerem).
- `GET /api/activity/company` ganha `hiddenModules`: nulo = nunca escolhido.
- `GET /api/activity/modules-in-use` devolve os opcionais que já têm registos.
- `PUT /api/activity/company` aceita `hiddenModules`. Nulo (desktop anterior) mantém a escolha guardada.
- Tabela `company_menu_modules` (V193): uma linha por módulo, para distinguir "tudo ligado" de "nunca escolhido".

## Harness

| ID | Garantia | Teste |
|---|---|---|
| MV-01 | Códigos únicos; essenciais fora da lista; cada sugestão segue a tabela | `MenuModuleRulesTest` |
| MV-02 | Nunca escolhido = nulo; guardar e reler; lista vazia fica "tudo ligado" | `MenuModulesHttpIntegrationTest` |
| MV-03 | Pedido sem `hiddenModules` mantém a escolha | `MenuModulesHttpIntegrationTest` |
| MV-04 | Módulo desconhecido ou essencial recusado; vendedor lê mas não altera | `MenuModulesHttpIntegrationTest` |
| MV-05 | Opcional com registos aparece em `modules-in-use`, só na sua empresa | `MenuModulesHttpIntegrationTest` |
| MV-UI-01 | Menu esconde e volta a mostrar; mudar de empresa não herda a escolha | `SectorModulesHarnessTest` |
| MV-UI-02 | Todos os módulos da lista existem no menu do gestor | `SectorModulesHarnessTest` |
| MV-UI-03 | Sugestão por sector, com registos e escolha manual respeitados | `MenuModuleSelectionTest` |
| MV-UI-04 | Favorito não faz reaparecer um módulo escondido nem duplica a entrada | `SectorModulesHarnessTest` |
| MV-UI-05 | Um módulo escondido não deixa espaço vazio no menu | `SectorModulesHarnessTest` |
