#!/usr/bin/env bash
# Instala no VPS o deploy puxado (DEPLOY_VPS_SPEC, "Deploy puxado pelo VPS"). Corre-se uma vez.
#
# Uso, na pasta do deploy:
#   sudo bash scripts/instalar-deploy-automatico.sh [utilizador]
# O utilizador por omissão é o dono da pasta, que tem de estar no grupo docker.
set -euo pipefail

[ "$(id -u)" = 0 ] || { echo "Correr com sudo: sudo bash $0"; exit 1; }
DIR=$(cd "$(dirname "$0")/.." && pwd)
DEPLOY_USER="${1:-$(stat -c %U "$DIR")}"

test -f "$DIR/docker-compose.yml" || { echo "$DIR não é a pasta do deploy (falta docker-compose.yml)"; exit 1; }
test -f "$DIR/.env" || { echo "Falta $DIR/.env"; exit 1; }
id "$DEPLOY_USER" >/dev/null 2>&1 || { echo "O utilizador $DEPLOY_USER não existe"; exit 1; }
id -nG "$DEPLOY_USER" | tr ' ' '\n' | grep -qx docker || { echo "$DEPLOY_USER não está no grupo docker"; exit 1; }
command -v flock >/dev/null || { echo "Falta o flock (pacote util-linux)"; exit 1; }

cat > /etc/systemd/system/multicore-deploy.service <<EOF
[Unit]
Description=Multicore: instala o commit aprovado do ramo production
After=network-online.target docker.service
Wants=network-online.target

[Service]
Type=oneshot
User=$DEPLOY_USER
WorkingDirectory=$DIR
Environment=DEPLOY_PATH=$DIR
ExecStart=/bin/bash $DIR/scripts/vps-auto-deploy.sh
TimeoutStartSec=30min
EOF

cat > /etc/systemd/system/multicore-deploy.timer <<'EOF'
[Unit]
Description=Multicore: procura uma versão aprovada a cada 2 minutos

[Timer]
OnBootSec=2min
OnUnitInactiveSec=2min
RandomizedDelaySec=15s

[Install]
WantedBy=timers.target
EOF

systemctl daemon-reload
systemctl enable --now multicore-deploy.timer
echo "Deploy automático activo para $DEPLOY_USER em $DIR."
echo "Acompanhar:  systemctl list-timers multicore-deploy.timer ; journalctl -u multicore-deploy -f"
