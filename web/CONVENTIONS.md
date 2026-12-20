# Multicore Web — Convenções

Cliente web (React 19 + TypeScript + Vite) do **mesmo backend Spring Boot** que o desktop Swing usa
(`../manager/backend`). A web é um **cliente equivalente ao desktop**: as mesmas chamadas HTTP, os mesmos
contratos, as mesmas regras de menu por perfil. Não há lógica de negócio na web que o desktop não tenha.

## Fonte de verdade

| O quê | Onde (no projecto `../manager`) |
|---|---|
| Endpoints que o desktop chama | `desktop/src/main/java/mz/multicore/erp/desktop/client/*ApiClient.java` |
| Ecrãs e fluxos do desktop | `desktop/src/main/java/mz/multicore/erp/gui/**` (painel por módulo, diálogos, coordenadores) |
| Contratos (DTOs) | `contracts/src/main/java/**` → gerados em `src/contracts/generated.ts` (`npm run gen:contracts`) |
| Controllers do backend | `backend/src/main/java/mz/multicore/erp/modules/<dom>/controller/*Controller.java` |

**Nunca inventar endpoints.** Cada chamada da web tem de existir num `*ApiClient.java` do desktop ou num `@*Mapping` do backend.
O backend corre com `fail-on-unknown-properties=true`: enviar só campos que existem no record Java (usar os tipos gerados).

## Estrutura

```
src/
├─ api/http.ts              # cliente HTTP (Bearer + X-Company-Id, erros, 401/426, PDFs)
├─ api/modules/<dom>.ts     # um ficheiro por *ApiClient.java do desktop — funções tipadas
├─ contracts/generated.ts   # GERADO — não editar
├─ hooks/api.ts             # useApi (query com chave por empresa) / useAction (mutação + toast + invalidação)
├─ hooks/useAccess.ts       # empresa activa e papel do utilizador (fonte única)
├─ lib/                     # funções puras: format, number, period, enumLabels
├─ components/ui/           # kit de UI, um ficheiro por responsabilidade (index.tsx só reexporta)
├─ components/domain/       # widgets de negócio partilhados por vários módulos
├─ components/sector/       # selectores dos módulos sectoriais
├─ layout/modules.tsx       # registo de módulos e menu por perfil (MainFrameSidebarBuilder)
└─ pages/<card>/index.tsx   # uma página por "card" do desktop (rota /<card>), export default
```

`src/pages/categorias/index.tsx` + `src/api/modules/categories.ts` são a **página de referência**.

## Regras

1. **Página** = `src/pages/<card>/index.tsx` com `export default`. Sub-componentes no mesmo diretório (`pages/<card>/Xxx.tsx`).
2. **API**: funções em `src/api/modules/<dom>.ts`, nomeadas como os métodos do `*ApiClient.java`, com tipos de `@/contracts/generated`.
   Paths e query params exactamente como no Java. Listas paginadas usam `PageResponse<T>`.
3. **Leituras**: `useApi([...chave], fn)`. **Escritas**: `useAction(fn, { success, invalidate })`. Sem fetch directo nas páginas.
4. **UI**: só componentes de `@/components/ui`. Nada de `window.confirm/alert/prompt` → `ConfirmDialog` / `ReasonDialog` / `Modal`.
   Ícones `react-icons/hi2`. Dark mode: usar classes com variante `dark:`.
5. **Separadores** do desktop (JTabbedPane) → `<Tabs>` + `useTab('default')` (estado no `?tab=`).
6. **Dinheiro e datas**: `fmtMoney`, `fmtNumber`, `fmtDate`, `fmtDateTime`, `today()` de `@/lib/format`. Estados: `<StatusBadge status=… />`.
7. **PDFs/impressão**: `openBlob(http.getBlob('/api/print/...'))`; exportações: `downloadBlob(..., 'nome.csv')`.
8. Textos ao utilizador em **PT-MZ** (como o desktop). Identificadores em inglês.
9. Campos de tipos gerados são opcionais/nullable: usar `?? ''`, `?? 0`, `?? []` e `!` apenas em ids já validados.
10. `npm run check` (type-check + harness) tem de passar sem erros.
11. Arquitectura e desacoplamento: [docs/WEB_ARCHITECTURE_SPEC.md](docs/WEB_ARCHITECTURE_SPEC.md). Consistência de UI:
    [docs/WEB_UI_CONSISTENCY_SPEC.md](docs/WEB_UI_CONSISTENCY_SPEC.md). Regras verificadas por [docs/WEB_HARNESS.md](docs/WEB_HARNESS.md).
