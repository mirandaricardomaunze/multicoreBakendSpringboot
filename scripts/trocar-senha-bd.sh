#!/usr/bin/env bash
# Troca a palavra-passe da base de dados (DB_PASSWORD). Corre no VPS, na pasta do projecto:
#   ./scripts/trocar-senha-bd.sh
# Gera uma palavra-passe nova, aplica-a no PostgreSQL e no .env e reinicia o sistema.
# A palavra-passe nunca aparece no ecrã. Se o backend não voltar saudável, repõe a anterior.
# O sistema fica parado cerca de um minuto: correr fora do horário das lojas.
set -euo pipefail
cd "$(dirname "$0")/.."

[ -f .env ] || { echo "Não existe .env nesta pasta"; exit 1; }
command -v openssl >/dev/null || { echo "Falta o openssl"; exit 1; }

envval() { grep -E "^$1=" .env | tail -1 | cut -d= -f2- | tr -d '\r'; }

old=$(envval DB_PASSWORD)
[ -n "$old" ] || { echo "DB_PASSWORD não está no .env"; exit 1; }
# Só letras e números: entra no SQL sem escapes. 40 caracteres.
new=$(openssl rand -base64 64 | tr -dc 'A-Za-z0-9' | cut -c1-40)
[ "${#new}" -eq 40 ] || { echo "Não foi possível gerar a palavra-passe"; exit 1; }

# Muda a palavra-passe do utilizador da base. O SQL vai pela entrada padrão,
# para não aparecer na lista de processos.
set_role_password() {
  local quoted=${1//\'/\'\'}
  printf 'ALTER ROLE CURRENT_USER WITH PASSWORD %s;\n' "'$quoted'" \
    | docker compose exec -T db sh -c 'psql -q -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' >/dev/null
}

# Escreve DB_PASSWORD no .env sem mudar as outras linhas nem as permissões.
write_env_password() {
  local tmp
  tmp=$(mktemp .env.XXXXXX)
  chmod 600 "$tmp"
  DBPW="$1" awk 'BEGIN { done = 0; value = ENVIRON["DBPW"] }
    /^DB_PASSWORD=/ { print "DB_PASSWORD=" value; done = 1; next }
    { print }
    END { if (!done) print "DB_PASSWORD=" value }' .env > "$tmp"
  mv "$tmp" .env
}

wait_healthy() {
  local status=starting
  for _ in $(seq 1 60); do
    status=$(docker inspect -f '{{.State.Health.Status}}' "$(docker compose ps -q backend)" 2>/dev/null || echo starting)
    if [ "$status" = healthy ] || [ "$status" = unhealthy ]; then break; fi
    sleep 5
  done
  [ "$status" = healthy ]
}

echo "1/3 A mudar a palavra-passe na base de dados"
set_role_password "$new"
# Se algo falhar daqui até ao reinício, a base volta à palavra-passe que o .env tem.
trap 'echo "Falhou a meio: a repor a palavra-passe anterior"; set_role_password "$old" || true; write_env_password "$old" || true' ERR

echo "2/3 A gravar no .env"
write_env_password "$new"

echo "3/3 A reiniciar o sistema com a palavra-passe nova"
docker compose up -d
trap - ERR
if wait_healthy; then
  echo "Palavra-passe da base trocada. Confirme com ./scripts/validar-producao.sh."
  exit 0
fi

echo "O backend não arrancou com a palavra-passe nova. A repor a anterior."
docker compose logs --tail 50 backend || true
set_role_password "$old"
write_env_password "$old"
docker compose up -d
if wait_healthy; then
  echo "Palavra-passe anterior reposta; o sistema está a funcionar. Nada mudou."
else
  echo "ATENÇÃO: o backend continua sem arrancar. Ver: docker compose logs backend"
fi
exit 1
