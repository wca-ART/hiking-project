<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { approveFiling, cancelFiling, finishFiling, getFiling, listChangelog, listCheckIns, rejectFiling } from '@/api/filing'
import { getPlayback, listRoutes } from '@/api/route'
import AmapKeyDialog from '@/components/AmapKeyDialog.vue'
import AmapLineEditor from '@/components/AmapLineEditor.vue'
import AppUserDrawer from '@/components/AppUserDrawer.vue'
import RouteLinePreview from '@/components/RouteLinePreview.vue'
import { hasAmapKey } from '@/utils/amap'
import type { ChangeLogVO, CheckInVO, FilingVO, TrackPlaybackVO } from '@/types/api'

const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)

const filing = ref<FilingVO | null>(null)
const playback = ref<TrackPlaybackVO | null>(null)
const checkIns = ref<CheckInVO[]>([])
const changelog = ref<ChangeLogVO[]>([])
const loading = ref(false)
const userDrawer = ref(false)
/** 预定路线坐标：自定义路线直接来自备案，命名路线去路线库取 line */
const routeLine = ref<number[][]>([])
const keyDialogVisible = ref(false)
const mapKeyRefresh = ref(0)
const hasKey = ref(hasAmapKey())

/** 填完/换掉高德 Key 后：重新判定是否有 Key，并强制重建地图组件 */
function onKeySaved() {
  hasKey.value = hasAmapKey()
  mapKeyRefresh.value++
}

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


const statusText = (s?: string | null): string => {
  const m: Record<string, string> = {
    DRAFT: '草稿',
    SUBMITTED: '已提交待确认',
    AUDITING: '待审核',
    FILED: '已备案',
    ONGOING: '行程进行中',
    DONE: '已完成',
    CANCELED: '已取消'
  }
  return s ? m[s] ?? s : '—'
}

const companionStatusText = (s?: string | null): string => {
  const m: Record<string, string> = { PENDING: '待确认', CONFIRMED: '已确认', DECLINED: '已拒绝' }
  return s ? m[s] ?? s : '—'
}

const lastPositionText = computed(() => {
  const f = filing.value
  if (!f || f.lastLng == null || f.lastLat == null) {
    return '暂无上报位置'
  }
  const acc = f.lastAccuracy == null ? '' : `（精度 ${Math.round(f.lastAccuracy)} 米）`
  return `${f.lastLng.toFixed(5)}, ${f.lastLat.toFixed(5)}${acc}`
})

async function load() {
  loading.value = true
  try {
    filing.value = await getFiling(id)
    void loadRouteLine()
    try {
      playback.value = await getPlayback(id, 5)
    } catch {
      playback.value = null
    }
    checkIns.value = await listCheckIns(id)
    changelog.value = await listChangelog(id)
  } finally {
    loading.value = false
  }
}

async function loadRouteLine() {
  const f = filing.value
  const custom = f?.customLine ?? []
  if (custom.length >= 2) {
    routeLine.value = custom
    return
  }
  if (f?.routeId) {
    try {
      const routes = await listRoutes()
      routeLine.value = routes.find((r) => r.id === f.routeId)?.line ?? []
    } catch {
      routeLine.value = []
    }
    return
  }
  routeLine.value = []
}

/** 后台结束行程：人已安全返回或异常处置完毕时归档 */
async function finish() {
  await ElMessageBox.confirm('确认该行程已安全结束并归档？', '结束行程', { type: 'warning' })
  await finishFiling(id)
  ElMessage.success('已归档')
  await load()
}

/** 重复报备/测试数据可直接取消 */
async function cancel() {
  await ElMessageBox.confirm('取消后该备案不再参与超时与偏离监测，确认？', '取消备案', { type: 'warning' })
  await cancelFiling(id)
  ElMessage.success('已取消')
  await load()
}

/** 审核通过：待审核 → 已备案，生成回执并开始计时打卡 */
async function approve() {
  await ElMessageBox.confirm('确认该报备信息完整、可放行？通过后生成回执并开始计时打卡。', '审核通过', {
    type: 'warning'
  })
  await approveFiling(id)
  ElMessage.success('已通过审核')
  await load()
}

/** 驳回：退回草稿，用户在 App 端改完可重新提交 */
async function reject() {
  const { value } = await ElMessageBox.prompt('请填写驳回原因（会推送给用户）', '驳回备案', {
    inputPlaceholder: '例如：缺少同行人紧急联系人',
    inputValidator: (v: string) => (v && v.trim().length > 0 ? true : '驳回原因不能为空')
  })
  await rejectFiling(id, value)
  ElMessage.success('已驳回，用户可修改后重新提交')
  await load()
}

const actionText: Record<string, string> = {
  CREATE: '创建',
  SUBMIT: '提交',
  STATUS: '状态变更',
  CHECK_IN: '打卡',
  FINISH: '结束',
  CANCEL: '取消',
  APPROVE: '审核通过',
  REJECT: '驳回'
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <div class="toolbar">
      <el-button @click="router.back()">返回</el-button>
      <el-button @click="load">刷新</el-button>
      <el-button v-if="filing && filing.status === 'AUDITING'" type="primary" @click="approve">
        通过审核
      </el-button>
      <el-button v-if="filing && filing.status === 'AUDITING'" type="warning" plain @click="reject">
        驳回
      </el-button>
      <el-button
        v-if="filing && (filing.status === 'FILED' || filing.status === 'ONGOING')"
        type="success"
        @click="finish"
      >结束行程</el-button>
      <el-button
        v-if="filing && filing.status !== 'DONE' && filing.status !== 'CANCELED'"
        type="danger"
        plain
        @click="cancel"
      >取消备案</el-button>
    </div>

    <div v-if="filing" class="page-card" style="margin-bottom: 16px">
      <h3 style="margin-top: 0">备案 #{{ filing.id }} · {{ filing.receiptNo || '未生成回执' }}</h3>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="出行人">
          {{ filing.ownerRealName || filing.username || filing.userId }}
          <el-button link type="primary" style="margin-left: 6px" @click="userDrawer = true">
            查看账号与全部报备
          </el-button>
        </el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusText(filing.status) }}</el-descriptions-item>
        <el-descriptions-item label="路线">
          <span v-if="filing.routeName">{{ filing.routeName }}</span>
          <span v-else-if="filing.customLine?.length">
            自定义路线（{{ filing.customLine.length }} 个点）
          </span>
          <span v-else>自定义路线</span>
        </el-descriptions-item>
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
        <el-descriptions-item label="最后位置" :span="2">{{ lastPositionText }}</el-descriptions-item>
        <el-descriptions-item label="最后上报" :span="2">{{ filing.lastReportedAt || '—' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ filing.remark || '—' }}</el-descriptions-item>
      </el-descriptions>
    </div>

    <div v-if="filing?.companions?.length" class="page-card" style="margin-bottom: 16px">
      <h4 style="margin-top: 0">同行人</h4>
      <el-table :data="filing.companions" border size="small">
        <el-table-column prop="username" label="账号" />
        <el-table-column label="确认状态" width="140">
        <template #default="{ row }">{{ companionStatusText(row.status) }}</template>
      </el-table-column>
        <el-table-column label="确认时间" width="200">
          <template #default="{ row }">
            {{ row.confirmedAt ? new Date(row.confirmedAt).toLocaleString() : '—' }}
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="page-card" style="margin-bottom: 16px">
      <h4 style="margin-top: 0">打卡记录（{{ checkIns.length }}）</h4>
      <el-table :data="checkIns" border size="small" max-height="320">
        <el-table-column label="时间" width="200">
          <template #default="{ row }">{{ new Date(row.createdAt).toLocaleString() }}</template>
        </el-table-column>
        <el-table-column label="坐标" width="220">
          <template #default="{ row }">
            {{ row.lng != null && row.lat != null ? `${row.lng.toFixed(6)}, ${row.lat.toFixed(6)}` : '未取到定位' }}
          </template>
        </el-table-column>
        <el-table-column label="精度(m)" width="110">
          <template #default="{ row }">{{ row.accuracy != null ? row.accuracy.toFixed(0) : '—' }}</template>
        </el-table-column>
        <el-table-column label="下次应打卡" min-width="200">
          <template #default="{ row }">
            {{ row.nextCheckInAt ? new Date(row.nextCheckInAt).toLocaleString() : '—' }}
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="page-card" style="margin-bottom: 16px">
      <h4 style="margin-top: 0">变更日志（{{ changelog.length }}）</h4>
      <el-table :data="changelog" border size="small" max-height="320">
        <el-table-column label="时间" width="200">
          <template #default="{ row }">{{ new Date(row.createdAt).toLocaleString() }}</template>
        </el-table-column>
        <el-table-column label="动作" width="110">
          <template #default="{ row }">{{ actionText[row.action] || row.action }}</template>
        </el-table-column>
        <el-table-column prop="field" label="字段" width="130" />
        <el-table-column prop="oldValue" label="原值" min-width="140" show-overflow-tooltip />
        <el-table-column prop="newValue" label="新值" min-width="140" show-overflow-tooltip />
      </el-table>
    </div>

    <div class="page-card" style="margin-bottom: 16px">
      <h4 style="margin-top: 0">
        预定路线
        <span style="font-weight: normal; color: #909399; font-size: 13px">
          {{ filing?.routeName ? filing.routeName : '用户在地图上自绘的折线（报备时提交）' }}
        </span>
        <el-button link type="primary" style="margin-left: 8px" @click="keyDialogVisible = true">
          地图 Key 设置
        </el-button>
      </h4>
      <AmapLineEditor
        v-if="hasKey"
        :key="mapKeyRefresh"
        :model-value="routeLine"
        :height="460"
        readonly
        @need-key="keyDialogVisible = true"
      />
      <template v-else>
        <RouteLinePreview :line="routeLine" color="#67c23a" />
        <div style="margin-top: 8px; font-size: 12px; color: #909399">
          以上只是无底图示意。配置高德「Web 端(JS API)」Key 后，这里会显示真实地图与路线。
          <el-button link type="primary" @click="keyDialogVisible = true">填写 Key</el-button>
        </div>
      </template>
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
  <AppUserDrawer v-model="userDrawer" :user-id="filing?.userId ?? null" />
  <AmapKeyDialog v-model="keyDialogVisible" @saved="onKeySaved" />
</template>