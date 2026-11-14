<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { formatDistance, hasAmapKey, lineDistance, loadAmap } from '@/utils/amap'
import { gcj02ToWgs84, wgs84ToGcj02 } from '@/utils/coord'

/**
 * 高德地图点划编辑器：在地图上依次点击落点，自动连线；点位可拖动、可右键删除。
 * modelValue 是 [[lng, lat], ...]（与后端 line 字段一致，**WGS-84**）。
 * 高德底图是 GCJ-02，所以显示前 WGS→GCJ，落点/拖动后 GCJ→WGS 再 emit，
 * 保证存进库里的永远是 WGS-84（见 docs/contracts/coordinate.md）。
 */
const props = withDefaults(
  defineProps<{
    modelValue: number[][]
    height?: number
    center?: number[] | null
    zoom?: number
    readonly?: boolean
  }>(),
  { height: 400, center: null, zoom: 13, readonly: false }
)

const emit = defineEmits<{
  (e: 'update:modelValue', v: number[][]): void
  (e: 'need-key'): void
}>()

const mapEl = ref<HTMLDivElement | null>(null)
const ready = ref(false)
const error = ref('')
const keyMissing = ref(!hasAmapKey())

let amap: any = null
let map: any = null
let polyline: any = null
const markers: any[] = []
let markerBusy = false
let fitted = false

const points = computed(() => props.modelValue ?? [])
/** 高德底图是 GCJ-02，渲染一律走这份换算后的点 */
const gcjPoints = computed(() => points.value.map((p) => wgs84ToGcj02(p[0], p[1])))
const distanceText = computed(() => formatDistance(lineDistance(props.modelValue ?? [])))

function centerOf(): number[] {
  if (props.center && props.center.length >= 2) {
    return wgs84ToGcj02(props.center[0], props.center[1])
  }
  const pts = props.modelValue ?? []
  if (pts.length > 0) {
    return wgs84ToGcj02(pts[0][0], pts[0][1])
  }
  return [120.13, 30.25]
}

function clearOverlays() {
  if (!map) {
    return
  }
  if (polyline) {
    map.remove(polyline)
    polyline = null
  }
  markers.forEach((m) => map.remove(m))
  markers.splice(0, markers.length)
}

function render(fit = false) {
  if (!map) {
    return
  }
  clearOverlays()
  const pts = gcjPoints.value
  pts.forEach((p, index) => {
    const marker = new amap.Marker({
      position: [p[0], p[1]],
      draggable: !props.readonly,
      cursor: props.readonly ? 'default' : 'move',
      label: {
        content: String(index + 1),
        direction: 'top',
        offset: new amap.Pixel(0, -4)
      }
    })
    marker.on('click', () => {
      markerBusy = true
      setTimeout(() => {
        markerBusy = false
      }, 80)
    })
    if (!props.readonly) {
      marker.on('dragend', (event: any) => {
        const pos = event.lnglat ?? marker.getPosition()
        const [wLng, wLat] = gcj02ToWgs84(pos.getLng(), pos.getLat())
        const next = props.modelValue.map((row) => [row[0], row[1]])
        next[index] = [Number(wLng.toFixed(7)), Number(wLat.toFixed(7))]
        emit('update:modelValue', next)
      })
      marker.on('rightclick', () => {
        const next = props.modelValue.filter((_, i) => i !== index)
        emit('update:modelValue', next)
      })
    }
    markers.push(marker)
    map.add(marker)
  })
  if (pts.length >= 2) {
    polyline = new amap.Polyline({
      path: pts.map((p) => [p[0], p[1]]),
      strokeColor: '#1677ff',
      strokeWeight: 5,
      strokeOpacity: 0.9,
      lineJoin: 'round',
      lineCap: 'round',
      showDir: true
    })
    map.add(polyline)
  }
  if (fit && pts.length >= 2) {
    map.setFitView(markers, false, [40, 40, 40, 40])
    fitted = true
  }
}

function onMapClick(event: any) {
  if (props.readonly || markerBusy) {
    return
  }
  const [wLng, wLat] = gcj02ToWgs84(event.lnglat.getLng(), event.lnglat.getLat())
  const next = props.modelValue.map((row) => [row[0], row[1]])
  next.push([Number(wLng.toFixed(7)), Number(wLat.toFixed(7))])
  emit('update:modelValue', next)
}

async function initMap() {
  error.value = ''
  ready.value = false
  keyMissing.value = !hasAmapKey()
  try {
    amap = await loadAmap()
  } catch (e) {
    error.value = (e as Error).message || '地图加载失败'
    return
  }
  if (!mapEl.value) {
    return
  }
  map = new amap.Map(mapEl.value, {
    zoom: props.zoom,
    center: centerOf(),
    viewMode: '2D',
    resizeEnable: true
  })
  try {
    map.addControl(new amap.Scale())
    map.addControl(new amap.ToolBar({ position: { top: '10px', right: '12px' } }))
  } catch {
    /* 控件加载失败不影响画线 */
  }
  map.setDefaultCursor(props.readonly ? 'default' : 'crosshair')
  map.on('click', onMapClick)
  ready.value = true
  render(true)
}

function undo() {
  if (points.value.length === 0) {
    return
  }
  emit('update:modelValue', props.modelValue.slice(0, -1))
}

function clearAll() {
  emit('update:modelValue', [])
}

function fitView() {
  if (map && markers.length > 1) {
    map.setFitView(markers, false, [40, 40, 40, 40])
  }
}

onMounted(initMap)

onBeforeUnmount(() => {
  if (map) {
    map.destroy()
    map = null
  }
})

watch(
  () => props.modelValue,
  () => {
    if (ready.value && !fitted) {
      render(true)
    } else {
      render(false)
    }
  },
  { deep: true }
)

defineExpose({ reload: initMap, fitView })
</script>

<template>
  <div class="line-editor" :style="{ height: height + 'px' }">
    <div ref="mapEl" class="line-editor__canvas" />
    <div v-if="!ready" class="line-editor__mask">
      <template v-if="keyMissing">
        <div class="line-editor__mask-title">还没有配置高德地图 Key</div>
        <div class="line-editor__mask-sub">地图要真底图，得先填「Web端(JS API)」Key</div>
        <el-button type="primary" size="small" @click="emit('need-key')">填写 Key</el-button>
      </template>
      <div v-else class="line-editor__mask-title">{{ error || '地图加载中…' }}</div>
    </div>
    <div class="line-editor__bar">
      <span class="line-editor__badge">{{ points.length }} 个节点 · {{ distanceText }}</span>
      <div class="line-editor__actions">
        <el-button size="small" :disabled="readonly || points.length === 0" @click="undo">撤销</el-button>
        <el-button size="small" :disabled="readonly || points.length === 0" @click="clearAll">清空</el-button>
        <el-button size="small" :disabled="points.length < 2" @click="fitView">缩放到全部</el-button>
      </div>
    </div>
    <div class="line-editor__hint">
      {{ readonly ? '只读预览（WGS-84）' : '点击地图落点连线；拖动微调；右键删除。存库为 WGS-84，已按 GCJ-02 显示换算' }}
    </div>
  </div>
</template>

<style scoped>
.line-editor {
  position: relative;
  width: 100%;
  border: 1px solid #dcdfe6;
  border-radius: 6px;
  overflow: hidden;
  background: #f5f7fa;
}

.line-editor__canvas {
  position: absolute;
  inset: 0;
}

.line-editor__mask {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background: #f7f9fc;
  z-index: 5;
  text-align: center;
  padding: 20px;
}

.line-editor__mask-title {
  font-size: 14px;
  color: #303133;
  font-weight: 600;
}

.line-editor__mask-sub {
  font-size: 12px;
  color: #909399;
}

.line-editor__bar {
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  z-index: 4;
  pointer-events: none;
}

.line-editor__badge {
  pointer-events: auto;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  padding: 4px 10px;
  font-size: 12px;
  color: #606266;
}

.line-editor__actions {
  pointer-events: auto;
  display: flex;
  gap: 6px;
}

.line-editor__hint {
  position: absolute;
  left: 10px;
  top: 10px;
  z-index: 4;
  background: rgba(255, 255, 255, 0.9);
  border-radius: 4px;
  padding: 3px 8px;
  font-size: 12px;
  color: #909399;
  pointer-events: none;
}
</style>