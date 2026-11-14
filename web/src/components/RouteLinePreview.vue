<script setup lang="ts">
import { computed } from 'vue'

/**
 * 把经纬度折线用纯 SVG 画成示意图（不依赖地图库）。
 * 管理端用来同时预览「用户预定的路线」和「实际轨迹」。
 */
const props = withDefaults(
  defineProps<{
    line?: number[][]
    height?: number
    color?: string
  }>(),
  {
    line: () => [],
    height: 320,
    color: '#409eff'
  }
)

const width = 600
const pad = 24

const points = computed(() => {
  const line = props.line ?? []
  if (line.length < 1) {
    return []
  }
  const lngs = line.map((p) => p[0])
  const lats = line.map((p) => p[1])
  const minLng = Math.min(...lngs)
  const maxLng = Math.max(...lngs)
  const minLat = Math.min(...lats)
  const maxLat = Math.max(...lats)
  const spanLng = maxLng - minLng || 1e-6
  const spanLat = maxLat - minLat || 1e-6
  const innerW = width - pad * 2
  const innerH = props.height - pad * 2
  return line.map((p) => ({
    x: ((p[0] - minLng) / spanLng) * innerW + pad,
    y: props.height - pad - ((p[1] - minLat) / spanLat) * innerH
  }))
})

const path = computed(() =>
  points.value.map((p, i) => `${i === 0 ? 'M' : 'L'}${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' ')
)

const start = computed(() => points.value[0])
const end = computed(() => points.value[points.value.length - 1])
</script>

<template>
  <div v-if="!line || line.length === 0" style="color: #909399; font-size: 13px">暂无路线坐标</div>
  <div v-else-if="line.length === 1" style="color: #909399; font-size: 13px">
    仅 1 个点：{{ line[0][0].toFixed(5) }}, {{ line[0][1].toFixed(5) }}
  </div>
  <div v-else>
    <svg
      :viewBox="`0 0 ${width} ${height}`"
      style="width: 100%; max-width: 720px; background: #fafafa; border: 1px solid #ebeef5"
    >
      <path :d="path" fill="none" :stroke="color" stroke-width="2" stroke-linejoin="round" />
      <circle v-if="start" :cx="start.x" :cy="start.y" r="5" fill="#67c23a" />
      <circle v-if="end" :cx="end.x" :cy="end.y" r="5" fill="#f56c6c" />
    </svg>
    <div style="font-size: 12px; color: #909399; margin-top: 4px">
      共 {{ line.length }} 个点 · 起点 {{ line[0][0].toFixed(5) }}, {{ line[0][1].toFixed(5) }} · 终点
      {{ line[line.length - 1][0].toFixed(5) }}, {{ line[line.length - 1][1].toFixed(5) }}
    </div>
  </div>
</template>