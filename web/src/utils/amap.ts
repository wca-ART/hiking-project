/**
 * 高德地图 JS API 2.0 加载器。
 *
 * Key 的来源优先级：localStorage（页面内填写）> 构建期环境变量。
 * 2021-12 之后申请的 JS API Key 还需要「安全密钥」，两者必须配对使用。
 */

const KEY_STORAGE = 'hiking.amap.webkey'
const SECURITY_STORAGE = 'hiking.amap.websecurity'

declare global {
  interface Window {
    AMap?: any
    _AMapSecurityConfig?: { securityJsCode?: string }
  }
}

function envOf(name: string): string {
  const env = (import.meta as unknown as { env?: Record<string, string> }).env
  return env && env[name] ? String(env[name]) : ''
}

export function getAmapKey(): string {
  return localStorage.getItem(KEY_STORAGE) || envOf('VITE_AMAP_JS_KEY')
}

export function getAmapSecurity(): string {
  return localStorage.getItem(SECURITY_STORAGE) || envOf('VITE_AMAP_JS_SECURITY')
}

export function hasAmapKey(): boolean {
  return !!getAmapKey()
}

export function saveAmapKey(key: string, security: string): void {
  localStorage.setItem(KEY_STORAGE, key.trim())
  localStorage.setItem(SECURITY_STORAGE, security.trim())
}

export function clearAmapKey(): void {
  localStorage.removeItem(KEY_STORAGE)
  localStorage.removeItem(SECURITY_STORAGE)
}

let loading: Promise<any> | null = null

/** 加载高德 JS API（只加载一次）；未配置 Key 时直接拒绝。 */
export function loadAmap(): Promise<any> {
  if (window.AMap) {
    return Promise.resolve(window.AMap)
  }
  if (loading) {
    return loading
  }
  const key = getAmapKey()
  if (!key) {
    return Promise.reject(new Error('未配置高德地图 Web 端 Key'))
  }
  const security = getAmapSecurity()
  if (security) {
    window._AMapSecurityConfig = { securityJsCode: security }
  }
  loading = new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.async = true
    script.src =
      'https://webapi.amap.com/maps?v=2.0&key=' +
      encodeURIComponent(key) +
      '&plugin=AMap.Scale,AMap.ToolBar,AMap.Geocoder'
    script.onload = () => {
      if (window.AMap) {
        resolve(window.AMap)
      } else {
        reject(new Error('地图脚本已加载，但 AMap 未初始化（通常是 Key 或安全密钥不对）'))
      }
    }
    script.onerror = () => reject(new Error('高德地图脚本加载失败，请检查网络与 Key'))
    document.head.appendChild(script)
  })
  loading.catch(() => {
    loading = null
  })
  return loading
}

/** 求线里程（米）：优先用高德内置算法，失败时退回 haversine。 */
export function lineDistanceM(points: number[][]): number {
  if (!points || points.length < 2) {
    return 0
  }
  const AMap = window.AMap
  try {
    if (AMap && AMap.GeometryUtil && AMap.GeometryUtil.distanceOfLine) {
      return Math.round(
        AMap.GeometryUtil.distanceOfLine(points.map((p) => [p[0], p[1]]))
      )
    }
  } catch {
    /* 落到下面的 haversine */
  }
  let sum = 0
  for (let i = 1; i < points.length; i += 1) {
    sum += haversine(points[i - 1], points[i])
  }
  return Math.round(sum)
}

function haversine(a: number[], b: number[]): number {
  const R = 6371008.8
  const rad = Math.PI / 180
  const dLat = (b[1] - a[1]) * rad
  const dLng = (b[0] - a[0]) * rad
  const s =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(a[1] * rad) * Math.cos(b[1] * rad) * Math.sin(dLng / 2) * Math.sin(dLng / 2)
  return 2 * R * Math.asin(Math.min(1, Math.sqrt(s)))
}

export function formatDistance(meters: number): string {
  if (!meters) {
    return '0 m'
  }
  return meters >= 1000 ? (meters / 1000).toFixed(2) + ' km' : Math.round(meters) + ' m'
}

/** 别名：组件里用到的是 lineDistance。 */
export const lineDistance = lineDistanceM