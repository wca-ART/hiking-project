<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listRoutes } from '@/api/route'
import { listWarnings, publishWarning, retractWarning } from '@/api/warning'
import type { RouteVO, WarningVO } from '@/types/api'
import { WARNING_LEVEL, WARNING_STATUS, WARNING_TYPE, labelOf, tagOf } from '@/constants/enums'

const loading = ref(false)
const submitting = ref(false)
const list = ref<WarningVO[]>([])
const total = ref(0)
const routes = ref<RouteVO[]>([])
const page = ref(1)
const status = ref('')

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
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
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
  const confirmed = await ElMessageBox.confirm(`确认撤回「${row.title}」？`, '提示', {
    type: 'warning'
  })
    .then(() => true)
    .catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await retractWarning(row.id)
    ElMessage.success('已撤回')
    await load()
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  }
}

onMounted(async () => {
  try {
    routes.value = await listRoutes()
  } catch {
    // 错误提示由拦截器处理，路线下拉保持为空即可
  }
  await load()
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
        <el-table-column label="类型" width="110">
        <template #default="{ row }">{{ labelOf(WARNING_TYPE, row.type) }}</template>
      </el-table-column>
      <el-table-column label="等级" width="90">
        <template #default="{ row }">
          <el-tag :type="tagOf(WARNING_LEVEL, row.level).type" effect="light">
            {{ tagOf(WARNING_LEVEL, row.level).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="tagOf(WARNING_STATUS, row.status).type" effect="light">
            {{ tagOf(WARNING_STATUS, row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
        <el-table-column label="发布时间" width="180">
          <template #default="{ row }">
            {{ row.publishedAt ? new Date(row.publishedAt).toLocaleString() : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PUBLISHED'"
              link
              type="danger"
              @click="retract(row)"
            >
              撤回
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="还没有发布过预警" :image-size="80" />
        </template>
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
  </div>
</template>