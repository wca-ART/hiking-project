#!/usr/bin/env bash
# 提交前自检。用法：bash scripts/verify.sh [backend|web|app|all]
# 任何一步失败立即退出非 0；CI 与本地都跑这一条。
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TARGET="${1:-all}"

info() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }
ok()   { printf '\033[1;32m  ✓ %s\033[0m\n' "$*"; }
fail() { printf '\033[1;31m  ✗ %s\033[0m\n' "$*"; exit 1; }

# ---------- 后端 ----------
# 中文路径下（例如 C:\Users\xxx\Desktop\徒步报备），MSYS 把 cwd 传给 mvn.cmd 时会按 ANSI
# 代码页转换，Maven 读到乱码路径，直接报 "no POM in this directory"。探测到就建一个
# ASCII 目录联接，从那边用 -f 打包；产物仍写回真实目录，不影响结果。
verify_backend() {
  info "后端：编译 + 打包"
  if ! command -v mvn >/dev/null 2>&1; then
    if [ -x /tmp/mvnhome/apache-maven-3.9.9/bin/mvn ]; then
      MVN=/tmp/mvnhome/apache-maven-3.9.9/bin/mvn
    else
      fail "没找到 mvn，也找不到 /tmp/mvnhome 下的临时 Maven"
    fi
  else
    MVN=mvn
  fi

  if ! ( cd "$ROOT/backend" && "$MVN" -B -q package ); then
    if printf '%s' "$ROOT" | LC_ALL=C grep -q '[^ -~]' && command -v cmd >/dev/null 2>&1; then
      LINK=/c/Users/${USERNAME:-$USER}/hiking-mvn-build
      [ -e "$LINK" ] || cmd //c mklink //J "$(cygpath -w "$LINK")" "$(cygpath -w "$ROOT")" >/dev/null \
        || fail "建不了 ASCII 目录联接 $LINK"
      info "路径含中文，改用 ASCII 联接重试：$LINK"
      "$MVN" -B -q -f "$LINK/backend/pom.xml" package || fail "后端构建失败"
    else
      fail "后端构建失败"
    fi
  fi
  test -f "$ROOT/backend/boot/target/hiking-backend.jar" || fail "没产出 hiking-backend.jar"
  ok "hiking-backend.jar 已产出"
}

# ---------- 前端 ----------
verify_web() {
  info "管理端：类型检查 + 构建"
  ( cd "$ROOT/web" && npm run build ) || fail "web 构建失败"
  test -f "$ROOT/web/dist/index.html" || fail "web/dist 缺少 index.html"
  ok "web/dist 已产出"
}

# ---------- App ----------
verify_app() {
  info "App：pages.json 合法性 + 页面文件存在"
  # Windows 的 python 不认 /c/... 这种 MSYS 路径，先转成 C:\...
  APP_DIR="$ROOT/app"
  if command -v cygpath >/dev/null 2>&1; then APP_DIR="$(cygpath -w "$APP_DIR")"; fi
  APP_DIR="$APP_DIR" PYTHONIOENCODING=utf-8 python - <<'PY' || exit 1
import json, os, sys
root = os.environ["APP_DIR"]
with open(os.path.join(root, "pages.json"), encoding="utf-8") as f:
    data = json.load(f)
pages = data.get("pages") or []
if not pages:
    print("  [x] pages.json 里没有任何页面")
    sys.exit(1)
missing = [p["path"] for p in pages if not os.path.exists(os.path.join(root, p["path"] + ".uvue"))]
if missing:
    print("  [x] pages.json 登记了但文件不存在: " + ", ".join(missing))
    sys.exit(1)
print("  [ok] pages.json 与页面文件一致 (共 %d 个页面)" % len(pages))
PY
  # .uts / .uvue 无法本地编译校验，只能靠 HBuilderX 打开 app/ 目录跑一次
  ok "App 结构检查通过（真机运行需 HBuilderX）"
}

case "$TARGET" in
  backend) verify_backend ;;
  web)     verify_web ;;
  app)     verify_app ;;
  all)     verify_backend; verify_web; verify_app ;;
  *)       fail "未知参数：$TARGET（可选 backend|web|app|all）" ;;
esac

printf '\n\033[1;32m全部通过\033[0m\n'