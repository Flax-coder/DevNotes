#!/usr/bin/env bash
# =====================================================================
# Ripristino di DevNotes da un backup creato con scripts/backup.sh.
# SOVRASCRIVE database e immagini attuali.
#
# Uso:  AGE_IDENTITY=/percorso/chiave-privata.txt scripts/restore.sh <TIMESTAMP> [--yes]
#   es. scripts/restore.sh 20261204T030000Z
#
# I file devnotes-db-<TIMESTAMP>.sql.gz.age e devnotes-media-<TIMESTAMP>.tar.gz.age
# si cercano in BACKUP_DIR (default /var/backups/devnotes).
#
# DOPO IL RIPRISTINO: gli account eliminati dopo la data del backup sono tornati.
# Vanno cancellati di nuovo (pannello admin), perché la cancellazione è definitiva.
# =====================================================================
set -euo pipefail

cd "$(dirname "$0")/.."

TS="${1:?Indica il timestamp del backup, es. 20261204T030000Z}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/devnotes}"
AGE_IDENTITY="${AGE_IDENTITY:?Imposta AGE_IDENTITY con il percorso della chiave privata age}"
COMPOSE="${COMPOSE:-docker compose -f compose.yaml -f compose.prod.yaml --env-file .env.production}"
AGE="${AGE:-age}"

DB_FILE="$BACKUP_DIR/devnotes-db-$TS.sql.gz.age"
MEDIA_FILE="$BACKUP_DIR/devnotes-media-$TS.tar.gz.age"
for f in "$DB_FILE" "$MEDIA_FILE"; do [ -s "$f" ] || { echo "Manca $f"; exit 1; }; done

if [ "${2:-}" != "--yes" ]; then
  echo "Stai per SOVRASCRIVERE database e immagini con il backup $TS."
  read -r -p "Scrivi RIPRISTINA per continuare: " answer
  [ "$answer" = "RIPRISTINA" ] || { echo "Annullato."; exit 1; }
fi

log() { echo "$(date '+%Y-%m-%d %H:%M:%S') $*"; }

# Il backend si ferma: nessuna scrittura durante il ripristino.
log "Fermo il backend..."
$COMPOSE stop backend

log "Ripristino del database..."
$COMPOSE exec -T mysql sh -c \
  'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -e "DROP DATABASE IF EXISTS devnotes; CREATE DATABASE devnotes CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"'
$AGE -d -i "$AGE_IDENTITY" < "$DB_FILE" | gunzip | $COMPOSE exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot'

log "Ripristino delle immagini..."
MINIO_ID="$($COMPOSE ps -q minio)"
$COMPOSE stop minio
$AGE -d -i "$AGE_IDENTITY" < "$MEDIA_FILE" \
  | docker run --rm -i --volumes-from "$MINIO_ID" alpine sh -c 'find /data -mindepth 1 -delete && tar -C /data -xzf -'
$COMPOSE start minio

log "Riavvio il backend..."
$COMPOSE start backend

log "Ripristino completato. Ricorda: ripeti le cancellazioni di account richieste dopo il $TS."
