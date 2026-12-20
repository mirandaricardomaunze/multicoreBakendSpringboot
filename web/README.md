# Multicore ERP — Web

Versão web do Multicore ERP em **React 19 + TypeScript + Vite**. Consome **o mesmo backend Spring Boot**
que o programa desktop (`../backend`, no mesmo repositório), com as mesmas chamadas HTTP, contratos e regras de acesso.

```text
desktop (Swing) ──┐
                  ├──HTTPS /api/**──→  backend Spring Boot  ──→  PostgreSQL
web (React)  ─────┘
```

Nada muda no backend: a web autentica-se em `/api/auth/login` (mesmo fluxo do desktop: 2FA, troca de
password obrigatória, configuração de 2FA) e envia `Authorization: Bearer …` + `X-Company-Id` em cada pedido.

## Correr

```powershell
# 1. backend (na raiz do repositório)
cd ..
mvn -pl backend -am spring-boot:run

# 2. web
cd web
npm install
npm run dev            # http://localhost:5173  (proxy de /api → http://localhost:8080)
```

Para apontar para outro backend (ex.: o servidor de produção que o desktop usa):

```powershell
copy .env.example .env
# editar VITE_API_TARGET=https://erp.exemplo.co.mz
```

## Scripts

| Comando | O quê |
|---|---|
| `npm run dev` | servidor de desenvolvimento |
| `npm run build` | type-check + harness + build de produção em `dist/` |
| `npm run harness` | regras de arquitectura e UI ([docs/WEB_HARNESS.md](docs/WEB_HARNESS.md)) |
| `npm run check` | type-check + harness |
| `npm run agent` | agente de browser: navega em todos os módulos e abas, capturas + relatório ([docs/WEB_HARNESS.md](docs/WEB_HARNESS.md)) |
| `npm run agent:flows` | testes de operações (cliente, produto, fatura, recibo, PDF, devolução, aprovação, compra, férias, POS) — grava dados de teste |
| `npm run agent:forms` | abre cada formulário (Novo…/Nova…) em desktop e telemóvel: campos da mesma largura, nada fora do ecrã, rodapé canónico — não grava nada |
| `npm run preview` | serve o build com o mesmo proxy |
| `npm run typecheck` | só type-check |
| `npm run gen:contracts` | regenera `src/contracts/generated.ts` a partir de `../contracts` |

**Sempre que os DTOs Java mudarem**, correr `npm run gen:contracts` e depois `npm run typecheck`:
o backend recusa campos desconhecidos (`fail-on-unknown-properties=true`), por isso os tipos têm de bater certo.

## Produção

A web deve ser servida **na mesma origem** que `/api` (reverse proxy). Ficheiros prontos:

- `Dockerfile` + `deploy/nginx.conf` — imagem nginx que serve `dist/` (serviço `web` do `docker-compose.yml` da raiz);
- o Caddy do deploy (`../deployment/Caddyfile`) envia `/api` ao backend e o resto à web, na raiz do domínio —
  ver `../docs/DEPLOY_VPS_SPEC.md` § Aplicação web.

O backend só aceita CORS de `localhost`; por isso o proxy remove o cabeçalho `Origin`.
Se quiser servir a web noutro domínio sem proxy, é preciso acrescentar esse domínio em
`WebConfig.addCorsMappings` do backend e definir `VITE_API_BASE_URL`.

## Módulos

O menu é o mesmo do desktop (`MainFrameSidebarBuilder`), por perfil da empresa activa:

- **Super-admin** → Plataforma
- **Vendedor (SELLER)** → Painel do vendedor, POS, Pedidos, Clientes, CRM, módulos sectoriais
- **Gestor / Administrador** → Operações, Gestão & CRM, Finanças & Fiscal, Sistema
- **Outros perfis** → Painel, Notificações, recibos e férias

Os módulos sectoriais (Talho, Validades, Báscula, …) aparecem conforme o perfil de actividade da empresa
(`/api/activity/company`), como no desktop.

Ver [CONVENTIONS.md](CONVENTIONS.md) para as regras de código.
