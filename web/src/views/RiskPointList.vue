<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { RiskPointVO, RouteVO } from '@/types/api'
import { createRiskPoint, deleteRiskPoint, listRiskPoints, listRoutes, updateRiskPoint } from '@/api/route'
const loading = ref(false)
const list = ref<RiskPointVO[]>([])
const routes = ref<RouteVO[]>([])
const filterRouteId = ref<number | undefined>(undefined)
const dialogVisible = ref(false)
const submitting = ref(false)

const form = reactive({
 id: undefined as number | undefined,
  routeId: undefined as number | undefined,
  type: 'ROCKFALL',
  level: 'MEDIUM',
  lng: 120.13,
  lat: 30.25,
  description: '',
  validUntil: undefined as string | undefined,
  imageUrl: ''
})

function openCreate() {
  Object.assign(form, {
    id: undefined,
    routeId: undefined,
    type: 'ROCKFALL',
    level: 'MEDIUM',
    lng: 120.13,
    lat: 30.25,
    description: '',
    validUntil: undefined,
    imageUrl: ''
  })
  dialogVisible.value = true
}

// 需求6：支持编辑（复用同一表单）
function edit(row: RiskPointVO) {
  Object.assign(form, {
    id: row.id,
    routeId: row.routeId,
    type: row.type,
    level: row.level,
    lng: row.lng,
    lat: row.lat,
    description: row.description || '',
    imageUrl: row.imageUrl || ''
  })
  dialogVisible.value = true
}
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
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (!Number.isFinite(form.lng) || !Number.isFinite(form.lat)) {
    ElMessage.warning('经纬度必须是数字')
    return
  }if (form.lng < -180 || form.lng > 180 || form.lat < -90 || form.lat > 90) {
    ElMessage.warning('经纬度超出合法范围（经度 -180~180，纬度 -90~90）')
    return
  }
  const payload = {
    routeId: form.routeId,
    type: form.type,
    level: form.level,
    lng: form.lng,
    lat: form.lat,
    description: form.description,
    // 需求6：有效期，过期点位不参与预警（需后端支持 validUntil 字段）
    validUntil: form.validUntil,
    imageUrl: form.imageUrl || undefined
  }
  submitting.value = true
  try {if (form.id) {
      await updateRiskPoint(form.id, payload) // 需后端提供 updateRiskPoint 接口
      ElMessage.success('风险点已更新')
    } else{
    await createRiskPoint(payload)
    ElMessage.success('已新增风险点')}
    dialogVisible.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

async function remove(row: RiskPointVO) {
  await ElMessageBox.confirm('确认停用该风险点？', '提示', { type: 'warning' })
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
      <el-button type="primary" @click="dialogVisible = true">新增风险点</el-button>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="type" label="类型" width="130" />
      <el-table-column prop="level" label="等级" width="90" />
      <el-table-column label="坐标" width="200">
        <template #default="{ row }">{{ row.lng?.toFixed(6) }}, {{ row.lat?.toFixed(6) }}</template>
      </el-table-column>
      <el-table-column prop="source" label="来源" width="100" />
      <el-table-column prop="status" label="状态" width="100" />
      <el-table-column prop="description" label="描述" min-width="220" show-overflow-tooltip />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button link type="danger" @click="remove(row)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" title="新增风险点" width="520px">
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
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
