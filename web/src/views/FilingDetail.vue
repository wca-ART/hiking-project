<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getFiling } from '@/api/filing'
import { getPlayback } from '@/api/route'
import type { FilingVO, TrackPlaybackVO } from '@/types/api'
import { formatDateTime } from '@/api/date'
const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)
const lastPoint= ref<[number, number]|null>(null)
const filing = ref<FilingVO | null>(null)
const playback = ref<TrackPlaybackVO | null>(null)
const loading = ref(false)

/** 把经纬度折线映射到 SVG 视口，纯前端预览，正式地图后续接 MapLibre。 */
const bounds = computed<number[] | null>(() => {
  const line = playback.value?.line ?? []
  return line.length ? line[line.length - 1] : null
})

/** 把经纬度折线映射到 SVG 视口，纯前端预览，正式地图后续接 MapLibre。 */
const svgPath = computed(() => {
  const line = playback.value?.line ?? []
  if (line.length < 2) {
    return ''
  }
  const lngs = line.map((p) => p[0])
  const lats = line.map((p) => p[1])
  const minLng = Math.min(...lngs)
  const maxLng = Math.max(...lngs)
  const minLat = Math.min(...lats)
  const maxLat = Math.max(...lats)
  const spanLng = maxLng - minLng || 1e-6
  const spanLat = maxLat - minLat || 1e-6
  return line
    .map((p, i) => {
      const x = ((p[0] - minLng) / spanLng) * 560 + 20
      const y = 320 - ((p[1] - minLat) / spanLat) * 280 - 20
      return `${i === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)}`
    })
    .join(' ')
})

async function load() {
  loading.value = true
  try {
    filing.value = await getFiling(id)
    try {
      playback.value = await getPlayback(id, 5)
    } catch {
      playback.value = null
    }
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

    <div v-if="filing" class="page-card" style="margin-bottom: 16px">
      <h3 style="margin-top: 0">备案 #{{ filing.id }} · {{ filing.receiptNo || '未生成回执' }}</h3>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="出行人">{{ filing.username || filing.userId }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ filing.status }}</el-descriptions-item>
        <el-descriptions-item label="路线">{{ filing.routeName || '自定义路线' }}</el-descriptions-item>
        <el-descriptions-item label="打卡间隔">{{ filing.checkInIntervalMin }} 分钟</el-descriptions-item>
        <el-descriptions-item label="计划开始">
          {{ new Date(filing.planStartAt).toLocaleString() }}
        </el-descriptions-item>
        <el-descriptions-item label="计划结束">
          {{ new Date(filing.planEndAt).toLocaleString() }}
        </el-descriptions-item>
        <el-descriptions-item label="下次打卡">
          {{ formatDateTime(filing.nextCheckInAt ?? '')  }}
        </el-descriptions-item>
        <el-descriptions-item label="最后上报时间">
          {{  formatDateTime(filing.lastCheckInAt ?? '')}}
        </el-descriptions-item>
         <!-- 需求26：最后位置，取轨迹末点 -->
        <el-descriptions-item label="最后位置">
          <template v-if="lastPoint">
            {{ lastPoint[0].toFixed(6) }}, {{ lastPoint[1].toFixed(6) }}
          </template>
          <template v-else>—</template>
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

    <div class="page-card">
      <h4 style="margin-top: 0">
        轨迹回放
        <span v-if="playback" style="font-weight: normal; color: #909399; font-size: 13px">
          共 {{ playback.pointCount }} 个点（抽稀后 {{ playback.line.length }} 个）
        </span>
      </h4>
      <div v-if="!playback || playback.line.length < 2" style="color: #909399">
        暂无轨迹数据
      </div>
      <svg v-else viewBox="0 0 600 340" style="width: 100%; max-width: 720px; background: #fafafa; border: 1px solid #ebeef5">
        <path :d="svgPath" fill="none" stroke="#409eff" stroke-width="2" />
      </svg>
    </div>
  </div>
</template>
