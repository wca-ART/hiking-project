<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createRiskPoint,
  deleteRiskPoint,
  listRiskPoints,
  listRoutes,
  updateRiskPoint
} from '@/api/route'
import type { RiskPointVO, RouteVO } from '@/types/api'
import { RISK_LEVEL, RISK_SOURCE, RISK_STATUS, RISK_TYPE, labelOf, tagOf } from '@/constants/enums'

const loading = ref(false)
const list = ref<RiskPointVO[]>([])
const routes = ref<RouteVO[]>([])
const filterRouteId = ref<number | undefined>(undefined)
const dialogVisible = ref(false)
const submitting = ref(false)
const editingId = ref<number | null>(null)
const dialogTitle = computed(() => (editingId.value ? '编辑风险点' : '新增风险点'))

const form = reactive({
  routeId: undefined as number | undefined,
  type: 'ROCKFALL',
  level: 'MEDIUM',
  lng: 120.13,
  lat: 30.25,
  description: '',
  imageUrl: '',
  status: 'ACTIVE',
  validRange: null as [Date, Date] | null
})

const types = [
  { label: '落石', value: 'ROCKFALL' },
  { label: '滑坡', value: 'LANDSLIDE' },
  { label: '山洪', value: 'FLASH_FLOOD' },
  { label: '陡坡', value: 'STEEP' },
  { label: '野生动物', value: 'ANIMAL' },
  { label: '信号盲区', value: 'LOST_SIGNAL' },
  { label: '其他', value: 'OTHER' }
]

const levels = [
  { label: '低', value: 'LOW' },
  { label: '中', value: 'MEDIUM' },
  { label: '高', value: 'HIGH' }
]

async function load() {
  loading.value = true
  try {
    list.value = await listRiskPoints(filterRouteId.value)
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  } finally {
    loading.value = false
  }
}

function openDialog(row?: RiskPointVO) {
  if (row) {
    editingId.value = row.id
    form.routeId = row.routeId
    form.type = row.type
    form.level = row.level
    form.lng = row.lng
    form.lat = row.lat
    form.description = row.description || ''
    form.imageUrl = row.imageUrl || ''
    form.status = row.status
    form.validRange =
      row.validFrom && row.validTo
        ? [new Date(row.validFrom), new Date(row.validTo)]
        : null
  } else {
    editingId.value = null
    form.routeId = filterRouteId.value
    form.type = 'ROCKFALL'
    form.level = 'MEDIUM'
    form.lng = 120.13
    form.lat = 30.25
    form.description = ''
    form.imageUrl = ''
    form.status = 'ACTIVE'
    form.validRange = null
  }
  dialogVisible.value = true
}

async function submit() {
  if (!Number.isFinite(form.lng) || !Number.isFinite(form.lat)) {
    ElMessage.warning('经纬度必须是数字')
    return
  }
  submitting.value = true
  try {
    const payload = {
      routeId: form.routeId,
      type: form.type,
      level: form.level,
      lng: form.lng,
      lat: form.lat,
      description: form.description,
      imageUrl: form.imageUrl || undefined,
      status: form.status,
      validFrom: form.validRange?.[0]?.toISOString(),
      validTo: form.validRange?.[1]?.toISOString()
    }
    if (editingId.value) {
      await updateRiskPoint(editingId.value, payload)
      ElMessage.success('风险点已更新')
    } else {
      await createRiskPoint(payload)
      ElMessage.success('已新增风险点')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  } finally {
    submitting.value = false
  }
}

async function remove(row: RiskPointVO) {
  const confirmed = await ElMessageBox.confirm('确认停用该风险点？', '提示', { type: 'warning' })
    .then(() => true)
    .catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteRiskPoint(row.id)
    ElMessage.success('已停用')
    await load()
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  }
}

onMounted(async () => {
  try {
    routes.value = await listRoutes()
  } catch {
    // 错误提示由拦截器处理，筛选下拉保持为空即可
  }
  await load()
})
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="filterRouteId" placeholder="全部路线" clearable style="width: 220px" @change="load">
        <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
      </el-select>
      <el-button type="primary" @click="openDialog()">新增风险点</el-button>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column label="类型" width="110">
        <template #default="{ row }">{{ labelOf(RISK_TYPE, row.type) }}</template>
      </el-table-column>
      <el-table-column label="等级" width="80">
        <template #default="{ row }">
          <el-tag :type="tagOf(RISK_LEVEL, row.level).type" effect="light">
            {{ tagOf(RISK_LEVEL, row.level).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="坐标" width="180">
        <template #default="{ row }">{{ row.lng?.toFixed(6) }}, {{ row.lat?.toFixed(6) }}</template>
      </el-table-column>
      <el-table-column label="来源" width="90">
        <template #default="{ row }">{{ labelOf(RISK_SOURCE, row.source) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="tagOf(RISK_STATUS, row.status).type" effect="light">
            {{ tagOf(RISK_STATUS, row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="有效期" width="170">
        <template #default="{ row }">
          <span v-if="row.validFrom && row.validTo" style="font-size: 12px; color: #667085">
            {{ new Date(row.validFrom).toLocaleDateString() }} ~
            {{ new Date(row.validTo).toLocaleDateString() }}
          </span>
          <span v-else style="color: #98a2b3">长期</span>
        </template>
      </el-table-column>
      <el-table-column label="图片" width="70">
        <template #default="{ row }">
          <el-link
            v-if="row.imageUrl"
            type="primary"
            :href="row.imageUrl"
            target="_blank"
            :underline="false"
          >
            查看
          </el-link>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">停用</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无风险点位" :image-size="80" />
      </template>
    </el-table>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="min(560px, 92vw)"
      :close-on-click-modal="false"
    >
      <el-form :model="form" label-width="80px">
        <el-form-item label="所属路线">
          <el-select v-model="form.routeId" placeholder="可不选（通用风险点）" clearable style="width: 100%">
            <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.type" style="width: 100%">
            <el-option v-for="t in types" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="等级">
          <el-radio-group v-model="form.level">
            <el-radio-button v-for="l in levels" :key="l.value" :value="l.value">{{ l.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="经度">
          <el-input-number v-model="form.lng" :precision="6" :step="0.001" style="width: 100%" />
        </el-form-item>
        <el-form-item label="纬度">
          <el-input-number v-model="form.lat" :precision="6" :step="0.001" style="width: 100%" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="图片地址">
          <el-input v-model="form.imageUrl" placeholder="可选，填写图片 URL" />
        </el-form-item>
        <el-form-item label="有效期">
          <el-date-picker
            v-model="form.validRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="生效时间"
            end-placeholder="失效时间"
            unlink-panels
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item v-if="editingId" label="状态">
          <el-select v-model="form.status" style="width: 160px">
            <el-option label="生效" value="ACTIVE" />
            <el-option label="停用" value="DISABLED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>