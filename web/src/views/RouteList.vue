<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createRoute, deleteRoute, listRoutes, updateRoute } from '@/api/route'
import type { RouteVO } from '@/types/api'
import AmapKeyDialog from '@/components/AmapKeyDialog.vue'
import AmapLineEditor from '@/components/AmapLineEditor.vue'
import { formatDistance, lineDistance } from '@/utils/amap'

const loading = ref(false)
const list = ref<RouteVO[]>([])
const dialogVisible = ref(false)
const submitting = ref(false)
const editingId = ref<number | null>(null)
const keyDialogVisible = ref(false)
const editorRef = ref<InstanceType<typeof AmapLineEditor> | null>(null)

const previewVisible = ref(false)
const previewRoute = ref<RouteVO | null>(null)

const form = reactive({
  name: '',
  difficulty: 'MEDIUM',
  description: '',
  line: [] as number[][]
})

const difficulties = [
  { label: '轻松', value: 'EASY' },
  { label: '中等', value: 'MEDIUM' },
  { label: '困难', value: 'HARD' },
  { label: '极难', value: 'EXTREME' }
]

const difficultyText = (v: string) => difficulties.find((d) => d.value === v)?.label ?? v

const dialogTitle = computed(() => (editingId.value ? '编辑路线' : '新增路线'))
const liveDistance = computed(() => formatDistance(lineDistance(form.line)))

/** 坐标文本与地图双向同步：地图上点划后这里跟着变，手改文本地图跟着重绘。 */
const lineText = computed({
  get: () => form.line.map((p) => p[0].toFixed(5) + ',' + p[1].toFixed(5)).join('\n'),
  set: (text: string) => {
    form.line = text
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
})

async function load() {
  loading.value = true
  try {
    list.value = await listRoutes()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  form.name = ''
  form.difficulty = 'MEDIUM'
  form.description = ''
  form.line = []
  dialogVisible.value = true
}

function openEdit(row: RouteVO) {
  editingId.value = row.id
  form.name = row.name
  form.difficulty = row.difficulty || 'MEDIUM'
  form.description = row.description || ''
  form.line = (row.line || []).map((p) => [p[0], p[1]])
  dialogVisible.value = true
}

function openPreview(row: RouteVO) {
  previewRoute.value = row
  previewVisible.value = true
}

async function submit() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写路线名称')
    return
  }
  if (form.line.length < 2) {
    ElMessage.warning('至少要在图上点出两个节点才能成线')
    return
  }
  submitting.value = true
  try {
    const payload = {
      name: form.name.trim(),
      difficulty: form.difficulty,
      description: form.description,
      line: form.line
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

function onKeySaved() {
  editorRef.value?.reload()
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <el-button type="primary" @click="openCreate">新增路线</el-button>
      <el-button :loading="loading" @click="load">刷新</el-button>
      <el-button link @click="keyDialogVisible = true">地图 Key 设置</el-button>
      <span class="spacer" />
      <span style="color: #909399; font-size: 13px">坐标统一 WGS-84，可在底图上直接点划</span>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="路线名称" min-width="160" />
      <el-table-column label="难度" width="100">
        <template #default="{ row }">{{ difficultyText(row.difficulty) }}</template>
      </el-table-column>
      <el-table-column label="长度" width="110">
        <template #default="{ row }">
          {{ row.distanceM ? (row.distanceM / 1000).toFixed(2) + ' km' : '—' }}
        </template>
      </el-table-column>
      <el-table-column label="节点数" width="90">
        <template #default="{ row }">{{ row.line?.length || 0 }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100" />
      <el-table-column prop="description" label="说明" min-width="180" show-overflow-tooltip />
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openPreview(row)">看轨迹</el-button>
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="1000px" top="6vh">
      <div class="editor-wrap">
        <div class="editor-map">
          <AmapLineEditor
            ref="editorRef"
            v-model="form.line"
            :height="460"
            @need-key="keyDialogVisible = true"
          />
        </div>
        <div class="editor-form">
          <el-form :model="form" label-position="top">
            <el-form-item label="路线名称">
              <el-input v-model="form.name" placeholder="例如：西湖群山人字线" />
            </el-form-item>
            <el-form-item label="难度">
              <el-select v-model="form.difficulty" style="width: 100%">
                <el-option v-for="d in difficulties" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="说明">
              <el-input v-model="form.description" type="textarea" :rows="3" />
            </el-form-item>
            <el-form-item label="轨迹坐标（可手工微调）">
              <el-input
                v-model="lineText"
                type="textarea"
                :rows="6"
                placeholder="每行一个点：经度,纬度"
              />
            </el-form-item>
            <div class="editor-stat">当前 {{ form.line.length }} 个节点，里程约 {{ liveDistance }}</div>
          </el-form>
        </div>
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="previewVisible" :title="'轨迹预览 · ' + (previewRoute?.name || '')" width="860px">
      <AmapLineEditor :model-value="previewRoute?.line || []" :height="460" readonly />
      <div style="margin-top: 10px; font-size: 13px; color: #606266">
        节点 {{ previewRoute?.line?.length || 0 }} 个 · 里程
        {{ formatDistance(previewRoute?.distanceM || 0) }}
      </div>
    </el-dialog>

    <AmapKeyDialog v-model="keyDialogVisible" @saved="onKeySaved" />
  </div>
</template>

<style scoped>
.editor-wrap {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.editor-map {
  flex: 1;
  min-width: 0;
}

.editor-form {
  width: 320px;
  flex-shrink: 0;
}

.editor-stat {
  font-size: 12px;
  color: #909399;
  padding-left: 2px;
}
</style>