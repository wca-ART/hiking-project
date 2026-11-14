<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { anomalySummary, disposeAnomaly, listAnomalies } from '@/api/anomaly'
import type { AnomalyVO } from '@/types/api'

const loading = ref(false)
const list = ref<AnomalyVO[]>([])
const total = ref(0)
const openCount = ref(0)
const page = ref(1)
const status = ref('OPEN')

const typeText: Record<string, string> = {
  TIMEOUT: '超时未打卡',
  DEVIATION: '偏离路线',
  STILL: '长时间静止'
}

const severityText: Record<string, string> = {
  LOW: '低',
  MEDIUM: '中',
  HIGH: '高'
}

const severityTag: Record<string, string> = {
  LOW: 'info',
  MEDIUM: 'warning',
  HIGH: 'danger'
}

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
  } finally {
    loading.value = false
  }
}

async function dispose(row: AnomalyVO, close = true) {
  const { value } = await ElMessageBox.prompt(
    close ? '填写处置说明（例如：已电话联系本人，确认安全）' : '填写跟进说明（不关闭，继续观察）',
    close ? '关闭异常' : '确认异常',
    {
      inputPlaceholder: '处置说明',
      inputValidator: (v: string) => (v && v.trim().length > 0 ? true : '必须填写说明')
    }
  )
  await disposeAnomaly(row.id, value, close)
  ElMessage.success(close ? '已关闭' : '已确认')
  await load()
}

function coordText(row: AnomalyVO): string {
  if (row.lastLng == null || row.lastLat == null) return '无定位'
  return `${row.lastLng.toFixed(5)}, ${row.lastLat.toFixed(5)}`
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
        style="flex: 1; max-width: 320px"
      />
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 160px" @change="page = 1; load()">
        <el-option label="待处理" value="OPEN" />
        <el-option label="已确认" value="ACKED" />
        <el-option label="已关闭" value="CLOSED" />
      </el-select>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="expand">
        <template #default="{ row }">
          <div style="padding: 12px 24px; line-height: 1.9">
            <div><b>判定说明：</b>{{ row.detail || '—' }}</div>
            <div><b>最后上报位置：</b>{{ coordText(row) }}（{{ row.lastReportedAt ? new Date(row.lastReportedAt).toLocaleString() : '无上报时间' }}）</div>
            <div><b>紧急联系人：</b>{{ row.emergencyContacts && row.emergencyContacts.length ? row.emergencyContacts.join('、') : '未填写' }}</div>
            <div><b>轨迹：</b>{{ row.hasTrack ? '有轨迹，可在备案详情回放' : '无轨迹' }}</div>
            <div v-if="row.disposeNote"><b>处置记录：</b>{{ row.disposeNote }}</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="出行人" width="200">
        <template #default="{ row }">
          <div>{{ row.realName || row.username || row.userId }}</div>
          <div style="color: #909399; font-size: 12px">{{ row.maskedPhone || '—' }}</div>
        </template>
      </el-table-column>
      <el-table-column prop="routeName" label="路线" width="160" show-overflow-tooltip />
      <el-table-column label="类型" width="130">
        <template #default="{ row }">{{ typeText[row.type] || row.type }}</template>
      </el-table-column>
      <el-table-column label="等级" width="90">
        <template #default="{ row }">
          <el-tag :type="severityTag[row.severity] || 'info'" effect="light">
            {{ severityText[row.severity] || row.severity }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="最后位置" width="200">
        <template #default="{ row }">{{ coordText(row) }}</template>
      </el-table-column>
      <el-table-column label="触发时间" width="180">
        <template #default="{ row }">
          {{ row.triggeredAt ? new Date(row.triggeredAt).toLocaleString() : '—' }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'OPEN' ? 'danger' : row.status === 'CLOSED' ? 'info' : 'warning'" size="small">
            {{ row.status === 'OPEN' ? '待处理' : row.status === 'CLOSED' ? '已关闭' : '已确认' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="170" fixed="right">
        <template #default="{ row }">
          <template v-if="row.status !== 'CLOSED'">
            <el-button link type="primary" @click="dispose(row, false)">确认</el-button>
            <el-button link type="danger" @click="dispose(row, true)">关闭</el-button>
          </template>
          <span v-else style="color: #c0c4cc">已完成</span>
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
  </div>
</template>
