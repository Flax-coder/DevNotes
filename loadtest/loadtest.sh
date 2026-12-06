#!/usr/bin/env bash
# Test di carico di DevNotes su uno stack di prova separato, con i tetti di un VPS piccolo.
#
#   ./loadtest/loadtest.sh up        avvia lo stack di prova (https://localhost:8443)
#   ./loadtest/loadtest.sh seed      crea 100 bot già verificati, poi le loro note, follow, reazioni e commenti
#   ./loadtest/loadtest.sh volume    aggiunge i dati di un social avviato (20.000 utenti, 200.000 note...)
#   ./loadtest/loadtest.sh smoke     prova veloce (1 minuto)
#   ./loadtest/loadtest.sh load      100 utenti per 8 minuti
#   ./loadtest/loadtest.sh stress    fino a 400 utenti, per trovare il limite
#   ./loadtest/loadtest.sh soak      100 utenti per un'ora
#   ./loadtest/loadtest.sh limits    controlla che i limiti per IP e per account scattino
#   ./loadtest/loadtest.sh stats     consumo di CPU e memoria dei container
#   ./loadtest/loadtest.sh down      spegne tutto e cancella i dati di prova
#
# Agisce SOLO sul progetto docker "devnotes-loadtest": lo stack di sviluppo e la produzione
# non vengono mai toccati. I bot hanno email @loadtest.invalid e una password casuale
# che sta in loadtest/.bot-password (fuori da git).
set -euo pipefail

cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1          # Git Bash: non trasformare /scripts/... in percorsi Windows

PROJECT=devnotes-loadtest
ENV_FILE=loadtest/.env.loadtest
BOTS=100
dc() {
  docker compose -p "$PROJECT" -f compose.yaml -f compose.prod.yaml -f loadtest/compose.loadtest.yaml \
    --env-file "$ENV_FILE" "$@"
}

secret() { openssl rand -hex "${1:-24}"; }

make_env() {
  [ -f "$ENV_FILE" ] && return
  cat > "$ENV_FILE" <<EOF
DOMAIN=localhost
HTTP_PORT=8081
HTTPS_PORT=8443
MYSQL_ROOT_PASSWORD=$(secret)
DB_PASSWORD=$(secret)
JWT_SECRET=$(secret 48)
ADMIN_EMAIL=admin@loadtest.invalid
ADMIN_PASSWORD=$(secret)
S3_ACCESS_KEY=loadtest
S3_SECRET_KEY=$(secret)
MAIL_HOST=mail.loadtest.invalid
MAIL_USERNAME=nessuno
MAIL_PASSWORD=nessuna
MAIL_FROM=DevNotes <noreply@loadtest.invalid>
EOF
  echo "Creato $ENV_FILE con segreti casuali."
}

mysql_root() {
  local pw
  pw=$(grep '^MYSQL_ROOT_PASSWORD=' "$ENV_FILE" | cut -d= -f2)
  dc exec -T -e MYSQL_PWD="$pw" mysql mysql -uroot devnotes "$@"
}

k6() {
  mkdir -p loadtest/results
  dc --profile loadtest run --rm k6 run "$@"
}

# Hash bcrypt della password dei bot, come quelli del backend (htpasswd produce $2y$, che Spring accetta).
bot_hash() {
  [ -f loadtest/.bot-password ] || secret 16 > loadtest/.bot-password
  local pw
  pw=$(tr -d '\r\n' < loadtest/.bot-password)
  docker run --rm httpd:2.4-alpine htpasswd -nbBC 10 bot "$pw" | tr -d '\r\n' | cut -d: -f2
}

seed_users() {
  if [ "$(mysql_root -N -e "SELECT COUNT(*) FROM users WHERE email LIKE '%@loadtest.invalid' AND handle LIKE 'bot\\_%'")" -gt 0 ]; then
    echo "I bot esistono già."
    return
  fi
  local hash
  hash=$(bot_hash)
  mysql_root <<SQL
INSERT INTO users (username, handle, email, email_verified_at, password, bio, role_title, token_version, created_at)
WITH RECURSIVE n AS (SELECT 1 AS i UNION ALL SELECT i + 1 FROM n WHERE i < $BOTS)
SELECT CONCAT(ELT(1 + i % 20, 'Giulia', 'Marco', 'Sara', 'Luca', 'Chiara', 'Andrea', 'Elena', 'Davide', 'Marta',
                  'Simone', 'Francesca', 'Matteo', 'Alessia', 'Paolo', 'Irene', 'Stefano', 'Valentina', 'Nicola',
                  'Federica', 'Giorgio'), ' (bot ', LPAD(i, 3, '0'), ')'),
       CONCAT('bot_', LPAD(i, 3, '0')),
       CONCAT('bot', LPAD(i, 3, '0'), '@loadtest.invalid'),
       NOW(), '$hash',
       'Utente simulato per i test di carico.',
       ELT(1 + i % 4, 'Junior developer', 'Studente', 'Backend developer', 'Frontend developer'),
       0, NOW() - INTERVAL (i * 3) DAY
FROM n;
SQL
  echo "Creati $BOTS bot."
}

case "${1:-}" in
  up)
    make_env
    dc up -d --build --wait
    echo "Stack di prova pronto: https://localhost:8443 (certificato locale di Caddy)."
    ;;
  seed)
    seed_users
    k6 -e PHASE=notes -e BOTS=$BOTS /scripts/seed.js
    k6 -e PHASE=social -e BOTS=$BOTS /scripts/seed.js
    ;;
  volume)
    if [ "$(mysql_root -N -e "SELECT COUNT(*) FROM users WHERE handle LIKE 'vol\\_%'")" -gt 0 ]; then
      echo "I dati del test di volume ci sono già."
      exit 0
    fi
    echo "Riempio il database di prova (20.000 utenti, 200.000 note...): qualche minuto."
    { echo "SET @pw_hash = '$(bot_hash)';"; cat loadtest/volume.sql; } | mysql_root -t
    ;;
  smoke|load|stress|soak)
    vol=$(mysql_root -N -e "SELECT COUNT(*) FROM users WHERE handle LIKE 'vol\\_%'")
    k6 -e PROFILE="$1" -e BOTS=$BOTS -e VOLUME_USERS="$vol" /scripts/scenarios.js
    ;;
  limits)
    k6 /scripts/limits.js
    ;;
  stats)
    docker stats --no-stream --format 'table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}' | grep -E "NAME|$PROJECT"
    ;;
  down)
    dc --profile loadtest down -v
    rm -f "$ENV_FILE" loadtest/.bot-password
    echo "Stack di prova cancellato."
    ;;
  *)
    sed -n '2,17p' "$0"
    exit 1
    ;;
esac
