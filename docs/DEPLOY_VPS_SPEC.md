# Deploy — Backend separado (VPS + Docker + PostgreSQL privado)

**Objetivo:** correr o backend Spring Boot (`mz.multicore.erp.MulticoreApplication`) num VPS, com PostgreSQL
**privado** (nunca exposto à internet) e HTTPS automático, rumo ao desktop **cliente-fino** (só HTTPS).

**Proxy confiável (2026-10-03):** o backend recebe `TRUSTED_PROXY_HOST=caddy` apenas na rede
interna. O Caddy substitui `X-Forwarded-For` pelo IP da ligação cliente; o backend só aceita esse
cabeçalho quando a ligação veio do endereço resolvido de `caddy`. Outros deployments devem manter
`TRUSTED_PROXY_HOST` vazio até configurarem um proxy equivalente.

**Modelo escolhido:** VPS + Docker; desktop **HTTPS-only primeiro** (a BD só abre aos balcões depois de
a migração da UI para HTTP estar completa — ver [§ Track B](#track-b--migração-para-cliente-fino)).

---

## Arquitetura do deploy

```
Internet ── 443 ──▶ [ Caddy (TLS) ] ──▶ [ backend:8080 ] ──▶ [ db:5432 (PostgreSQL) ]
                        publica            rede interna            rede interna
                     80/443 no host      não publicado          não publicado
```

Só o Caddy publica portas. `backend` e `db` vivem na rede interna do compose — o PostgreSQL **não**
tem `ports:`, logo é inacessível de fora do host. É o objetivo "BD 100% privada".
O Caddy encaminha publicamente apenas `/api/*`, as páginas web `/portal` e `/loja` (com o que está por
baixo; PORTAL_GESTOR_SPEC §3.5 e LOJA_ONLINE_SPEC §3.2, desde 2026-12-13) e o caminho exacto
`/actuator/health`, necessário ao smoke test pós-deploy. Outros endpoints do Actuator permanecem
inacessíveis pela rota pública. Quando o Caddyfile muda, o deploy recria o contentor do Caddy (o ficheiro
montado não é relido sozinho) e o smoke test confirma que `/portal/` e `/loja/loja.js` respondem 200.

**Aplicação web (2026-12-20):** a aplicação React (`web/`) é o serviço `web` do compose — nginx com os ficheiros
estáticos, **sem portas publicadas**. O Caddy envia para lá tudo o que não é `/api`, `/portal`, `/loja`,
`/downloads` nem `/actuator/health`. Desde 2026-12-24 a **raiz do domínio** (`https://$DOMAIN/`) é a página pública
(`web/index.html`, gerado de `web/landing/`; sem formulários e só com recursos do próprio site, ver
`web/docs/WEB_ARCHITECTURE_SPEC.md` §6) e a aplicação abre em **`/app/`** (`web/app/index.html`,
`BrowserRouter basename="/app"`); os endereços antigos da aplicação (`/dashboard`, `/pos`...) passam para `/app/...`
com 301 (`web/deploy/nginx.conf`). O resto
do `/actuator` tem uma regra própria (404) antes desse encaminhamento. Nos pedidos `/api` o Caddy retira o cabeçalho
`Origin`: a web está no mesmo domínio, mas o backend vê HTTP interno e o Spring trataria o pedido como CORS de outra
origem; um site estranho continua bloqueado pelo browser (a resposta não autoriza a origem). O `docker compose up -d
--build` do deploy reconstrói também a web; a imagem corre `npm run build` (TypeScript + harness da web), e o CI
(job `web`) faz o mesmo antes do deploy. O smoke test confirma `/`, uma rota da aplicação e o `/actuator/env` fechado.

```
Internet ── 443 ──▶ [ Caddy ] ─┬─ /api, /portal, /loja, /actuator/health ──▶ [ backend:8080 ]
                               ├─ /downloads ──▶ ficheiros do instalador
                               └─ tudo o resto ──▶ [ web:80 ] (aplicação React)
```

Ficheiros: [Dockerfile](../deployment/Dockerfile) · [web/Dockerfile](../web/Dockerfile) · [docker-compose.yml](../docker-compose.yml) ·
[Caddyfile](../deployment/Caddyfile) · [.env.example](../.env.example)

---

## Pré-requisitos

1. **VPS** Linux (≥ 2 GB RAM recomendado para o build; 1 GB chega se fizeres `docker compose build`
   noutra máquina e usares uma imagem já publicada) com **Docker** + **Docker Compose v2**.
   Activar **swap** (2 GB) e confirmar que os tectos `*_MEM_LIMIT` do `.env.example` somados cabem na RAM:
   cada serviço tem `mem_limit` no `docker-compose.yml` e o heap do Java é 70% do tecto do backend
   (2026-12-20: sem tectos, o VPS ficou sem memória e deixou de responder, nem por SSH).
2. **Domínio** (ex.: `erp.exemplo.co.mz`) com registo **A** a apontar para o IP do VPS.
3. Portas **80** e **443** abertas no firewall do VPS. **5432 fechada** (não é preciso de fora).

---

## Passos

```bash
git clone <repo> multicore && cd multicore
cp .env.example .env
nano .env          # DOMAIN, DB_PASSWORD forte, e PG_MAJOR/POSTGRES_IMAGE = versão da tua BD

GIT_COMMIT=$(git rev-parse HEAD) docker compose up -d --build
docker compose logs -f backend     # acompanhar o arranque + Flyway
```

No primeiro arranque o **Flyway** aplica todas as migrações de `backend/src/main/resources/db/migration`
numa BD vazia (perfil `prod`: `validate` + `baseline-on-migrate`). Confirmar no log
`Successfully applied N migrations`; `validar-producao.sh` compara a última aplicada com a do repositório.

Verificar (smoke test pós-deploy — health, auth, login):
```bash
./scripts/deploy-smoke.sh https://$DOMAIN
```
Deve terminar com `== SMOKE OK ==` (health UP, `/api/**` a recusar 401 sem token, login público a responder).

Antes de receber dados reais, correr no próprio VPS, na pasta do projecto:
```bash
./scripts/validar-producao.sh https://$DOMAIN <commit-aprovado>
```
Confirma o commit instalado, a última migração, os segredos, as portas, o HTTPS, as senhas de
demonstração e os backups. Só `== PRODUCAO OK ==` autoriza dados reais.

### Migrar dados de uma BD existente (opcional)

Se já tens dados (o ambiente atual usa **PostgreSQL 18** — mete `PG_MAJOR=18` e
`POSTGRES_IMAGE=postgres:18` no `.env`):
```bash
# no host antigo:
pg_dump -Fc -d multicore -f multicore.dump
# copiar para o VPS e restaurar no container db:
docker compose cp multicore.dump db:/tmp/multicore.dump
docker compose exec db pg_restore --clean --if-exists --no-owner -U multicore -d multicore /tmp/multicore.dump
```

### Deploy puxado pelo VPS (2026-12-20)

O GitHub **não entra** no VPS para instalar. Em 15/12, 17/12 e 20/12 a rede entre os dois cortou durante
até 16 min (VPS ligado, carga baixa, `fail2ban` sem banimentos) e o deploy por SSH falhava. Agora:

1. Push à `main` com CI verde: o job `deploy-production` empurra o commit para o ramo **`production`**
   (só avança; um build antigo nunca faz o VPS voltar atrás).
2. No VPS, o timer systemd `multicore-deploy.timer` corre `scripts/vps-auto-deploy.sh` a cada 2 min:
   se o ramo `production` aponta para um commit diferente do que está a correr, faz `git reset`,
   `docker compose build` (uma imagem de cada vez) e `up -d`, recria o Caddy se o Caddyfile mudou, espera pelo backend saudável e
   corre o smoke. Um deploy de cada vez (`flock`); um commit que falhou volta a ser tentado passados 30 min.
   **Reversão (2026-12-24):** antes do build, as imagens em produção ficam marcadas `:previous`. Se a versão
   nova já trocou os contentores e falha no arranque ou no smoke, o script volta sozinho ao commit e às imagens
   anteriores, e corre o smoke dessa versão. Publica `failed` para o commit novo na mesma, para o CI falhar. Não
   reverte quando a versão nova traz ficheiros novos em `db/migration`: o backend antigo podia não aceitar o
   esquema novo. O registo (`data/deploy/last.log`) acaba em `== REVERTIDO para <commit> ==` quando reverteu.
3. O resultado fica em `data/downloads/deploy-status.json` (commit, estado e hora; público em
   `/downloads/deploy-status.json`) e o registo completo em `data/deploy/last.log`, só no VPS.
4. O job do CI espera até 30 min por `"status":"ok"` com o seu commit e corre o smoke por HTTPS. Se a
   rede cair, o CI fica vermelho mas o VPS instala sozinho quando ela voltar.

Instalar uma vez no VPS, na pasta do deploy (o utilizador é o dono da pasta, do grupo `docker`):
```bash
git fetch https://github.com/mirandaricardomaunze/multicoreBakendSpringboot.git production
git checkout --force main && git reset --hard FETCH_HEAD
sudo bash scripts/instalar-deploy-automatico.sh
journalctl -u multicore-deploy -f      # acompanhar
```

O SMTP (`SMTP_*`, `ALERT_EMAIL`) deixou de ir para o `.env` em cada deploy: quando um destes secrets muda,
correr à mão o workflow **sync-vps-env** e depois `docker compose up -d backend` no VPS.
`validate-production` continua a entrar por SSH: só valida, não instala.

---

## Fuso horário (2026-12-25)

O contentor do backend corre em UTC. Documentos, sessões de caixa e relatórios gravam a hora local do
servidor (`LocalDateTime.now()`), por isso tudo saía 2 horas atrás da hora de Maputo. Entre as 00:00 e
as 02:00, um documento ficava com a data do dia anterior. `ApplicationTimeZone.apply()` fixa o fuso
da JVM antes de o Spring arrancar, com `APP_TIME_ZONE` (por omissão `Africa/Maputo`). Assim o
agendador, a sessão da base (o pgjdbc envia o fuso da JVM) e os registos usam todos a mesma hora.
Um fuso inválido impede o arranque.

- TZ-01 a TZ-03: `ApplicationTimeZoneTest`.
- Os registos gravados antes desta versão mantêm a hora antiga, 2 horas atrás. Não são corrigidos.

## Backups

O backend corre `pg_dump` **dentro do container** (por isso a imagem inclui `postgresql-client`).
Config já ligada no compose:
- Agendado diário às **23:00**, retenção **30 dias** (perfil `prod`).
- Ficheiros em `./data/backups` no host (volume montado).
- **Off-site:** o workflow `offsite-backup` copia todas as noites (00:30 UTC) os `.dump.enc` das últimas
  48 h para um bucket R2/B2 e confirma o tamanho de cada um; falha se não houver backup recente.
  Segredos `OFFSITE_S3_*` (ver o topo do workflow). Retenção no bucket por regra de ciclo de vida.
- **Guardar a `ATTACHMENT_KEY` fora do VPS** (gestor de senhas): cifra os backups; sem ela, as cópias
  externas não se lêem se o VPS se perder.

### Trocar a palavra-passe da base

Uma vez por ano, quando alguém com acesso ao `.env` deixa a equipa, ou se houver suspeita de fuga.
No VPS, na pasta do projecto, fora do horário das lojas (o sistema pára cerca de um minuto):

```bash
./scripts/trocar-senha-bd.sh
./scripts/validar-producao.sh https://DOMAIN "$(git rev-parse HEAD)"
```

O script gera uma palavra-passe de 40 caracteres e aplica-a no PostgreSQL (`ALTER ROLE`) e no `.env`.
Depois reinicia o sistema. A palavra-passe nunca aparece no ecrã nem na lista de processos. Se o backend
não voltar saudável, o script repõe a anterior na base e no `.env` e sai com erro.
Os backups não mudam: são cifrados com a `ATTACHMENT_KEY`, não com esta palavra-passe.

---

## Actualizar os postos (programa desktop)

O servidor actualiza-se com `git pull` + `docker compose up -d --build`; todos os postos usam-no logo.
O programa desktop é instalado em cada posto e actualiza-se assim:

1. **Subir a versão** no computador de desenvolvimento: `mvn versions:set -DnewVersion=1.1.0` e commit.
   É a versão que o programa envia ao servidor (`X-Client-Version`); sem subir, não se distingue
   um posto antigo de um novo.
2. **Gerar o instalador:** `scripts/build-windows-installer.ps1` (lê a versão do `pom.xml` e recusa
   outra). Sai `dist/Multicore-instalador.exe`.
3. **Publicar no VPS:** criar a Release com os dois ficheiros
   (`gh release create desktop-v<versão> dist/Multicore-instalador.exe dist/Multicore-instalador.json`)
   e correr Actions → **publish-installer** → Run workflow na `main` com essa tag. O workflow confirma o
   SHA-256, copia para o VPS, corre `./scripts/publicar-instalador.sh` e verifica a versão servida. Fica em
   `https://<DOMAIN>/downloads/Multicore-instalador.exe` (o Caddy só serve ficheiros, sem listar a pasta).
4. **Obrigar a actualizar (opcional):** marcar **require** no Run workflow do passo 3 (põe
   `APP_CLIENT_MIN_VERSION` no `.env`, recria o backend e confirma em `/api/version`). Um posto mais antigo é recusado no login com a mensagem de
   actualização e o botão **Descarregar actualização**, que abre o endereço acima.
   Publicar sempre o instalador **antes** de subir a versão mínima.

O painel **Plataforma** mostra que versão cada empresa usa. `validar-producao.sh` confirma que o
instalador está publicado.

---

## Checklist de HARDENING (obrigatório antes de abrir os 443 ao público)

| # | Item | Estado |
|---|------|--------|
| 1 | **Fechar o filtro Spring Security** — feito: `TokenAuthenticationFilter` valida o token opaco e o `SecurityConfig` recusa `/api/**` sem token (login/logout/health públicos). Defense-in-depth por cima do `SecurityInterceptor`. Ver [SEGURANCA_HARDENING_SPEC.md](SEGURANCA_HARDENING_SPEC.md). | ✅ **feito + validado ao vivo** |
| 2 | **Firewall**: só 80/443 abertas; 5432 fechada. O compose já mantém o PostgreSQL interno. `validar-producao.sh` falha se houver outra porta além de 22/80/443 aberta ao exterior. | ✅ validado todos os dias |
| 3 | **Sessões em memória** (`AuthSessionService` usa um `Map`): uma só instância de backend. Escalar horizontalmente exige um store partilhado (Redis) — não agora. | ⬜ (aceite p/ 1 instância) |
| 4 | **DB_PASSWORD** forte e único (`validar-producao.sh` exige pelo menos 20 caracteres); rotação com `scripts/trocar-senha-bd.sh` (ver «Trocar a palavra-passe da base»). | ✅ |
| 5 | **Off-site** dos backups (`./data/backups`): workflow `offsite-backup` + segredos `OFFSITE_S3_*`. Primeiro envio para o Cloudflare R2 confirmado em 2026-12-11. | ✅ |
| 6 | **Swagger / H2 console**: já desativados em `prod`. Confirmar que continuam off. | ✅ (perfil prod) |
| 7 | **Rate-limiting do login**: já existe (`LoginRateLimiter`, 5 tentativas / 15 min). | ✅ |
| 8 | **Desktop → `DESKTOP_API_BASE_URL=https://DOMAIN`** em cada balcão, **e** Track B concluída (desktop sem ligação direta à BD). | ⬜ depende de Track B |
| 9 | **`main` protegida**: ruleset "main protegida" (id 29604316, criado em 2026-12-15) exige os checks `build` e `postgres-parity` verdes antes de qualquer commit entrar na `main`; proíbe apagar a branch e force-push; sem excepções. Como cada push à `main` faz deploy, um PR vermelho nunca chega ao VPS. | ✅ |

---

## Track B — Migração para cliente-fino (histórico)

> **Concluída.** O desktop comunica só por HTTP/HTTPS e não tem driver de BD nem JPA, o que é
> protegido por `MultiModuleArchitectureHarnessTest` e `DesktopThinContextTest`. O texto abaixo
> fica como registo do plano seguido.

**Base já existente (reutilizar):** [DesktopApiClient](../src/main/java/mz/multicore/erp/desktop/client/DesktopApiClient.java)
(get/post/put/delete com Bearer + `X-Company-Id`, tratamento de erro) e o padrão de
[ComercialApiClient](../src/main/java/mz/multicore/erp/desktop/client/ComercialApiClient.java) /
[AuthApiClient](../src/main/java/mz/multicore/erp/desktop/client/AuthApiClient.java).

**Falta migrar ~24 domínios** (um `@RestController` cada): inventory, inventory/counts,
inventory/transfers, pos, purchases, hr, finance, fiscal, crm, approvals, credit-notes, debit-notes,
documents, movimentos, product-categories, promotions, reports, print, support, subscription,
platform/{companies,users,subscriptions,support}.

**Receita por domínio (iteração fechável):**
1. **Gap de endpoints:** confirmar que o controller expõe tudo o que o painel chama no Service
   (muitos métodos de Service ainda não têm endpoint) → skill `multicore-new-endpoint`.
2. **Cliente typed** `XxxApiClient` sobre o `DesktopApiClient` (espelha o `ComercialApiClient`).
3. **Painel** deixa de receber `XxxService` e passa a receber `XxxApiClient`; cada `service.m(...)`
   vira `apiClient.m(...)`. Os DTOs já são os mesmos (a API devolve os mesmos records).
4. **Teste** de contrato do cliente + validação viva do painel.
5. Quando **todos** os painéis estiverem migrados: remover a `DataSource`/JPA do contexto `desktop`,
   o desktop passa a `SPRING_PROFILES_ACTIVE` sem BD, e fecha-se o 5432.

**Sequência sugerida** (validar o padrão no mais simples primeiro, depois o fluxo de vendas que é o
que mais importa operacionalmente):
`product-categories` → `reports` → `inventory` → `pos` → `purchases` → `hr`/`fiscal` → restantes.

Cada domínio deve fechar com spec+harness curtos, como as outras iterações do projeto.
