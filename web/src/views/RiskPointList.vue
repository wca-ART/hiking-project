<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createRiskPoint, deleteRiskPoint, listRiskPoints, listRoutes, updateRiskPoint } from '@/api/route'
import type { RiskPointVO, RouteVO } from '@/types/api'
import AmapKeyDialog from '@/components/AmapKeyDialog.vue'
import AmapPointPicker from '@/components/AmapPointPicker.vue'

const loading = ref(false)
const list = ref<RiskPointVO[]>([])
const routes = ref<RouteVO[]>([])
const filterRouteId = ref<number | undefined>(undefined)
const dialogVisible = ref(false)
const submitting = ref(false)
const editingId = ref<number | null>(null)
const keyDialogVisible = ref(false)

const form = reactive({
  routeId: undefined as number | undefined,
  type: 'ROCKFALL',
  level: 'MEDIUM',
  lng: 120.13,
  lat: 30.25,
  description: '',
  validDays: 30
})

/** 地图选点与经纬度输入框双向绑定。 */
const pickedPoint = computed({
  get: () => [form.lng, form.lat] as number[],
  set: (v: number[]) => {
    if (v.length >= 2) {
      form.lng = v[0]
      form.lat = v[1]
    }
  }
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

const typeText = computed(() => Object.fromEntries(types.map((t) => [t.value, t.label])))
const levelText = computed(() => Object.fromEntries(levels.map((l) => [l.value, l.label])))

async function load() {
  loading.value = true
  try {
    list.value = await listRiskPoints(filterRouteId.value)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  form.routeId = filterRouteId.value
  form.type = 'ROCKFALL'
  form.level = 'MEDIUM'
  form.lng = 120.13
  form.lat = 30.25
  form.description = ''
  form.validDays = 30
  dialogVisible.value = true
}

function openEdit(row: RiskPointVO) {
  editingId.value = row.id
  form.routeId = row.routeId
  form.type = row.type
  form.level = row.level
  form.lng = row.lng
  form.lat = row.lat
  form.description = row.description || ''
  form.validDays = 0
  dialogVisible.value = true
}

async function submit() {
  if (!Number.isFinite(form.lng) || !Number.isFinite(form.lat)) {
    ElMessage.warning('经纬度必须是数字')
    return
  }
  submitting.value = true
  try {
    if (editingId.value != null) {
      // 部分更新：不传 validDays / validTo 时后端保留原有效期
      await updateRiskPoint(editingId.value, {
        routeId: form.routeId,
        type: form.type,
        level: form.level,
        lng: form.lng,
        lat: form.lat,
        description: form.description,
        validDays: form.validDays > 0 ? form.validDays : undefined
      })
      ElMessage.success('已保存')
    } else {
      await createRiskPoint({
        routeId: form.routeId,
        type: form.type,
        level: form.level,
        lng: form.lng,
        lat: form.lat,
        description: form.description,
        validDays: form.validDays
      })
      ElMessage.success('已新增风险点')
    }
    dialogVisible.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

async function remove(row: RiskPointVO) {
  await ElMessageBox.confirm('确认停用该风险点？停用后不再推送给出行者。', '提示', { type: 'warning' })
  await deleteRiskPoint(row.id)
  ElMessage.success('已停用')
  await load()
}

onMounted(async () => {
  routes.value = await listRoutes()
  await load()
})
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="filterRouteId" placeholder="全部路线" clearable style="width: 220px" @change="load">
        <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
      </el-select>
      <el-button type="primary" @click="openCreate">新增风险点</el-button>
      <el-button :loading="loading" @click="load">刷新</el-button>
      <el-button link @click="keyDialogVisible = true">地图 Key 设置</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="类型" width="120">
        <template #default="{ row }">{{ typeText[row.type] || row.type }}</template>
      </el-table-column>
      <el-table-column label="等级" width="90">
        <template #default="{ row }">{{ levelText[row.level] || row.level }}</template>
      </el-table-column>
      <el-table-column label="坐标" width="200">
        <template #default="{ row }">{{ row.lng?.toFixed(6) }}, {{ row.lat?.toFixed(6) }}</template>
      </el-table-column>
      <el-table-column label="来源" width="100">
        <template #default="{ row }">
          {{ row.source === 'IMPORT' ? '导入' : row.source === 'FEEDBACK' ? '反馈' : '人工' }}
        </template>
      </el-table-column>
      <el-table-column label="有效期" width="220">
        <template #default="{ row }">
          <span v-if="row.validTo">
            {{ new Date(row.validFrom).toLocaleDateString() }} ~ {{ new Date(row.validTo).toLocaleDateString() }}
          </span>
          <span v-else>长期</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
            {{ row.status === 'ACTIVE' ? '生效中' : '已停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑风险点' : '新增风险点'" width="720px" top="6vh">
      <el-form :model="form" label-width="90px">
        <el-form-item label="所属路线">
          <el-select v-model="form.routeId" placeholder="可不选（通用风险点）" clearable style="width: 100%">
            <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="位置">
          <AmapPointPicker v-model="pickedPoint" :height="280" @need-key="keyDialogVisible = true" />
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
        <el-form-item label="有效期">
          <el-input-number v-model="form.validDays" :min="0" :max="365" />
          <span style="margin-left: 8px; color: #909399">
            {{ editingId ? '天（0 表示保持原有效期）' : '天' }}
          </span>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <AmapKeyDialog v-model="keyDialogVisible" />
  </div>
</template>
