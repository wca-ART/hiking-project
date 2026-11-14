/**
 * 坐标系转换（WGS-84 ⇄ GCJ-02）
 *
 * 依据 docs/contracts/coordinate.md：
 *   - 数据库 / 后端接口 / 轨迹一律 WGS-84
 *   - 高德、腾讯等国内底图是 GCJ-02
 *   - 显示前 WGS-84 → GCJ-02；用户在地图上点出来的点，存库前 GCJ-02 → WGS-84
 *   - **绝不允许把 GCJ 坐标写进数据库**
 *
 * 这里不使用暴力 euclidean 近似：GCJ 偏移公式只有正向（WGS→GCJ）解析式，
 * 反向用不动点迭代，5 次迭代精度优于 0.5m。
 */

const PI = Math.PI
const A = 6378245.0
const EE = 0.00669342162296594323

/** 粗略的中国边界框（不含港澳台精细化判断，够本项目用） */
export function outOfChina(lng: number, lat: number): boolean {
  if (lng < 73.66 || lng > 135.05) return true
  if (lat < 3.86 || lat > 53.55) return true
  return false
}

function transformLat(x: number, y: number): number {
  let ret =
    -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x))
  ret += ((20.0 * Math.sin(6.0 * x * PI) + 20.0 * Math.sin(2.0 * x * PI)) * 2.0) / 3.0
  ret += ((20.0 * Math.sin(y * PI) + 40.0 * Math.sin((y / 3.0) * PI)) * 2.0) / 3.0
  ret += ((160.0 * Math.sin((y / 12.0) * PI) + 320 * Math.sin((y * PI) / 30.0)) * 2.0) / 3.0
  return ret
}

function transformLng(x: number, y: number): number {
  let ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x))
  ret += ((20.0 * Math.sin(6.0 * x * PI) + 20.0 * Math.sin(2.0 * x * PI)) * 2.0) / 3.0
  ret += ((20.0 * Math.sin(x * PI) + 40.0 * Math.sin((x / 3.0) * PI)) * 2.0) / 3.0
  ret += ((150.0 * Math.sin((x / 12.0) * PI) + 300.0 * Math.sin((x / 30.0) * PI)) * 2.0) / 3.0
  return ret
}

/** WGS-84 → GCJ-02（显示用） */
export function wgs84ToGcj02(lng: number, lat: number): [number, number] {
  if (outOfChina(lng, lat)) return [lng, lat]
  let dLat = transformLat(lng - 105.0, lat - 35.0)
  let dLng = transformLng(lng - 105.0, lat - 35.0)
  const radLat = (lat / 180.0) * PI
  let magic = Math.sin(radLat)
  magic = 1 - EE * magic * magic
  const sqrtMagic = Math.sqrt(magic)
  dLat = (dLat * 180.0) / (((A * (1 - EE)) / (magic * sqrtMagic)) * PI)
  dLng = (dLng * 180.0) / ((A / sqrtMagic) * Math.cos(radLat) * PI)
  return [lng + dLng, lat + dLat]
}

/** GCJ-02 → WGS-84（入库用），迭代逼近，默认 5 次误差 <0.5m */
export function gcj02ToWgs84(lng: number, lat: number, iterations = 5): [number, number] {
  if (outOfChina(lng, lat)) return [lng, lat]
  let wLng = lng
  let wLat = lat
  for (let i = 0; i < iterations; i++) {
    const [gLng, gLat] = wgs84ToGcj02(wLng, wLat)
    wLng -= gLng - lng
    wLat -= gLat - lat
  }
  return [wLng, wLat]
}

/** 批量：[lng, lat] 数组，direction = 'toGcj' 显示用 / 'toWgs' 入库用 */
export function convertLine(line: number[][], direction: 'toGcj' | 'toWgs'): number[][] {
  const fn = direction === 'toGcj' ? wgs84ToGcj02 : gcj02ToWgs84
  return line.map(([lng, lat]) => {
    const [x, y] = fn(lng, lat)
    return [Number(x.toFixed(7)), Number(y.toFixed(7))]
  })
}

/** 入库前统一保留 7 位小数（≈1cm） */
export function round7(lng: number, lat: number): [number, number] {
  return [Number(lng.toFixed(7)), Number(lat.toFixed(7))]
}