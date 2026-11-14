#!/usr/bin/env bash
# 接口冒烟：起好后端后跑一遍主链路。用法：bash scripts/smoke.sh [BASE_URL]
# 默认 http://localhost:8080 ；需要 jq（没有 jq 会退化成 grep 判断）
set -euo pipefail

BASE="${1:-http://localhost:8080}"
API="$BASE/api/v1"
SUFFIX="$(date +%s)"

pass=0
fail=0

step() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }
ok()   { printf '\033[1;32m  ✓ %s\033[0m\n' "$*"; pass=$((pass+1)); }
bad()  { printf '\033[1;31m  ✗ %s\033[0m\n' "$*"; fail=$((fail+1)); }

# 取 JSON 里的字符串字段（优先 jq）
jget() {
  local json="$1" key="$2"
  if command -v jq >/dev/null 2>&1; then
    printf '%s' "$json" | jq -r "$key // empty"
  else
    printf '%s' "$json" | sed -n "s/.*\"$3\":\"\\([^\"]*\\)\".*/\\1/p"
  fi
}

# 统一 POST：正文一律从 stdin 读（--data-binary @-）。
# 原因：Windows 下 curl.exe 的命令行参数会按 ANSI 代码页转换，-d '{"realName":"冒烟测试"}'
# 里的中文会变成 GBK 字节，后端 Jackson 报 `Invalid UTF-8 middle byte 0xcc`。
# 走 stdin 时字节不被改动，保持 UTF-8。
# 用法：json_post <url> [bearer-token] <<'JSON' ... JSON
json_post() {
  local url="$1" token="${2:-}"
  if [ -n "$token" ]; then
    curl -sS -X POST "$url" -H 'Content-Type: application/json' \
      -H "Authorization: Bearer $token" --data-binary @-
  else
    curl -sS -X POST "$url" -H 'Content-Type: application/json' --data-binary @-
  fi
}

step "健康检查"
health="$(curl -fsS "$BASE/actuator/health" || true)"
case "$health" in
  *'"status":"UP"'*) ok "actuator/health = UP" ;;
  *) bad "健康检查失败：$health" ;;
esac

step "管理端登录（默认 admin / Admin@123456）"
admin_json="$(json_post "$API/admin/auth/login" <<'JSON'
{"username":"admin","password":"Admin@123456"}
JSON
)"
admin_token="$(jget "$admin_json" '.data.accessToken' accessToken)"
if [ -n "$admin_token" ]; then ok "管理员拿到 accessToken"; else bad "管理员登录失败：$admin_json"; fi

step "路线列表"
routes="$(curl -sS "$API/app/routes" -H "Authorization: Bearer ${admin_token:-x}")"
route_id="$(jget "$routes" '.data[0].id' id)"
if [ -n "$route_id" ]; then ok "路线可读，首条 id=$route_id"; else bad "路线列表为空或失败：$routes"; fi

step "注册出行者 u$SUFFIX"
reg="$(json_post "$API/app/auth/register" <<JSON
{
  "username": "u$SUFFIX",
  "password": "Test@123456",
  "realName": "冒烟测试",
  "idCard": "330106199001011234",
  "phone": "13800001234",
  "emergencyContactName": "家属",
  "emergencyContactPhone": "13900001234"}
JSON
)"
user_token="$(jget "$reg" '.data.accessToken' accessToken)"
if [ -n "$user_token" ]; then ok "注册成功并返回 token"; else bad "注册失败：$reg"; fi

step "创建报备 + 提交 + 打卡"
now="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
end="$(date -u -d '+6 hours' +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date -u -v+6H +%Y-%m-%dT%H:%M:%SZ)"
created="$(json_post "$API/app/filings" "${user_token:-x}" <<JSON
{
  "routeId": ${route_id:-1},
  "planStartAt": "$now",
  "planEndAt": "$end",
  "checkInIntervalMin": 30,
  "remark": "smoke",
  "companionUsernames": [],
  "submit": true}
JSON
)"
filing_id="$(jget "$created" '.data.id' id)"
if [ -n "$filing_id" ]; then ok "报备已创建并提交，id=$filing_id"; else bad "创建报备失败：$created"; fi

receipt="$(jget "$created" '.data.receiptNo' receiptNo)"
if [ -n "$receipt" ]; then ok "回执号 $receipt"; else bad "没生成回执号（同行人未确认时会停在 SUBMITTED）"; fi

checkin="$(curl -sS -X POST "$API/app/filings/${filing_id:-0}/checkin" -H "Authorization: Bearer ${user_token:-x}")"
next="$(jget "$checkin" '.data.nextCheckInAt' nextCheckInAt)"
if [ -n "$next" ]; then ok "打卡成功，下次 $next"; else bad "打卡失败：$checkin"; fi

step "轨迹上报（两点）"
track="$(json_post "$API/app/tracks/points" "${user_token:-x}" <<JSON
{
  "filingId": ${filing_id:-0},
  "points": [
    {"clientPointId": "smoke-a-$SUFFIX", "lng": 120.1280, "lat": 30.2450, "accuracy": 8, "capturedAt": "$now"},
    {"clientPointId": "smoke-b-$SUFFIX", "lng": 120.1295, "lat": 30.2462, "accuracy": 9, "capturedAt": "$now"}
  ]}
JSON
)"
accepted="$(jget "$track" '.data.accepted' accepted)"
if [ "${accepted:-0}" -ge 1 ] 2>/dev/null; then ok "已接收 $accepted 个点"; else bad "轨迹上报失败：$track"; fi

step "管理端发布预警并读回"
warn="$(json_post "$API/admin/warnings" "${admin_token:-x}" <<JSON
{
  "type": "WEATHER", "level": "HIGH", "title": "冒烟测试预警",
  "content": "雷阵雨，注意避险", "routeId": ${route_id:-1}}
JSON
)"
warn_id="$(jget "$warn" '.data.id' id)"
if [ -n "$warn_id" ]; then ok "预警已发布 id=$warn_id"; else bad "发布预警失败：$warn"; fi

mine="$(curl -sS "$API/app/warnings" -H "Authorization: Bearer ${user_token:-x}")"
case "$mine" in
  *冒烟测试预警*) ok "出行者能看到该预警" ;;
  *) bad "出行者收不到预警：$mine" ;;
esac

step "管理端查看回放（抽稀）"
playback="$(curl -sS "$API/admin/tracks/${filing_id:-0}?tolerance=5" -H "Authorization: Bearer ${admin_token:-x}")"
case "$playback" in
  *pointCount*) ok "回放接口可用" ;;
  *) bad "回放接口异常：$playback" ;;
esac

printf '\n通过 %d 项，失败 %d 项\n' "$pass" "$fail"
[ "$fail" -eq 0 ]