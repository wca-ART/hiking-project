<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createRoute, deleteRoute, listRoutes, updateRoute } from '@/api/route'
import type { RouteVO } from '@/types/api'
import { DIFFICULTY, ROUTE_STATUS, tagOf } from '@/constants/enums'

const loading = ref(false)
const list = ref<RouteVO[]>([])
const dialogVisible = ref(false)
const submitting = ref(false)
const editingId = ref<number | null>(null)
const editingStatus = ref<string | undefined>(undefined)
const dialogTitle = computed(() => (editingId.value ? '编辑路线' : '新增路线'))

const form = reactive({
  name: '',
  difficulty: 'MEDIUM',
  description: '',
  lineText: ''
})

const difficulties = [
  { label: '轻松', value: 'EASY' },
  { label: '中等', value: 'MEDIUM' },
  { label: '困难', value: 'HARD' },
  { label: '极难', value: 'EXTREME' }
]

async function load() {
  loading.value = true
  try {
    list.value = await listRoutes()
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  } finally {
    loading.value = false
  }
}

function openDialog(row?: RouteVO) {
  if (row) {
    editingId.value = row.id
    editingStatus.value = row.status
    form.name = row.name
    form.difficulty = row.difficulty
    form.description = row.description || ''
    form.lineText = (row.line || []).map((p) => `${p[0]},${p[1]}`).join('\n')
  } else {
    editingId.value = null
    editingStatus.value = undefined
    form.name = ''
    form.difficulty = 'MEDIUM'
    form.description = ''
    form.lineText = '120.130000,30.250000\n120.135000,30.256000'
  }
  dialogVisible.value = true
}

function formatPoint(point?: number[]): string {
  return point ? `${point[0].toFixed(5)}, ${point[1].toFixed(5)}` : '—'
}

function parseLine(text: string): number[][] {
  return text
    .split('\n')
    .map((row) => row.trim())
    .filter(Boolean)
    .map((row) =>
      row
        .split(/[,\s]+/)
        .filter(Boolean)
        .map((v) => Number(v))
    )
    .filter((pair) => pair.length >= 2 && pair.every((n) => Number.isFinite(n)))
    .map((pair) => [pair[0], pair[1]])
}

async function submit() {
  const line = parseLine(form.lineText)
  if (!form.name) {
    ElMessage.warning('请填写路线名称')
    return
  }
  if (line.length < 2) {
    ElMessage.warning('至少需要两行坐标：经度,纬度')
    return
  }
  submitting.value = true
  try {
    const payload = {
      name: form.name,
      difficulty: form.difficulty,
      description: form.description,
      line,
      status: editingId.value ? editingStatus.value : undefined
    }
    if (editingId.value) {
      await updateRoute(editingId.value, payload)
      ElMessage.success('路线已更新')
    } else {
      await createRoute(payload)
      ElMessage.success('路线已创建')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  } finally {
    submitting.value = false
  }
}

async function remove(row: RouteVO) {
  const confirmed = await ElMessageBox.confirm(
    `确认停用路线「${row.name}」？历史备案不受影响。`,
    '提示',
    { type: 'warning' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteRoute(row.id)
    ElMessage.success('已停用')
    await load()
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  }
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <el-button type="primary" @click="openDialog">新增路线</el-button>
      <el-button :loading="loading" @click="load">刷新</el-button>
      <span class="spacer" />
      <span style="color: #909399; font-size: 13px">坐标统一 WGS-84，格式「经度,纬度」</span>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="路线名称" min-width="160" />
      <el-table-column label="难度" width="100">
        <template #default="{ row }">
          <el-tag :type="tagOf(DIFFICULTY, row.difficulty).type" effect="light">
            {{ tagOf(DIFFICULTY, row.difficulty).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="长度" width="110">
        <template #default="{ row }">
          {{ row.distanceM ? (row.distanceM / 1000).toFixed(2) + ' km' : '—' }}
        </template>
      </el-table-column>
      <el-table-column label="节点数" width="90">
        <template #default="{ row }">{{ row.line?.length || 0 }}</template>
      </el-table-column>
      <el-table-column label="起终点" min-width="210">
        <template #default="{ row }">
          <span v-if="row.line?.length" style="color: #667085; font-size: 12px">
            {{ formatPoint(row.line[0]) }} → {{ formatPoint(row.line[row.line.length - 1]) }}
          </span>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="tagOf(ROUTE_STATUS, row.status).type" effect="light">
            {{ tagOf(ROUTE_STATUS, row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="说明" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">停用</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="还没有路线，先新增一条吧" :image-size="80" />
      </template>
    </el-table>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="min(620px, 92vw)"
      :close-on-click-modal="false"
    >
      <el-form :model="form" label-width="90px">
        <el-form-item label="名称">
          <el-input v-model="form.name" placeholder="例如：西湖群山人字线" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="form.difficulty" style="width: 200px">
            <el-option v-for="d in difficulties" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="轨迹坐标">
          <el-input
            v-model="form.lineText"
            type="textarea"
            :rows="8"
            placeholder="每行一个点：经度,纬度"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>