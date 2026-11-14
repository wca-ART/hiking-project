<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getFiling } from '@/api/filing'
import { getPlayback } from '@/api/route'
import type { FilingVO, TrackPlaybackVO } from '@/types/api'
import { FILING_STATUS, tagOf } from '@/constants/enums'

const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)

const filing = ref<FilingVO | null>(null)
const playback = ref<TrackPlaybackVO | null>(null)
const loading = ref(false)
const loadError = ref('')

const lastPoint = computed(() => {
  const points = playback.value?.points ?? []
  return points.length ? points[points.length - 1] : null
})

/** 把经纬度折线映射到 SVG 视口，纯前端预览，正式地图后续接 MapLibre。 */
const view = computed(() => {
  const line = playback.value?.line ?? []
  if (line.length < 2) {
    return null
  }
  const lngs = line.map((p) => p[0])
  const lats = line.map((p) => p[1])
  const minLng = Math.min(...lngs)
  const maxLng = Math.max(...lngs)
  const minLat = Math.min(...lats)
  const maxLat = Math.max(...lats)
  const spanLng = maxLng - minLng || 1e-6
  const spanLat = maxLat - minLat || 1e-6
  const points = line.map((p) => ({
    x: ((p[0] - minLng) / spanLng) * 560 + 20,
    y: 320 - ((p[1] - minLat) / spanLat) * 280 - 20
  }))
  const path = points
    .map((p, i) => `${i === 0 ? 'M' : 'L'}${p.x.toFixed(1)},${p.y.toFixed(1)}`)
    .join(' ')
  return {
    path,
    start: points[0],
    end: points[points.length - 1],
    count: points.length
  }
})

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    filing.value = await getFiling(id)
    try {
      playback.value = await getPlayback(id, 5)
    } catch {
      playback.value = null
    }
  } catch {
    // 拦截器已经弹过提示，这里只展示页面级空状态，避免未捕获异常
    filing.value = null
    playback.value = null
    loadError.value = '备案不存在，或已被删除'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <div class="toolbar">
      <el-button @click="router.back()">返回</el-button>
      <el-button @click="load">刷新</el-button>
    </div>

    <div v-if="loadError" class="page-card">
      <el-empty :description="loadError">
        <el-button type="primary" @click="router.replace('/filings')">返回备案列表</el-button>
      </el-empty>
    </div>

    <div v-if="filing" class="page-card" style="margin-bottom: 16px">
      <h3 style="margin-top: 0">备案 #{{ filing.id }} · {{ filing.receiptNo || '未生成回执' }}</h3>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="出行人">{{ filing.username || filing.userId }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="tagOf(FILING_STATUS, filing.status).type" effect="light">
            {{ tagOf(FILING_STATUS, filing.status).label }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="路线">{{ filing.routeName || '自定义路线' }}</el-descriptions-item>
        <el-descriptions-item label="打卡间隔">{{ filing.checkInIntervalMin }} 分钟</el-descriptions-item>
        <el-descriptions-item label="计划开始">
          {{ new Date(filing.planStartAt).toLocaleString() }}
        </el-descriptions-item>
        <el-descriptions-item label="计划结束">
          {{ new Date(filing.planEndAt).toLocaleString() }}
        </el-descriptions-item>
        <el-descriptions-item label="下次打卡">
          {{ filing.nextCheckInAt ? new Date(filing.nextCheckInAt).toLocaleString() : '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="上次打卡">
          {{ filing.lastCheckInAt ? new Date(filing.lastCheckInAt).toLocaleString() : '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="最后上报">
          {{ lastPoint ? new Date(lastPoint.capturedAt).toLocaleString() : '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="最后位置">
          {{ lastPoint ? `${lastPoint.lng.toFixed(6)}, ${lastPoint.lat.toFixed(6)}` : '—' }}
          <span v-if="lastPoint?.accuracy" style="color: #98a2b3; font-size: 12px">
            （精度 ±{{ Math.round(lastPoint.accuracy) }} m）
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ filing.remark || '—' }}</el-descriptions-item>
      </el-descriptions>
    </div>

    <div v-if="filing?.companions?.length" class="page-card" style="margin-bottom: 16px">
      <h4 style="margin-top: 0">同行人</h4>
      <el-table :data="filing.companions" border size="small">
        <el-table-column prop="username" label="账号" />
        <el-table-column prop="status" label="确认状态" width="140" />
        <el-table-column label="确认时间" width="200">
          <template #default="{ row }">
            {{ row.confirmedAt ? new Date(row.confirmedAt).toLocaleString() : '—' }}
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div v-if="!loadError" class="page-card">
      <h4 style="margin-top: 0">
        轨迹回放
        <span v-if="playback" style="font-weight: normal; color: #909399; font-size: 13px">
          共 {{ playback.pointCount }} 个点（抽稀后 {{ playback.line.length }} 个）
        </span>
      </h4>
      <div v-if="!view" class="playback-empty">暂无轨迹数据，出行开始并上报轨迹后这里会显示回放。</div>
      <template v-else>
        <svg viewBox="0 0 600 340" class="playback-svg">
          <defs>
            <linearGradient id="trackGradient" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0" stop-color="#2b6cb0" />
              <stop offset="1" stop-color="#2f9e6e" />
            </linearGradient>
          </defs>
          <g stroke="#e6ebf2" stroke-width="1">
            <line v-for="i in [68, 136, 204, 272]" :key="`h${i}`" x1="0" :y1="i" x2="600" :y2="i" />
            <line v-for="i in [120, 240, 360, 480]" :key="`v${i}`" :x1="i" y1="0" :x2="i" y2="340" />
          </g>
          <path
            :d="view.path"
            fill="none"
            stroke="url(#trackGradient)"
            stroke-width="3"
            stroke-linecap="round"
            stroke-linejoin="round"
          />
          <circle :cx="view.start.x" :cy="view.start.y" r="6" fill="#2f9e6e" stroke="#fff" stroke-width="2" />
          <circle :cx="view.end.x" :cy="view.end.y" r="6" fill="#d64545" stroke="#fff" stroke-width="2" />
        </svg>
        <div class="playback-legend">
          <span><i class="dot start" />起点</span>
          <span><i class="dot end" />终点</span>
          <span class="legend-note">WGS-84 坐标预览，非实际地图</span>
        </div>
      </template>
    </div>
  </div>
</template>
<style scoped>
h3 {
  margin: 0 0 14px;
  font-size: 17px;
  color: var(--text-1);
}

h4 {
  color: var(--text-1);
}

.playback-svg {
  width: 100%;
  max-width: 760px;
  background: #fbfcfe;
  border: 1px solid #eef1f6;
  border-radius: 12px;
}

.playback-empty {
  padding: 8px 0;
  color: #909399;
}

.playback-legend {
  display: flex;
  gap: 16px;
  align-items: center;
  margin-top: 10px;
  font-size: 12px;
  color: #667085;
}

.playback-legend .dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  margin-right: 6px;
  border-radius: 50%;
}

.playback-legend .start {
  background: #2f9e6e;
}

.playback-legend .end {
  background: #d64545;
}

.legend-note {
  margin-left: auto;
  color: #98a2b3;
}
</style>