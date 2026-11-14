<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listFeedback, reviewFeedback } from '@/api/feedback'
import { listRoutes } from '@/api/route'
import type { FeedbackVO, RouteVO } from '@/types/api'

const loading = ref(false)
const list = ref<FeedbackVO[]>([])
const total = ref(0)
const page = ref(1)
const status = ref('PENDING')
const routes = ref<RouteVO[]>([])

const dialogVisible = ref(false)
const current = ref<FeedbackVO | null>(null)
const submitting = ref(false)

const form = reactive({
  action: 'APPROVE' as 'APPROVE' | 'MERGE' | 'REJECT',
  note: '',
  routeId: undefined as number | undefined,
  level: 'MEDIUM',
  validDays: 30,
  targetPointId: undefined as number | undefined
})

const statusText: Record<string, string> = {
  PENDING: '待审核',
  APPROVED: '已采纳',
  MERGED: '已合并',
  REJECTED: '已驳回'
}

async function load() {
  loading.value = true
  try {
    const res = await listFeedback(status.value || undefined, page.value, 20)
    list.value = res.list
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function open(row: FeedbackVO) {
  current.value = row
  form.action = 'APPROVE'
  form.note = ''
  form.routeId = undefined
  form.level = 'MEDIUM'
  form.validDays = 30
  form.targetPointId = undefined
  dialogVisible.value = true
}

async function submit() {
  if (!current.value) return
  submitting.value = true
  try {
    await reviewFeedback(current.value.id, {
      action: form.action,
      note: form.note || undefined,
      routeId: form.routeId,
      level: form.action === 'APPROVE' ? form.level : undefined,
      validDays: form.action === 'APPROVE' ? form.validDays : undefined,
      targetPointId: form.action === 'MERGE' ? form.targetPointId : undefined
    })
    ElMessage.success('审核完成')
    dialogVisible.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  routes.value = await listRoutes()
  await load()
})
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 160px" @change="page = 1; load()">
        <el-option label="待审核" value="PENDING" />
        <el-option label="已采纳" value="APPROVED" />
        <el-option label="已驳回" value="REJECTED" />
      </el-select>
      <el-button :loading="loading" @click="load">刷新</el-button>
      <span class="spacer" />
      <el-alert
        title="采纳后会自动生成一个有效期内的风险点，推送给该路线的出行者"
        type="info"
        :closable="false"
        style="max-width: 420px"
      />
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="userId" label="提交人" width="100" />
      <el-table-column label="类型" width="120">
        <template #default="{ row }">{{ row.type }}</template>
      </el-table-column>
      <el-table-column label="坐标" width="200">
        <template #default="{ row }">
          {{ row.lng != null && row.lat != null ? `${row.lng.toFixed(6)}, ${row.lat.toFixed(6)}` : '—' }}
        </template>
      </el-table-column>
      <el-table-column prop="content" label="描述" min-width="240" show-overflow-tooltip />
      <el-table-column label="提交时间" width="180">
        <template #default="{ row }">
          {{ row.createdAt ? new Date(row.createdAt).toLocaleString() : '—' }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">{{ statusText[row.status] || row.status }}</template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status === 'PENDING'" link type="primary" @click="open(row)">审核</el-button>
          <span v-else style="color: #c0c4cc">{{ row.reviewNote || '已处理' }}</span>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      v-model:current-page="page"
      :total="total"
      :page-size="20"
      layout="total, prev, pager, next"
      style="margin-top: 12px; justify-content: flex-end"
      @current-change="load"
    />

    <el-dialog v-model="dialogVisible" title="审核出行者反馈" width="520px">
      <el-descriptions :column="1" border style="margin-bottom: 16px">
        <el-descriptions-item label="描述">{{ current?.content || '—' }}</el-descriptions-item>
        <el-descriptions-item label="坐标">
          {{ current?.lng != null ? `${current?.lng?.toFixed(6)}, ${current?.lat?.toFixed(6)}` : '—' }}
        </el-descriptions-item>
      </el-descriptions>
      <el-form :model="form" label-width="90px">
        <el-form-item label="处理方式">
          <el-radio-group v-model="form.action">
            <el-radio-button value="APPROVE">采纳并建点</el-radio-button>
            <el-radio-button value="MERGE">并入已有</el-radio-button>
            <el-radio-button value="REJECT">驳回</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.action === 'APPROVE'" label="所属路线">
          <el-select v-model="form.routeId" placeholder="可不选" clearable style="width: 100%">
            <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.action === 'APPROVE'" label="等级">
          <el-radio-group v-model="form.level">
            <el-radio-button value="LOW">低</el-radio-button>
            <el-radio-button value="MEDIUM">中</el-radio-button>
            <el-radio-button value="HIGH">高</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.action === 'APPROVE'" label="有效期">
          <el-input-number v-model="form.validDays" :min="1" :max="365" />
          <span style="margin-left: 8px; color: #909399">天</span>
        </el-form-item>
        <el-form-item v-if="form.action === 'MERGE'" label="目标点位">
          <el-input-number v-model="form.targetPointId" :min="1" placeholder="风险点 ID" style="width: 100%" />
        </el-form-item>
        <el-form-item label="审核备注">
          <el-input v-model="form.note" type="textarea" :rows="2" placeholder="可选，会记录在反馈上" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>
