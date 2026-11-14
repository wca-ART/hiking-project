#!/usr/bin/env bash
# 本机（没有 Docker 的时候）跑后端用的数据库。
#
# 干什么：把本机已装的 PostgreSQL 的 bin/lib/share 复制到用户目录，装上 PostGIS，
# 再 initdb 一个独立集群跑在 5433 端口。**完全不动系统里那一份**（D:\postgresql 需要
# 管理员权限才能写，我们绕开它）。
#
# 用法：
#   bash scripts/local-pg.sh init [PostGIS解压目录]   # 首次：复制 + 装 PostGIS + 建库
#   bash scripts/local-pg.sh start                    # 起集群（5433）
#   bash scripts/local-pg.sh stop                     # 停集群
#   bash scripts/local-pg.sh status                   # 看状态
#   bash scripts/local-pg.sh psql [参数...]           # 连进去（默认 hiking 库）
#
# 环境变量：PGHOME（默认 ~/pgsql18）、PGPORT（默认 5433）、
#           PG_SOURCE（系统 PostgreSQL 安装目录，默认 /d/postgresql）、
#           PG_ADMIN_PASSWORD（postgres 超级用户密码，默认 123456）
#
# PostGIS 包（Windows x64、对应 PostgreSQL 大版本）：
#   https://download.osgeo.org/postgis/windows/pg18/postgis-bundle-pg18-3.6.2x64.zip
# 单连接很慢（~20KB/s），可以用 8 路分段并发下载再拼回来。
set -euo pipefail

PGHOME="${PGHOME:-$HOME/pgsql18}"
PGPORT="${PGPORT:-5433}"
PG_SOURCE="${PG_SOURCE:-/d/postgresql}"
PG_ADMIN_PASSWORD="${PG_ADMIN_PASSWORD:-123456}"
DATA="$PGHOME/data"
LOG="$PGHOME/pg.log"
PW_FILE="$PGHOME/.pgpass.tmp"

win() { cygpath -w "$1"; }

need_exe() {
  if [ ! -x "$PGHOME/bin/$1.exe" ]; then
    echo "找不到 $PGHOME/bin/$1.exe —— 先跑：bash scripts/local-pg.sh init <PostGIS解压目录>" >&2
    exit 1
  fi
}

case "${1:-}" in
  init)
    POSTGIS_DIR="${2:-}"
    echo "==> 1/4 复制 $PG_SOURCE 的 bin/lib/share 到 $PGHOME"
    mkdir -p "$PGHOME"
    for d in bin lib share; do
      if [ ! -d "$PG_SOURCE/$d" ]; then
        echo "缺少 $PG_SOURCE/$d，请确认 PG_SOURCE 指向 PostgreSQL 安装目录" >&2
        exit 1
      fi
      cp -r "$PG_SOURCE/$d" "$PGHOME/"
    done

    if [ -n "$POSTGIS_DIR" ]; then
      echo "==> 2/4 安装 PostGIS（来自 $POSTGIS_DIR）"
      [ -f "$POSTGIS_DIR/lib/postgis-3.dll" ] || { echo "不是解压后的 PostGIS bundle 目录" >&2; exit 1; }
      # 扩展 DLL：全部拷（与 PG 自身 DLL 不重名）
      cp "$POSTGIS_DIR"/lib/*.dll "$PGHOME/lib/"
      # 依赖 DLL / 工具：只补缺失的（libssl、libcurl、zlib 等系统里已有一份，别覆盖）
      for f in "$POSTGIS_DIR"/bin/*.dll "$POSTGIS_DIR"/bin/*.exe; do
        [ -e "$f" ] || continue
        base="$(basename "$f")"
        [ -e "$PGHOME/bin/$base" ] || cp "$f" "$PGHOME/bin/$base"
      done
      # 扩展 SQL：只要 postgis 系（bundle 里还带 pgrouting/pointcloud/h3，本项目用不到）
      mkdir -p "$PGHOME/share/extension" "$PGHOME/share/contrib"
      (cd "$POSTGIS_DIR/share/extension" && cp $(ls | grep -Ei '^(postgis|address_standardizer)') "$PGHOME/share/extension/")
      [ -d "$POSTGIS_DIR/share/contrib/postgis-3.6" ] && cp -r "$POSTGIS_DIR/share/contrib/postgis-3.6" "$PGHOME/share/contrib/"
    else
      echo "==> 2/4 跳过 PostGIS（没给解压目录；只有 PG 没有 PostGIS 时迁移会失败）"
    fi

    echo "==> 3/4 initdb（端口 $PGPORT）"
    printf '%s\n' "$PG_ADMIN_PASSWORD" > "$PW_FILE"
    "$PGHOME/bin/initdb.exe" -D "$(win "$DATA")" -U postgres \
      --pwfile="$(win "$PW_FILE")" --encoding=UTF8 --locale=C >/dev/null
    rm -f "$PW_FILE"
    sed -i "s/^#*port = .*/port = $PGPORT/" "$DATA/postgresql.conf"
    sed -i "s/^#*listen_addresses = .*/listen_addresses = '127.0.0.1'/" "$DATA/postgresql.conf"

    echo "==> 4/4 起库 + 建角色/库 + 装 PostGIS"
    "$0" start
    export PGPASSWORD="$PG_ADMIN_PASSWORD"
    PSQL="$PGHOME/bin/psql.exe"
    "$PSQL" -h 127.0.0.1 -p "$PGPORT" -U postgres -c "create role hiking login password 'hiking' createdb" || true
    "$PSQL" -h 127.0.0.1 -p "$PGPORT" -U postgres -c "create database hiking owner hiking" || true
    # postgis 不是 trusted 扩展，必须以超级用户建；迁移脚本里的 IF NOT EXISTS 就变成空操作
    "$PSQL" -h 127.0.0.1 -p "$PGPORT" -U postgres -d hiking -c "create extension if not exists postgis"
    "$PSQL" -h 127.0.0.1 -p "$PGPORT" -U postgres -d hiking -c "select postgis_version()"
    echo
    echo "好了。后端这样起："
    echo "  DB_URL='jdbc:postgresql://127.0.0.1:$PGPORT/hiking' DB_USER=hiking DB_PASSWORD=hiking \\"
    echo "    java -jar backend/boot/target/hiking-backend.jar"
    ;;

  start)
    need_exe pg_ctl
    # 注意：必须把 pg_ctl 的输出丢掉。它起的 postgres 子进程会继承 stdout，
    # 不重定向的话 bash 会一直等到管道关闭（表现为「起来了但命令不返回」）。
    if ! "$PGHOME/bin/pg_ctl.exe" -D "$(win "$DATA")" -l "$(win "$LOG")" -w start >/dev/null 2>&1; then
      echo "启动失败，日志尾部：" >&2
      tail -20 "$LOG" >&2
      exit 1
    fi
    echo "PostgreSQL 已在 127.0.0.1:$PGPORT 监听（日志 $LOG）"
    ;;

  stop)
    need_exe pg_ctl
    "$PGHOME/bin/pg_ctl.exe" -D "$(win "$DATA")" -m fast -w stop
    ;;

  status)
    need_exe pg_isready
    "$PGHOME/bin/pg_isready.exe" -h 127.0.0.1 -p "$PGPORT" || true
    ;;

  psql)
    shift || true
    need_exe psql
    PGPASSWORD=hiking "$PGHOME/bin/psql.exe" -h 127.0.0.1 -p "$PGPORT" -U hiking -d hiking "$@"
    ;;

  *)
    sed -n '2,26p' "$0"
    exit 1
    ;;
esac