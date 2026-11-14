<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listRoutes } from '@/api/route'
import {
  confirmWeather, correctWarning, listWarnings, pendingWeather, publishWarning,
  retractWarning, warningStat
} from '@/api/warning'
import type { RouteVO, WarningStatVO, WarningVO } from '@/types/api'

const loading = ref(false)
const submitting = ref(false)
const list = ref<WarningVO[]>([])
const total = ref(0)
const routes = ref<RouteVO[]>([])
const page = ref(1)
const status = ref('')
const pending = ref<WarningVO[]>([])
const statDialog = ref(false)
const stat = ref<WarningStatVO | null>(null)
const correctDialog = ref(false)
const correcting = ref<WarningVO | null>(null)
const correctForm = reactive({ title: '', content: '', validHours: 12 })

const form = reactive({
  type: 'WEATHER',
  level: 'MEDIUM',
  title: '',
  content: '',
  routeId: undefined as number | undefined,
  validHours: 12
})

const types = [
  { label: '天气', value: 'WEATHER' },
  { label: '落石', value: 'ROCKFALL' },
  { label: '道路', value: 'ROAD' },
  { label: '其他', value: 'OTHER' }
]

const levels = [
  { label: '提示', value: 'LOW' },
  { label: '重要', value: 'MEDIUM' },
  { label: '紧急', value: 'HIGH' }
]

async function load() {
  loading.value = true
  try {
    const res = await listWarnings(status.value || undefined, page.value, 10)
    list.value = res.list
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function publish() {
  if (!form.title) {
    ElMessage.warning('请填写预警标题')
    return
  }
  submitting.value = true
  try {
    const validTo = new Date(Date.now() + form.validHours * 3600_000).toISOString()
    await publishWarning({
      type: form.type,
      level: form.level,
      title: form.title,
      content: form.content,
      routeId: form.routeId,
      validTo
    })
    ElMessage.success('预警已发布并推送给相关备案人')
    form.title = ''
    form.content = ''
    await load()
  } finally {
    submitting.value = false
  }
}

async function retract(row: WarningVO) {
  await ElMessageBox.confirm(`确认撤回「${row.title}」？`, '提示', { type: 'warning' })
  await retractWarning(row.id)
  ElMessage.success('已撤回')
  await load()
}

async function loadPending() {
  try {
    pending.value = await pendingWeather()
  } catch {
    pending.value = []
  }
}

async function confirmPending(row: WarningVO) {
  await confirmWeather(row.id)
  ElMessage.success('已确认发布')
  await Promise.all([load(), loadPending()])
}

function openCorrect(row: WarningVO) {
  correcting.value = row
  correctForm.title = row.title
  correctForm.content = row.content || ''
  correctForm.validHours = 12
  correctDialog.value = true
}

async function submitCorrect() {
  if (!correcting.value) return
  const validTo = new Date(Date.now() + correctForm.validHours * 3600_000).toISOString()
  await correctWarning(correcting.value.id, {
    type: correcting.value.type,
    level: correcting.value.level,
    title: correctForm.title,
    content: correctForm.content,
    routeId: correcting.value.routeId,
    validTo
  })
  ElMessage.success('更正已发布，旧预警标记为已更正')
  correctDialog.value = false
  await load()
}

async function showStat(row: WarningVO) {
  stat.value = await warningStat(row.id)
  statDialog.value = true
}

onMounted(async () => {
  routes.value = await listRoutes()
  await Promise.all([load(), loadPending()])
})
</script>

<template>
  <div>
    <div class="page-card" style="margin-bottom: 16px">
      <h4 style="margin-top: 0">发布预警</h4>
      <el-form :model="form" label-width="88px">
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="类型">
              <el-select v-model="form.type" style="width: 100%">
                <el-option v-for="t in types" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="等级">
              <el-radio-group v-model="form.level">
                <el-radio-button v-for="l in levels" :key="l.value" :value="l.value">{{ l.label }}</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="有效期">
              <el-input-number v-model="form.validHours" :min="1" :max="72" />
              <span style="margin-left: 8px; color: #909399">小时</span>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="适用路线">
          <el-select v-model="form.routeId" placeholder="不选则推送给所有人" clearable style="width: 320px">
            <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="form.title" placeholder="例如：午潮山北坡线 14:00 后雷暴，建议下撤" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="form.content" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="publish">发布并推送</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div v-if="pending.length > 0" class="page-card" style="margin-bottom: 16px">
      <h4 style="margin-top: 0">天气源待确认（{{ pending.length }}）</h4>
      <el-table :data="pending" border stripe>
        <el-table-column prop="title" label="标题" min-width="240" show-overflow-tooltip />
        <el-table-column prop="level" label="等级" width="90" />
        <el-table-column label="有效期至" width="180">
          <template #default="{ row }">{{ row.validTo ? new Date(row.validTo).toLocaleString() : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button link type="primary" @click="confirmPending(row)">确认发布</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <h4 style="margin: 0">历史预警</h4>
        <el-select v-model="status" placeholder="全部状态" clearable style="width: 160px" @change="page = 1; load()">
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已撤回" value="RETRACTED" />
        </el-select>
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="标题" min-width="220" show-overflow-tooltip />
        <el-table-column prop="type" label="类型" width="110" />
        <el-table-column prop="level" label="等级" width="90" />
        <el-table-column prop="status" label="状态" width="110" />
        <el-table-column label="发布时间" width="180">
          <template #default="{ row }">
            {{ row.publishedAt ? new Date(row.publishedAt).toLocaleString() : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="来源" width="110">
          <template #default="{ row }">{{ row.source === 'WEATHER' ? '天气源' : '人工' }}</template>
        </el-table-column>
        <el-table-column label="有效期至" width="180">
          <template #default="{ row }">
            {{ row.validTo ? new Date(row.validTo).toLocaleString() : '—' }}
            <el-tag v-if="row.expired" size="small" type="info" style="margin-left: 4px">已过期</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PUBLISHED'" link type="primary" @click="showStat(row)">触达</el-button>
            <el-button v-if="row.status === 'PUBLISHED'" link type="primary" @click="openCorrect(row)">更正</el-button>
            <el-button v-if="row.status === 'PUBLISHED'" link type="danger" @click="retract(row)">撤回</el-button>
            <span v-if="row.status !== 'PUBLISHED'" style="color: #c0c4cc">{{ row.status }}</span>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="page"
        :total="total"
        :page-size="10"
        layout="total, prev, pager, next"
        style="margin-top: 12px; justify-content: flex-end"
        @current-change="load"
      />
    </div>
    <el-dialog v-model="statDialog" title="触达统计" width="420px">
      <el-descriptions v-if="stat" :column="1" border>
        <el-descriptions-item label="触达人数">{{ stat.sent }}</el-descriptions-item>
        <el-descriptions-item label="已回执">{{ stat.acked }}</el-descriptions-item>
        <el-descriptions-item label="发送失败">{{ stat.failed }}</el-descriptions-item>
        <el-descriptions-item label="回执率">{{ (stat.ackRate * 100).toFixed(1) }}%</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <el-dialog v-model="correctDialog" title="更正预警" width="520px">
      <el-form :model="correctForm" label-width="88px">
        <el-form-item label="标题">
          <el-input v-model="correctForm.title" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="correctForm.content" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="有效期">
          <el-input-number v-model="correctForm.validHours" :min="1" :max="72" />
          <span style="margin-left: 8px; color: #909399">小时</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="correctDialog = false">取消</el-button>
        <el-button type="primary" @click="submitCorrect">发布更正</el-button>
      </template>
    </el-dialog>
  </div>
</template>