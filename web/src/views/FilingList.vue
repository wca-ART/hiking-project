<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listFilings } from '@/api/filing'
import { listRoutes } from '@/api/route'
import type { FilingVO, RouteVO } from '@/types/api'
import { FILING_STATUS, tagOf } from '@/constants/enums'

const router = useRouter()
const loading = ref(false)
const list = ref<FilingVO[]>([])
const total = ref(0)
const routes = ref<RouteVO[]>([])
const routeId = ref<number | undefined>(undefined)
const dateRange = ref<[Date, Date] | null>(null)

const query = reactive({
  status: '',
  keyword: '',
  page: 1,
  size: 20
})



async function load() {
  loading.value = true
  try {
    const res = await listFilings({
      status: query.status || undefined,
      routeId: routeId.value,
      from: dateRange.value?.[0]?.toISOString(),
      to: dateRange.value?.[1]?.toISOString(),
      keyword: query.keyword || undefined,
      page: query.page,
      size: query.size
    })
    list.value = res.list
    total.value = res.total
  } catch {
    // 错误提示由 api/request.ts 的拦截器统一弹出
  } finally {
    loading.value = false
  }
}

function reset() {
  query.status = ''
  query.keyword = ''
  routeId.value = undefined
  dateRange.value = null
  query.page = 1
  load()
}

onMounted(async () => {
  try {
    routes.value = await listRoutes()
  } catch {
    // 路线下拉失败不影响备案列表本身
  }
  await load()
})
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 160px">
        <el-option v-for="(item, key) in FILING_STATUS" :key="key" :label="item.label" :value="key" />
      </el-select>
      <el-select v-model="routeId" placeholder="全部路线" clearable style="width: 180px">
        <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
      </el-select>
      <el-date-picker
        v-model="dateRange"
        type="datetimerange"
        range-separator="至"
        start-placeholder="计划开始"
        end-placeholder="计划结束"
        unlink-panels
        style="width: 360px"
      />
      <el-input
        v-model="query.keyword"
        placeholder="姓名 / 手机号 / 回执号"
        style="width: 220px"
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
          {{ new Date(row.planStartAt).toLocaleString() }} →
          {{ new Date(row.planEndAt).toLocaleString() }}
        </template>
      </el-table-column>
      <el-table-column label="同行人" width="90">
        <template #default="{ row }">{{ row.companions?.length || 0 }} 人</template>
      </el-table-column>
      <el-table-column label="状态" width="130">
        <template #default="{ row }">
          <el-tag :type="tagOf(FILING_STATUS, row.status).type" effect="light">
            {{ tagOf(FILING_STATUS, row.status).label }}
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
      <template #empty>
        <el-empty description="暂无备案数据" :image-size="80" />
      </template>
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