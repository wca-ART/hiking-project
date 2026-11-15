<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listFilings } from '@/api/filing'
import type { FilingVO } from '@/types/api'
import { formatDateTime } from '@/api/date'
import { ElMessage } from 'element-plus'
import { listRoutes } from '@/api/route'
interface RouteVO {
  id: number
  name: string

}
const router = useRouter()
const loading = ref(false)
const list = ref<FilingVO[]>([])
const total = ref(0)
const routes = ref<RouteVO[]>([])
const query = reactive({
  status: '',
  keyword: '',
  routeId: undefined as number | undefined,
  range: [] as string[], // [开始, 结束]，格式 YYYY-MM-DD HH:mm:ss
  page: 1,
  size: 20
})

const statusText: Record<string, string> = {
  DRAFT: '草稿',
  SUBMITTED: '待同行人确认',
  FILED: '已备案',
  ONGOING: '进行中',
  DONE: '已完成',
  CANCELED: '已取消'
}

const statusTag: Record<string, string> = {
  DRAFT: 'info',
  SUBMITTED: 'warning',
  FILED: 'primary',
  ONGOING: 'success',
  DONE: '',
  CANCELED: 'info'
}

async function load() {
  loading.value = true
  try {
    const res = await listFilings({
      status: query.status || undefined,
      keyword: query.keyword || undefined,
      routeId: query.routeId, // 需求16：按路线检索
      startAt: query.range?.[0] || undefined, // 需求16：按时段检索
      endAt: query.range?.[1] || undefined,
      page: query.page,
      size: query.size
    })
    list.value = res.list
    total.value = res.total
  }catch {
    ElMessage.error('备案列表加载失败')
  } finally {
    loading.value = false
  }
}

function reset() {
  query.status = ''
  query.keyword = ''
  query.page = 1
  load()
}

onMounted(async () => {
  // 路线筛选下拉数据加载失败时降级为仅状态/关键词检索
  try {
    routes.value = await listRoutes()
  }catch (err){
    /* 忽略，路线筛选不可用 */
  }
})
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="query.page = 1; load()">
        <el-option v-for="(label, key) in statusText" :key="key" :label="label" :value="key" />
      </el-select>
      <el-select
        v-model="query.routeId"
        placeholder="全部路线"
        clearable
        style="width: 170px"
        @change="query.page = 1; load()"
      >
        <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
      </el-select>
      <el-date-picker
        v-model="query.range"
        type="datetimerange"
        range-separator="至"
        start-placeholder="计划开始"
        end-placeholder="计划结束"
        value-format="YYYY-MM-DD HH:mm:ss"
        style="width: 280px"
        @change="query.page = 1; load()"
      />
      <el-input
        v-model="query.keyword"
        placeholder="姓名 / 手机号 / 回执号"
        style="width: 240px"
        clearable
        @keyup.enter="query.page = 1; load()"
      />
      <el-button type="primary" @click="query.page = 1; load()">查询</el-button>
      <el-button @click="reset">重置</el-button>
      <span class="spacer" />
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="receiptNo" label="回执号" width="150">
        <template #default="{ row }">{{ row.receiptNo || '—' }}</template>
      </el-table-column>
      <el-table-column prop="username" label="出行人" width="110">
        <template #default="{ row }">{{ row.username || row.userId }}</template>
      </el-table-column>
      <el-table-column prop="routeName" label="路线" min-width="160">
        <template #default="{ row }">{{ row.routeName || '自定义路线' }}</template>
      </el-table-column>
      <el-table-column label="计划时段" min-width="230">
        <template #default="{ row }">
          {{ formatDateTime(row.planStartAt)}} →
          {{ formatDateTime(row.planEndAt) }}
        </template>
      </el-table-column>
      <el-table-column label="同行人" width="90">
        <template #default="{ row }">{{ row.companions?.length || 0 }} 人</template>
      </el-table-column>
      <el-table-column label="状态" width="130">
        <template #default="{ row }">
          <el-tag :type="statusTag[row.status] || 'info'" effect="light">
            {{ statusText[row.status] || row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="下次打卡" width="170">
        <template #default="{ row }">
          {{ row.nextCheckInAt ? new Date(row.nextCheckInAt).toLocaleString() : '—' }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/filings/${row.id}`)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      v-model:current-page="query.page"
      v-model:page-size="query.size"
      :total="total"
      :page-sizes="[10, 20, 50]"
      layout="total, sizes, prev, pager, next"
      style="margin-top: 14px; justify-content: flex-end"
      @current-change="load"
      @size-change="query.page = 1; load()"
    />
  </div>
</template>
