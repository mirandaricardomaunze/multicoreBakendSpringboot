#!/usr/bin/env bash
# Verificação pós-deploy do Multicore (backend e aplicação web).
# Uso:  ./scripts/deploy-smoke.sh [BASE_URL]      (default: http://localhost:8080)
# Sai 0 se tudo OK; !=0 se algo falhar. Não precisa de credenciais.
set -u
BASE="${1:-http://localhost:8080}"
fail=0

check() { # descricao  codigo_obtido  codigo_esperado
  if [ "$2" = "$3" ]; then echo "  OK    $1 ($2)"; else echo "  FALHA $1 (obtido $2, esperado $3)"; fail=1; fi
}

echo "== Smoke test -> $BASE =="

# 1) Health do Actuator = UP
body=$(curl -fsS "$BASE/actuator/health" 2>/dev/null || echo "")
if echo "$body" | grep -q '"status":"UP"'; then echo "  OK    /actuator/health UP"; else echo "  FALHA /actuator/health ($body)"; fail=1; fi

# 2) Endpoint protegido sem token -> 401 (Spring Security a recusar)
code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/api/platform/companies")
check "/api/platform/companies sem token" "$code" "401"

# 3) Login público responde (400 com credencial errada = handler alcançado, não 401/500)
code=$(curl -s -o /dev/null -w "%{http_code}" -X POST -H "Content-Type: application/json" \
        -d '{"username":"_","password":"_"}' "$BASE/api/auth/login")
check "/api/auth/login público responde" "$code" "400"

# 4) Páginas web passam pelo proxy: o portal do gestor abre (200)
code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/portal/")
check "/portal/ (portal do gestor)" "$code" "200"
code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/loja/loja.js")
check "/loja/loja.js (loja online)" "$code" "200"

# 5) Página pública na raiz e aplicação web (React) em /app/; uma rota da aplicação também abre
#    (app/index.html) e um endereço antigo (/comercial) passa para /app/comercial.
#    Directo no backend (:8080, sem Caddy) não existe: não se verifica.
case "$BASE" in
  *:8080*) echo "  --    aplicação web (só através do Caddy)" ;;
  *)
    body=$(curl -fsS "$BASE/" 2>/dev/null || echo "")
    if echo "$body" | grep -q 'Peça uma demonstração'; then echo "  OK    / (página pública)"; else echo "  FALHA / (página pública não respondeu)"; fail=1; fi
    body=$(curl -fsS "$BASE/app/" 2>/dev/null || echo "")
    if echo "$body" | grep -q 'id="root"'; then echo "  OK    /app/ (aplicação web)"; else echo "  FALHA /app/ (aplicação web não respondeu)"; fail=1; fi
    code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/app/comercial")
    check "/app/comercial (rota da aplicação web)" "$code" "200"
    code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/comercial")
    check "/comercial (endereço antigo passa para /app/)" "$code" "301"
    code=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/actuator/env")
    check "/actuator/env continua fechado" "$code" "404"
    ;;
esac

if [ "$fail" = "0" ]; then echo "== SMOKE OK =="; else echo "== SMOKE FALHOU =="; fi
exit $fail
