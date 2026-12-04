#!/usr/bin/env bash
# =====================================================================
# Backup di DevNotes: database + immagini, cifrati con age.
#
# Uso (sul server, dalla cartella del progetto):   scripts/backup.sh
# Da cron, ogni notte alle 3:00:
#   0 3 * * * cd /opt/DevNotes && scripts/backup.sh >> /var/log/devnotes-backup.log 2>&1
#
# Variabili (tutte facoltative tranne la chiave pubblica):
#   BACKUP_DIR          dove salvare i file           (default /var/backups/devnotes)
#   KEEP_DAYS           giorni di conservazione        (default 30, anche per la copia esterna)
#   AGE_RECIPIENT_FILE  chiave PUBBLICA age            (default $BACKUP_DIR/age-recipient.txt)
#   RCLONE_REMOTE       copia esterna con rclone, es. "storagebox:devnotes" (vuoto = solo locale)
#   COMPOSE             comando docker compose         (default: produzione)
#
# La chiave PRIVATA (per decifrare) NON deve stare sul server: la tiene chi amministra.
# =====================================================================
set -euo pipefail

cd "$(dirname "$0")/.."

BACKUP_DIR="${BACKUP_DIR:-/var/backups/devnotes}"
KEEP_DAYS="${KEEP_DAYS:-30}"
AGE_RECIPIENT_FILE="${AGE_RECIPIENT_FILE:-$BACKUP_DIR/age-recipient.txt}"
RCLONE_REMOTE="${RCLONE_REMOTE:-}"
COMPOSE="${COMPOSE:-docker compose -f compose.yaml -f compose.prod.yaml --env-file .env.production}"
AGE="${AGE:-age}"

log() { echo "$(date '+%Y-%m-%d %H:%M:%S') $*"; }

[ -s "$AGE_RECIPIENT_FILE" ] || { log "ERRORE: manca la chiave pubblica age in $AGE_RECIPIENT_FILE"; exit 1; }
RECIPIENT="$(grep -v '^#' "$AGE_RECIPIENT_FILE" | head -n1 | tr -d '[:space:]')"
mkdir -p "$BACKUP_DIR"

TS="$(date -u '+%Y%m%dT%H%M%SZ')"
DB_FILE="$BACKUP_DIR/devnotes-db-$TS.sql.gz.age"
MEDIA_FILE="$BACKUP_DIR/devnotes-media-$TS.tar.gz.age"

# Se qualcosa va storto non resta un file a metà che sembra un backup valido.
cleanup() { rm -f "$DB_FILE.partial" "$MEDIA_FILE.partial"; }
trap cleanup EXIT

# 1) Database: dump "a caldo" (--single-transaction: coerente senza fermare il sito).
log "Dump del database..."
$COMPOSE exec -T mysql sh -c \
  'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot --single-transaction --routines --triggers --no-tablespaces --databases devnotes' \
  | gzip -9 | $AGE -r "$RECIPIENT" > "$DB_FILE.partial"
mv "$DB_FILE.partial" "$DB_FILE"

# 2) Immagini: il volume di MinIO, letto da un container temporaneo (i file caricati non cambiano mai).
log "Archivio delle immagini..."
MINIO_ID="$($COMPOSE ps -q minio)"
[ -n "$MINIO_ID" ] || { log "ERRORE: il container minio non è in esecuzione"; exit 1; }
docker run --rm --volumes-from "$MINIO_ID":ro alpine tar -C /data -czf - . \
  | $AGE -r "$RECIPIENT" > "$MEDIA_FILE.partial"
mv "$MEDIA_FILE.partial" "$MEDIA_FILE"

log "Creati: $(basename "$DB_FILE") ($(du -h "$DB_FILE" | cut -f1)), $(basename "$MEDIA_FILE") ($(du -h "$MEDIA_FILE" | cut -f1))"

# 3) Conservazione: oltre KEEP_DAYS giorni i backup si cancellano (così anche gli account eliminati
#    spariscono dai backup entro quel tempo, come dice l'informativa privacy).
find "$BACKUP_DIR" -maxdepth 1 -name 'devnotes-*.age' -mtime +"$KEEP_DAYS" -print -delete | sed 's/^/Cancellato: /'

# 4) Copia fuori dal server, con la stessa conservazione.
if [ -n "$RCLONE_REMOTE" ]; then
  log "Copia su $RCLONE_REMOTE..."
  rclone copy "$DB_FILE" "$RCLONE_REMOTE"
  rclone copy "$MEDIA_FILE" "$RCLONE_REMOTE"
  rclone delete --min-age "${KEEP_DAYS}d" --include 'devnotes-*.age' "$RCLONE_REMOTE"
else
  log "ATTENZIONE: RCLONE_REMOTE non impostato, il backup resta solo su questo server."
fi

log "Backup completato."
