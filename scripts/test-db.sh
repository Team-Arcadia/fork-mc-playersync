#!/usr/bin/env bash
# Throwaway MariaDB for testing PlayerSync without root, Docker or a system install.
# Usage: scripts/test-db.sh start|stop|status|sql "<query>"|clean
# Binaries come from the Debian packages (apt-get download + dpkg-deb -x, no sudo);
# data lives under $PS_DB_DIR and is wiped by `clean`. Listens on 127.0.0.1 only.
set -euo pipefail

DIR=${PS_DB_DIR:-/tmp/playersync-mariadb}
PORT=${PS_DB_PORT:-3307}
DB=playersync
DB_USER=playersync
DB_PASS=pleaseChangeThisPassword

ROOT=$DIR/root
DATA=$DIR/data
SOCK=$DIR/mariadb.sock
export LD_LIBRARY_PATH=$ROOT/usr/lib/x86_64-linux-gnu${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}

fetch_binaries() {
  [ -x "$ROOT/usr/sbin/mariadbd" ] && return
  local dl=$DIR/debs
  mkdir -p "$dl" "$ROOT"
  (cd "$dl" && apt-get download mariadb-server mariadb-server-core mariadb-client \
    mariadb-client-core mariadb-common liburing2 >/dev/null)
  for deb in "$dl"/*.deb; do dpkg-deb -x "$deb" "$ROOT"; done
}

client() { "$ROOT/usr/bin/mariadb" --protocol=socket -S "$SOCK" -uroot "$@"; }

running() { [ -S "$SOCK" ] && client -e 'select 1' >/dev/null 2>&1; }

start() {
  fetch_binaries
  if running; then echo "already running on 127.0.0.1:$PORT"; return; fi
  if [ ! -d "$DATA/mysql" ]; then
    "$ROOT/usr/bin/mariadb-install-db" --no-defaults --basedir="$ROOT/usr" --datadir="$DATA" \
      --auth-root-authentication-method=normal --skip-test-db >"$DIR/install.log" 2>&1 \
      || { tail -20 "$DIR/install.log"; exit 1; }
  fi
  setsid "$ROOT/usr/sbin/mariadbd" --no-defaults --basedir="$ROOT/usr" --datadir="$DATA" \
    --lc-messages-dir="$ROOT/usr/share/mariadb" --bind-address=127.0.0.1 --port="$PORT" \
    --socket="$SOCK" --pid-file="$DIR/mariadb.pid" --character-set-server=utf8mb4 \
    --innodb-buffer-pool-size=64M --max-connections=100 >"$DIR/server.log" 2>&1 &
  for _ in $(seq 60); do running && break; sleep 1; done
  running || { tail -30 "$DIR/server.log"; exit 1; }
  client -e "create database if not exists $DB character set utf8mb4;
    create user if not exists '$DB_USER'@'%' identified by '$DB_PASS';
    grant all on $DB.* to '$DB_USER'@'%'; flush privileges;"
  echo "up on 127.0.0.1:$PORT, db=$DB user=$DB_USER (password in docker-compose.yml)"
}

stop() {
  [ -f "$DIR/mariadb.pid" ] || { echo "not running"; return; }
  local pid; pid=$(cat "$DIR/mariadb.pid")
  kill "$pid" 2>/dev/null || true
  for _ in $(seq 30); do kill -0 "$pid" 2>/dev/null || break; sleep 1; done
  echo stopped
}

case ${1:-} in
  start) start ;;
  stop) stop ;;
  status) running && echo "running on 127.0.0.1:$PORT" || { echo "stopped"; exit 1; } ;;
  sql) shift; client "$DB" -e "$1" ;;
  clean) stop; rm -rf "$DATA" "$DIR/mariadb.sock" "$DIR/mariadb.pid" "$DIR"/*.log ;;
  *) echo "usage: $0 start|stop|status|sql \"<query>\"|clean" >&2; exit 2 ;;
esac
