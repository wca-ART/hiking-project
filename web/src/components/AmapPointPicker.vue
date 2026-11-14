<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { hasAmapKey, loadAmap } from '@/utils/amap'
import { gcj02ToWgs84, wgs84ToGcj02 } from '@/utils/coord'

/**
 * 单点选点器：在地图上点一下拿到经纬度（风险点定位用）。
 * modelValue 是 [lng, lat]，**WGS-84**；高德底图 GCJ-02，进出都要换算。
 */
const props = withDefaults(
  defineProps<{
    modelValue: number[]
    height?: number
    center?: number[] | null
    zoom?: number
  }>(),
  { height: 300, center: null, zoom: 14 }
)

const emit = defineEmits<{
  (e: 'update:modelValue', v: number[]): void
  (e: 'need-key'): void
}>()

const mapEl = ref<HTMLDivElement | null>(null)
const ready = ref(false)
const error = ref('')
const keyMissing = ref(!hasAmapKey())

let amap: any = null
let map: any = null
let marker: any = null

function centerOf(): number[] {
  const v = props.modelValue
  if (v.length >= 2) {
    return wgs84ToGcj02(v[0], v[1])
  }
  if (props.center && props.center.length >= 2) {
    return wgs84ToGcj02(props.center[0], props.center[1])
  }
  return [120.13, 30.25]
}

function place(wLng: number, wLat: number) {
  if (!map) {
    return
  }
  const [lng, lat] = wgs84ToGcj02(wLng, wLat)
  if (marker) {
    map.remove(marker)
    marker = null
  }
  marker = new amap.Marker({
    position: [lng, lat],
    draggable: true,
    cursor: 'move',
    label: { content: '已选点', direction: 'top', offset: new amap.Pixel(0, -4) }
  })
  marker.on('dragend', (event: any) => {
    const pos = event.lnglat ?? marker.getPosition()
    const [wLng, wLat] = gcj02ToWgs84(pos.getLng(), pos.getLat())
    emit('update:modelValue', [Number(wLng.toFixed(7)), Number(wLat.toFixed(7))])
  })
  map.add(marker)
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
    resizeEnable: true,
    defaultCursor: 'crosshair'
  })
  try {
    map.addControl(new amap.Scale())
  } catch {
    /* ignore */
  }
  map.on('click', (event: any) => {
    const [wLng, wLat] = gcj02ToWgs84(event.lnglat.getLng(), event.lnglat.getLat())
    emit('update:modelValue', [Number(wLng.toFixed(7)), Number(wLat.toFixed(7))])
  })
  ready.value = true
  if (props.modelValue.length >= 2) {
    place(props.modelValue[0], props.modelValue[1])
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
  (v) => {
    if (ready.value && v.length >= 2) {
      place(v[0], v[1])
    }
  }
)

defineExpose({ reload: initMap })
</script>

<template>
  <div class="point-picker" :style="{ height: height + 'px' }">
    <div ref="mapEl" class="point-picker__canvas" />
    <div v-if="!ready" class="point-picker__mask">
      <template v-if="keyMissing">
        <div class="point-picker__title">还没有配置高德地图 Key</div>
        <el-button type="primary" size="small" @click="emit('need-key')">填写 Key</el-button>
      </template>
      <div v-else class="point-picker__title">{{ error || '地图加载中…' }}</div>
    </div>
    <div class="point-picker__hint">
      {{
        modelValue.length >= 2
          ? '已选：' + modelValue[0].toFixed(5) + ', ' + modelValue[1].toFixed(5) + '（WGS-84，可拖动调整）'
          : '点击地图选择风险点位置'
      }}
    </div>
  </div>
</template>

<style scoped>
.point-picker {
  position: relative;
  width: 100%;
  border: 1px solid #dcdfe6;
  border-radius: 6px;
  overflow: hidden;
  background: #f5f7fa;
}

.point-picker__canvas {
  position: absolute;
  inset: 0;
}

.point-picker__mask {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background: #f7f9fc;
  z-index: 5;
  padding: 16px;
  text-align: center;
}

.point-picker__title {
  font-size: 13px;
  color: #303133;
}

.point-picker__hint {
  position: absolute;
  left: 10px;
  bottom: 10px;
  z-index: 4;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  padding: 3px 8px;
  font-size: 12px;
  color: #606266;
  pointer-events: none;
}
</style>