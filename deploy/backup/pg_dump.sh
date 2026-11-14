#!/usr/bin/env bash
# 每日全量备份：pg_dump 自定义格式（可并行恢复）+ 保留 7 天
# 用法：docker compose exec -T postgres /backup/pg_dump.sh
set -euo pipefail

DB_NAME="${DB_NAME:-hiking}"
DB_USER="${DB_USER:-hiking}"
KEEP_DAYS="${KEEP_DAYS:-7}"
STAMP="$(date +%Y%m%d-%H%M%S)"
OUT_DIR="${OUT_DIR:-/backup}"

mkdir -p "$OUT_DIR"
FILE="$OUT_DIR/${DB_NAME}-${STAMP}.dump"

echo "[$(date '+%F %T')] 开始备份 $DB_NAME → $FILE"
pg_dump -U "$DB_USER" -d "$DB_NAME" -Fc -f "$FILE"

# 校验：能读出目录才算成功
pg_restore -l "$FILE" > /dev/null
echo "[$(date '+%F %T')] 备份完成，大小 $(du -h "$FILE" | cut -f1)"

echo "[$(date '+%F %T')] 清理 $KEEP_DAYS 天前的备份"
find "$OUT_DIR" -name "${DB_NAME}-*.dump" -type f -mtime "+$KEEP_DAYS" -print -delete