<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { AlarmClock, Bell, Document, MapLocation, Refresh } from '@element-plus/icons-vue'
import { listFilings } from '@/api/filing'
import { listRoutes } from '@/api/route'
import { listWarnings } from '@/api/warning'
import { anomalySummary, listAnomalies } from '@/api/anomaly'
import type { AnomalyVO } from '@/types/api'
import { ANOMALY_SEVERITY, ANOMALY_TYPE, FILING_STATUS, tagOf } from '@/constants/enums'
import { useUserStore } from '@/store/user'

const router = useRouter()
const user = useUserStore()

const loading = ref(false)
const stats = ref({ ongoing: 0, anomalies: 0, warnings: 0, routes: 0 })
const recent = ref<AnomalyVO[]>([])

const statusOrder = ['DRAFT', 'SUBMITTED', 'FILED', 'ONGOING', 'DONE', 'CANCELED'] as const
const statusCounts = ref<Record<string, number>>({})
const maxStatus = computed(() =>
  Math.max(1, ...statusOrder.map((s) => statusCounts.value[s] || 0))
)
const totalFilings = computed(() =>
  statusOrder.reduce((sum, s) => sum + (statusCounts.value[s] || 0), 0)
)

function statusPercent(status: string): string {
  const value = statusCounts.value[status] || 0
  const percent = Math.round((value / maxStatus.value) * 100)
  return `${value > 0 ? Math.max(6, percent) : 0}%`
}

const today = new Date().toLocaleDateString('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long'
})

const cards = [
  { key: 'ongoing', label: '进行中备案', icon: Document, tone: 'blue', to: '/filings' },
  { key: 'anomalies', label: '待处理异常', icon: AlarmClock, tone: 'red', to: '/anomalies' },
  { key: 'warnings', label: '生效预警', icon: Bell, tone: 'amber', to: '/warnings' },
  { key: 'routes', label: '可用路线', icon: MapLocation, tone: 'green', to: '/routes' }
] as const

async function load() {
  loading.value = true
  const [ongoing, warnings, routes, summary, anomalies] = await Promise.allSettled([
    listFilings({ status: 'ONGOING', page: 1, size: 1 }),
    listWarnings('PUBLISHED', 1, 1),
    listRoutes(),
    anomalySummary(),
    listAnomalies('OPEN', 1, 5)
  ])

  if (ongoing.status === 'fulfilled') {
    stats.value.ongoing = ongoing.value.total
  }
  if (warnings.status === 'fulfilled') {
    stats.value.warnings = warnings.value.total
  }
  if (routes.status === 'fulfilled') {
    stats.value.routes = routes.value.length
  }
  if (summary.status === 'fulfilled') {
    stats.value.anomalies = summary.value.open
  }
  if (anomalies.status === 'fulfilled') {
    recent.value = anomalies.value.list
  }

  const statusResults = await Promise.allSettled(
    statusOrder.map((status) => listFilings({ status, page: 1, size: 1 }))
  )
  statusResults.forEach((result, index) => {
    if (result.status === 'fulfilled') {
      statusCounts.value[statusOrder[index]] = result.value.total
    }
  })
  loading.value = false
}

onMounted(load)
</script>

<template>
  <div class="dashboard">
    <section class="hero">
      <div class="hero-text">
        <p class="hero-eyebrow">{{ today }}</p>
        <h2>欢迎回来，{{ user.username || '管理员' }}</h2>
        <p class="hero-sub">
          当前有 <strong>{{ stats.anomalies }}</strong> 条异常待处理，<strong>{{ stats.ongoing }}</strong>
          条备案正在进行中。
        </p>
      </div>

      <svg class="hero-art" viewBox="0 0 320 150" aria-hidden="true">
        <circle cx="252" cy="34" r="16" fill="rgba(255, 208, 75, 0.9)" />
        <path
          d="M0 150 62 74l26 30 34-44 44 52 26-22 40 50 44-34 44 48v-4H0z"
          fill="rgba(255, 255, 255, 0.16)"
        />
        <path
          d="M0 150 54 104l30 20 36-34 40 34 30-18 40 30 40-22 50 26v10H0z"
          fill="rgba(255, 255, 255, 0.09)"
        />
      </svg>
    </section>

    <section class="stat-grid">
      <button
        v-for="c in cards"
        :key="c.key"
        type="button"
        class="stat-card"
        @click="router.push(c.to)"
      >
        <span class="stat-icon" :class="c.tone">
          <el-icon><component :is="c.icon" /></el-icon>
        </span>
        <span class="stat-body">
          <span class="stat-value">{{ stats[c.key] }}</span>
          <span class="stat-label">{{ c.label }}</span>
        </span>
      </button>
    </section>

    <section class="lower-grid">
      <div class="page-card">
        <div class="card-head">
          <h3>待处理异常</h3>
          <el-button
            text
            type="primary"
            :icon="Refresh"
            :loading="loading"
            @click="load"
          >
            刷新
          </el-button>
        </div>

        <el-table v-loading="loading" :data="recent" size="small">
          <el-table-column label="类型" width="120">
            <template #default="{ row }">
              {{ ANOMALY_TYPE[row.type] || row.type }}
            </template>
          </el-table-column>
          <el-table-column label="等级" width="90">
            <template #default="{ row }">
              <el-tag :type="tagOf(ANOMALY_SEVERITY, row.severity).type" effect="light" size="small">
                {{ tagOf(ANOMALY_SEVERITY, row.severity).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="触发时间" min-width="160">
            <template #default="{ row }">
              {{ new Date(row.triggeredAt).toLocaleString() }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90" align="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="router.push(`/filings/${row.filingId}`)">
                查看
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无待处理异常" :image-size="72" />
          </template>
        </el-table>
      </div>

      <div class="page-card quick-card">
        <h3>快捷操作</h3>
        <p class="text-muted">常用入口，直接跳到对应页面。</p>
        <div class="quick-list">
          <el-button @click="router.push('/routes')">维护路线</el-button>
          <el-button @click="router.push('/risk-points')">新增风险点</el-button>
          <el-button @click="router.push('/warnings')">发布预警</el-button>
          <el-button @click="router.push('/filings')">查看备案</el-button>
        </div>

        <div class="tip">
          <strong>提示</strong>
          <p>
            备案数据由出行者 App 提交，管理员在这里只做检索、回放和处置；路线与风险点位会影响异常判定。
          </p>
        </div>
      </div>
    </section>

    <section class="page-card status-panel">
      <div class="card-head">
        <h3>备案状态分布</h3>
        <span class="text-muted">共 {{ totalFilings }} 条</span>
      </div>
      <div class="status-bars">
        <div v-for="s in statusOrder" :key="s" class="status-row">
          <span class="status-name">{{ FILING_STATUS[s].label }}</span>
          <span class="status-track">
            <span class="status-fill" :class="s.toLowerCase()" :style="{ width: statusPercent(s) }" />
          </span>
          <span class="status-count">{{ statusCounts[s] || 0 }}</span>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.dashboard {
  display: grid;
  gap: 16px;
}

.hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 160px;
  padding: 26px 30px;
  overflow: hidden;
  color: #fff;
  background: linear-gradient(130deg, #16324f 0%, #2b5a7d 58%, #3f6a8f 100%);
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(19, 45, 70, 0.28);
}

.hero-eyebrow {
  margin: 0 0 8px;
  font-size: 12px;
  letter-spacing: 1px;
  color: #b9d2ec;
}

.hero h2 {
  margin: 0 0 8px;
  font-size: 24px;
  font-weight: 600;
}

.hero-sub {
  margin: 0;
  font-size: 13px;
  color: #d5e5f5;
}

.hero-sub strong {
  font-size: 16px;
  color: #ffd04b;
}

.hero-art {
  width: 320px;
  height: 150px;
  margin: -20px -10px -20px 0;
  flex: 0 0 auto;
  opacity: 0.95;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stat-card {
  display: flex;
  gap: 14px;
  align-items: center;
  padding: 18px;
  text-align: left;
  cursor: pointer;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  box-shadow: var(--shadow-card);
  transition: transform 0.16s ease, box-shadow 0.16s ease;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 14px 30px rgba(16, 24, 40, 0.1);
}

.stat-icon {
  display: grid;
  width: 46px;
  height: 46px;
  font-size: 20px;
  border-radius: 12px;
  place-items: center;
}

.stat-icon.blue {
  color: #2b6cb0;
  background: #e8f1fb;
}

.stat-icon.red {
  color: #d64545;
  background: #fdecec;
}

.stat-icon.amber {
  color: #b7791f;
  background: #fdf3e1;
}

.stat-icon.green {
  color: #2f9e6e;
  background: #e6f6ef;
}

.stat-body {
  display: flex;
  flex-direction: column;
}

.stat-value {
  font-size: 26px;
  font-weight: 600;
  line-height: 1.2;
  color: var(--text-1);
}

.stat-label {
  margin-top: 2px;
  font-size: 12px;
  color: var(--text-3);
}

.lower-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr);
  gap: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.card-head h3,
.quick-card h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--text-1);
}

.quick-card .text-muted {
  margin: 6px 0 14px;
}

.quick-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.quick-list .el-button {
  margin-left: 0;
}

.tip {
  margin-top: 18px;
  padding: 14px 16px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--text-2);
  background: #f7f9fc;
  border-radius: 10px;
}

.tip strong {
  color: var(--text-1);
}

.tip p {
  margin: 4px 0 0;
}

.status-panel {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.status-bars {
  display: grid;
  gap: 10px;
  margin-top: 6px;
}

.status-row {
  display: grid;
  grid-template-columns: 90px 1fr 40px;
  gap: 12px;
  align-items: center;
  font-size: 13px;
}

.status-name {
  color: var(--text-2);
}

.status-track {
  height: 10px;
  overflow: hidden;
  background: #f2f5f9;
  border-radius: 999px;
}

.status-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.4s ease;
}

.status-fill.draft {
  background: #98a2b3;
}

.status-fill.submitted {
  background: #d9903e;
}

.status-fill.filed {
  background: #2b6cb0;
}

.status-fill.ongoing {
  background: #2f9e6e;
}

.status-fill.done {
  background: #5b8fc7;
}

.status-fill.canceled {
  background: #d64545;
}

.status-count {
  font-weight: 600;
  text-align: right;
  color: var(--text-1);
}

@media (max-width: 1100px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .lower-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .hero {
    padding: 22px;
  }

  .hero-art {
    display: none;
  }
}
</style>