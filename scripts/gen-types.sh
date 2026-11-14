#!/usr/bin/env bash
# 从 docs/contracts/openapi.yaml 生成 web/src/types/api.d.ts
# 需要 node（npx 会自动拉 openapi-typescript）。
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SPEC="$ROOT/docs/contracts/openapi.yaml"
OUT="$ROOT/web/src/types/openapi.d.ts"

[ -f "$SPEC" ] || { echo "找不到 $SPEC"; exit 1; }

# 生成到独立文件，避免覆盖手写的 api.d.ts（手写文件里还有 PageResult 等辅助类型）
npx --yes openapi-typescript@7 "$SPEC" -o "$OUT"

echo "已生成 $OUT"
echo "提示：页面里用 import type { components } from '@/types/openapi' 取 DTO 类型。"