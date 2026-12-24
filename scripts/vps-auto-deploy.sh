#!/usr/bin/env bash
# Deploy puxado pelo VPS (DEPLOY_VPS_SPEC, "Deploy puxado pelo VPS").
#
# O CI só empurra para o ramo "production" commits com os testes verdes; este script, corrido a cada
# 2 minutos pelo timer systemd multicore-deploy.timer, instala o que lá estiver. O GitHub nunca entra no
# VPS: um corte de rede entre os dois só atrasa o deploy, já não o faz falhar.
#
# Estado (fora do git, em data/):
#   data/deploy/last.log            registo do último deploy (só no VPS)
#   data/deploy/failed              commit cujo deploy falhou; volta a tentar passados 30 min
#   data/deploy/touched             existe se o deploy em curso já trocou os contentores
#
# Reversão: se a versão nova não passar no arranque ou no smoke test, volta sozinho às imagens da
# versão anterior (marcadas :previous antes do build), para o site não ficar com a versão partida.
# Não reverte se a versão nova trouxe migrações da base de dados: o backend antigo podia não
# funcionar com o esquema novo. Nesse caso fica a versão nova e o registo diz porquê.
#   data/downloads/deploy-status.json  commit, estado e hora, público em /downloads/ para o CI confirmar
#
# À mão:  cd /pasta/do/deploy && bash scripts/vps-auto-deploy.sh
set -euo pipefail

# The git reset below rewrites this very file while bash is still reading it: run from a copy.
if [ "${MULTICORE_DEPLOY_COPY:-}" != 1 ]; then
    copy=$(mktemp)
    cp "$0" "$copy"
    MULTICORE_DEPLOY_COPY=1 exec bash "$copy" "$@"
fi
trap 'rm -f "$0"' EXIT

cd "${DEPLOY_PATH:-$PWD}"
REPOSITORY="${REPOSITORY:-mirandaricardomaunze/multicoreBakendSpringboot}"
STATE=data/deploy
STATUS_FILE=data/downloads/deploy-status.json
mkdir -p "$STATE" data/downloads

envval() { grep -E "^$1=" .env 2>/dev/null | tail -1 | cut -d= -f2- | tr -d '\r'; }
PRODUCTION_URL="${PRODUCTION_URL:-https://$(envval DOMAIN)}"

log() { echo "$(date -u +%FT%TZ) $*"; }

publish_status() { # commit status — only informs the CI: never blocks a deploy.
    local tmp
    if tmp=$(mktemp "$STATUS_FILE.XXXX" 2>/dev/null) \
            && printf '{"commit":"%s","status":"%s","at":"%s"}\n' "$1" "$2" "$(date -u +%FT%TZ)" > "$tmp" \
            && chmod 644 "$tmp" && mv -f "$tmp" "$STATUS_FILE"; then
        return 0
    fi
    log "Aviso: não foi possível escrever $STATUS_FILE (o CI não vai ver o resultado)"
}

running_commit() {
    local container
    container=$(docker compose ps -q backend </dev/null 2>/dev/null || true)
    [ -n "$container" ] || return 0
    docker inspect --format '{{ index .Config.Labels "org.opencontainers.image.revision" }}' "$container" 2>/dev/null || true
}

IMAGES="multicore-backend multicore-web"
MIGRATIONS=backend/src/main/resources/db/migration

# O Caddyfile entra como ficheiro montado: o git reset troca o ficheiro e o "up -d" não recria o
# Caddy, que ficava com o Caddyfile antigo. Se o que o Caddy lê difere do repositório, recria-o.
# Antes de recriar, valida o Caddyfile num contentor sem rede: com erro, o Caddy antigo continua no ar.
sync_caddy() {
    if ! docker compose exec -T caddy cat /etc/caddy/Caddyfile </dev/null | cmp -s - deployment/Caddyfile; then
        docker run --rm --network none -e DOMAIN=localhost -v "$PWD/deployment/Caddyfile:/etc/caddy/Caddyfile:ro" \
            caddy:2 caddy validate --config /etc/caddy/Caddyfile </dev/null
        docker compose up -d --no-deps --force-recreate caddy </dev/null
    fi
}

# "running" não chega: o Spring + Flyway demoram. Espera pelo HEALTHCHECK da imagem.
wait_backend_healthy() {
    local status=starting
    for _ in $(seq 1 60); do
        status=$(docker inspect -f '{{.State.Health.Status}}' "$(docker compose ps -q backend </dev/null)" 2>/dev/null || echo starting)
        if [ "$status" = healthy ] || [ "$status" = unhealthy ]; then break; fi
        sleep 5
    done
    docker compose ps </dev/null
    if [ "$status" != healthy ]; then
        log "Backend não ficou saudável (estado: $status)"
        docker compose logs --tail 150 backend </dev/null
        return 1
    fi
    curl -fsS --retry 10 --retry-delay 3 --retry-all-errors "$PRODUCTION_URL/actuator/health" >/dev/null
}

# One deploy at a time: a long build must not be started again by the next tick of the timer.
exec 9>"$STATE/lock"
flock -n 9 || exit 0

if ! target=$(git ls-remote "https://github.com/$REPOSITORY.git" refs/heads/production 2>/dev/null | cut -f1) \
        || [ -z "$target" ]; then
    log "GitHub inacessível ou ramo production ainda inexistente; nova tentativa no próximo ciclo"
    exit 0
fi

current=$(running_commit)
if [ "$target" = "$current" ]; then
    # Already installed. Keep the public status in step (e.g. after a manual deploy).
    grep -q "\"$target\",\"status\":\"ok\"" "$STATUS_FILE" 2>/dev/null || publish_status "$target" ok
    exit 0
fi
if [ "$(cat "$STATE/failed" 2>/dev/null)" = "$target" ] && [ -n "$(find "$STATE/failed" -mmin -30)" ]; then
    exit 0
fi

deploy() {
    set -euo pipefail
    log "A instalar $target (em execução: ${current:-nenhum})"
    git fetch "https://github.com/$REPOSITORY.git" production
    test "$(git rev-parse FETCH_HEAD)" = "$target"
    git checkout --force main
    git reset --hard "$target"
    test "$(git rev-parse HEAD)" = "$target"
    # Guarda as imagens em produção antes do build, para a reversão.
    if [ -n "$current" ]; then
        for image in $IMAGES; do
            if docker image inspect "$image:latest" >/dev/null 2>&1; then docker tag "$image:latest" "$image:previous"; fi
        done
    fi
    # Uma imagem de cada vez (Maven e Node ao mesmo tempo esgotavam a memória do VPS) e antes de
    # mexer nos contentores: se o build falhar, a versão em produção continua no ar.
    env GIT_COMMIT="$target" COMPOSE_PARALLEL_LIMIT=1 docker compose build </dev/null
    touch "$STATE/touched"
    env GIT_COMMIT="$target" docker compose up -d </dev/null
    sync_caddy
    # Backups: escritos pelo backend (appuser, uid 1001 no deployment/Dockerfile) e lidos pelo
    # validar-producao.sh (utilizador do deploy, pelo grupo). O Docker faz o chown sem sudo.
    mkdir -p data/backups
    # docker run sem rede: um "compose run" entrava na rede como "backend" e o Caddy chegou a dar 502.
    docker run --rm --network none --user root --entrypoint sh -v "$PWD/data/backups:/fix" \
        "$(docker compose images -q backend </dev/null | head -1)" -c "chown 1001:$(id -g) /fix && chmod 750 /fix" </dev/null
    wait_backend_healthy
    ./scripts/deploy-smoke.sh "$PRODUCTION_URL"
}

# Volta às imagens :previous e ao commit $current. Só depois de o deploy ter trocado os contentores.
rollback() {
    set -euo pipefail
    if [ -z "$current" ] || ! git cat-file -e "$current^{commit}" 2>/dev/null; then
        log "Sem versão anterior conhecida: não há para onde reverter"; return 1
    fi
    if git diff --name-only "$current" "$target" -- "$MIGRATIONS" | grep -q .; then
        log "Não revertido: a versão nova trouxe migrações da base de dados ($MIGRATIONS); fica no ar a versão nova"
        return 1
    fi
    for image in $IMAGES; do
        docker image inspect "$image:previous" >/dev/null 2>&1 || { log "Falta a imagem $image:previous"; return 1; }
    done
    log "A reverter para $current"
    git reset --hard "$current"
    for image in $IMAGES; do docker tag "$image:previous" "$image:latest"; done
    docker compose up -d --no-build </dev/null
    sync_caddy
    wait_backend_healthy
    ./scripts/deploy-smoke.sh "$PRODUCTION_URL"
}

publish_status "$target" deploying
# Not inside an "if": bash ignores "set -e" in a condition, and a failed step would not stop the deploy.
rm -f "$STATE/touched"
set +e
(set -e; deploy) >"$STATE/last.log" 2>&1
rc=$?
set -e
if [ "$rc" = 0 ]; then
    rm -f "$STATE/failed"
    publish_status "$target" ok
    log "Instalado $target"
else
    echo "$target" > "$STATE/failed"
    log "Deploy de $target falhou; registo em $STATE/last.log"
    if [ -f "$STATE/touched" ]; then
        set +e
        (set -e; rollback) >>"$STATE/last.log" 2>&1
        rolled=$?
        set -e
        if [ "$rolled" = 0 ]; then
            log "Revertido para $current: o site continua com a versão anterior"
            echo "== REVERTIDO para $current ==" >>"$STATE/last.log"
        else
            log "Reversão não feita ou falhou; ver $STATE/last.log"
        fi
    fi
    rm -f "$STATE/touched"
    # O CI tem de ver "failed" para o commit novo, mesmo que o site tenha voltado à versão anterior.
    publish_status "$target" failed
    tail -n 60 "$STATE/last.log"
    exit 1
fi
