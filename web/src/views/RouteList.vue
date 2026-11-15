<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createRoute, deleteRoute, listRoutes ,updateRoute} from '@/api/route'
import type { RouteVO } from '@/types/api'

const loading = ref(false)
const list = ref<RouteVO[]>([])
const dialogVisible = ref(false)
const submitting = ref(false)
const openDialog = () => {
  // 打开弹窗，重置表单
  form.id = undefined
  form.name = ''
  form.difficulty = ''
  form.lineText = ''
  dialogVisible.value = true
}
const form = reactive({
 id: undefined as number | undefined,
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
  } finally {
    loading.value = false
  }
}
function openCreate() {
  Object.assign(form, {
    id: undefined,
    name: '',
    difficulty: 'MEDIUM',
    description: '',
    lineText: '120.130000,30.250000\n120.135000,30.256000'
  })
  dialogVisible.value = true
}

function edit(row: RouteVO) {
  Object.assign(form, {
    id: row.id,
    name: row.name,
    difficulty: row.difficulty,
    description: row.description || '',
    lineText: row.line?.map((p) => p.join(',')).join('\n') || ''
  })
  dialogVisible.value = true
}

function parseLine(text: string): { line: number[][]; dropped: number } {
  const rows = text
    .split('\n')
    .map((row) => row.trim())
    .filter(Boolean)
  const line: number[][] = []
  let dropped = 0
  for (const row of rows) {
    const nums = row
      .split(/[,\s]+/)
      .filter(Boolean)
      .map((v) => Number(v))
    if (
      nums.length >= 2 &&
      nums.every((n) => Number.isFinite(n)) &&
      nums[0] >= -180 && nums[0] <= 180 &&
      nums[1] >= -90 && nums[1] <= 90
    ) {
      line.push([nums[0], nums[1]])
    } else {
      dropped++
    }
  }
  return { line, dropped }
}
async function submit() {
  if (!form.name) {
    ElMessage.warning('请填写路线名称')
    return
  }
  const { line, dropped } = parseLine(form.lineText)
  if (line.length < 2) {
    ElMessage.warning('至少需要两行坐标：经度,纬度')
    return
  }
  if (dropped > 0) {
    ElMessage.warning(`有 ${dropped} 行坐标无法解析（非数字或超出范围），已忽略`)
  }
  submitting.value = true
  try {
    if (form.id) {
      await updateRoute(form.id, {
        name: form.name,
        difficulty: form.difficulty,
        description: form.description,
        line
      }) // 需后端提供 updateRoute 接口
      ElMessage.success('路线已更新')
    } else {
      await createRoute({
        name: form.name,
        difficulty: form.difficulty,
        description: form.description,
        line
      })
      ElMessage.success('路线已创建')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // request.ts 已统一弹错，此处静默
  } finally {
    submitting.value = false
  }

}

async function remove(row: RouteVO) {
  await ElMessageBox.confirm(`确认停用路线「${row.name}」？历史备案不受影响。`, '提示', {
    type: 'warning'
  })
  await deleteRoute(row.id)
  ElMessage.success('已停用')
  await load()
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
      <el-table-column prop="difficulty" label="难度" width="100" />
      <el-table-column label="长度" width="110">
        <template #default="{ row }">
          {{ row.distanceM ? (row.distanceM / 1000).toFixed(2) + ' km' : '—' }}
        </template>
      </el-table-column>
      <el-table-column label="节点数" width="90">
        <template #default="{ row }">{{ row.line?.length || 0 }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100" />
      <el-table-column prop="description" label="说明" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button link type="danger" @click="remove(row)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" title="新增路线" width="620px">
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
