<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { anomalySummary, disposeAnomaly, listAnomalies } from '@/api/anomaly'
import type { AnomalyVO } from '@/types/api'
import { ANOMALY_SEVERITY, ANOMALY_STATUS, ANOMALY_TYPE, labelOf, tagOf } from '@/constants/enums'

const router = useRouter()

const loading = ref(false)
const list = ref<AnomalyVO[]>([])
const total = ref(0)
const openCount = ref(0)
const page = ref(1)
const status = ref('OPEN')

async function load() {
  loading.value = true
  try {
    const [res, summary] = await Promise.all([
      listAnomalies(status.value || undefined, page.value, 20),
      anomalySummary()
    ])
    list.value = res.list
    total.value = res.total
    openCount.value = summary.open
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  } finally {
    loading.value = false
  }
}

async function dispose(row: AnomalyVO) {
  const result = await ElMessageBox.prompt(
    '填写处置说明（例如：已电话联系本人，确认安全）',
    '处置异常',
    {
      inputPlaceholder: '处置说明',
      inputValidator: (v: string) => (v && v.trim().length > 0 ? true : '必须填写处置说明')
    }
  ).catch(() => null)
  if (!result) {
    return
  }
  try {
    await disposeAnomaly(row.id, result.value, true)
    ElMessage.success('已处置')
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
      <el-alert
        :title="`当前待处理异常 ${openCount} 条`"
        :type="openCount > 0 ? 'warning' : 'success'"
        :closable="false"
        style="flex: 1; max-width: 360px"
      />
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 160px" @change="page = 1; load()">
        <el-option label="待处理" value="OPEN" />
        <el-option label="已确认" value="ACKED" />
        <el-option label="已关闭" value="CLOSED" />
      </el-select>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="备案号" width="100">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/filings/${row.filingId}`)">
            #{{ row.filingId }}
          </el-button>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="130">
        <template #default="{ row }">{{ labelOf(ANOMALY_TYPE, row.type) }}</template>
      </el-table-column>
      <el-table-column label="等级" width="100">
        <template #default="{ row }">
          <el-tag :type="tagOf(ANOMALY_SEVERITY, row.severity).type" effect="light">
            {{ tagOf(ANOMALY_SEVERITY, row.severity).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="detail" label="判定说明" min-width="260" show-overflow-tooltip />
      <el-table-column label="触发时间" width="180">
        <template #default="{ row }">
          {{ row.triggeredAt ? new Date(row.triggeredAt).toLocaleString() : '—' }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="tagOf(ANOMALY_STATUS, row.status).type" effect="light">
            {{ tagOf(ANOMALY_STATUS, row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status !== 'CLOSED'" link type="primary" @click="dispose(row)">
            处置
          </el-button>
          <span v-else style="color: #c0c4cc">已完成</span>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="没有待处理的异常，一切正常" :image-size="80" />
      </template>
    </el-table>

    <el-pagination
      v-model:current-page="page"
      :total="total"
      :page-size="20"
      layout="total, prev, pager, next"
      style="margin-top: 12px; justify-content: flex-end"
      @current-change="load"
    />
  </div>
</template>