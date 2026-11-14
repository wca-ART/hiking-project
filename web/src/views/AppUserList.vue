<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { listAppUsers } from '@/api/users'
import AppUserDrawer from '@/components/AppUserDrawer.vue'
import type { AppUserVO } from '@/types/api'

/**
 * 用户人员管理：App 端注册用户（role=USER）。
 * 与「管理员管理」区分：这里看的是出行者账号与其全部报备。
 */
const loading = ref(false)
const list = ref<AppUserVO[]>([])
const total = ref(0)
const drawerVisible = ref(false)
const activeUserId = ref<number | null>(null)

const query = reactive({
  keyword: '',
  page: 1,
  size: 20
})

async function load() {
  loading.value = true
  try {
    const res = await listAppUsers({
      keyword: query.keyword || undefined,
      page: query.page,
      size: query.size
    })
    list.value = res.list
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  load()
}

function reset() {
  query.keyword = ''
  query.page = 1
  load()
}

function openUser(row: AppUserVO) {
  activeUserId.value = row.id
  drawerVisible.value = true
}

function fmt(v?: string | null): string {
  return v ? new Date(v).toLocaleString() : '—'
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="App 端新注册的用户会按注册顺序倒序出现在列表最上方，点「刷新」即可拉取最新数据"
      style="margin-bottom: 12px"
    />
    <div class="toolbar">
      <el-input
        v-model="query.keyword"
        placeholder="用户名 / 昵称 / 实名 / 手机号"
        style="width: 260px"
        clearable
        @keyup.enter="search"
      />
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="reset">重置</el-button>
      <span class="spacer" />
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="id" label="账号 ID" width="90" />
      <el-table-column prop="username" label="用户名" min-width="140" />
      <el-table-column label="昵称" min-width="100">
        <template #default="{ row }">{{ row.nickname || '—' }}</template>
      </el-table-column>
      <el-table-column label="实名" min-width="100">
        <template #default="{ row }">{{ row.realName || '—' }}</template>
      </el-table-column>
      <el-table-column label="手机号" width="130">
        <template #default="{ row }">{{ row.phoneMasked || '—' }}</template>
      </el-table-column>
      <el-table-column label="身份证" width="180">
        <template #default="{ row }">{{ row.idCardMasked || '—' }}</template>
      </el-table-column>
      <el-table-column label="紧急联系人" min-width="150">
        <template #default="{ row }">
          <span v-if="row.emergencyContactName">
            {{ row.emergencyContactName }}
            <span v-if="row.emergencyContactPhone" class="sub">（{{ row.emergencyContactPhone }}）</span>
          </span>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column prop="filingCount" label="报备数" width="90" sortable />
      <el-table-column label="注册时间" width="170">
        <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.enabled ? 'success' : 'info'" effect="light">
            {{ row.enabled ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openUser(row)">查看信息</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      v-model:current-page="query.page"
      v-model:page-size="query.size"
      :total="total"
      :page-sizes="[10, 20, 50]"
      layout="total, sizes, prev, pager, next"
      style="margin-top: 12px; justify-content: flex-end"
      @current-change="load"
      @size-change="search"
    />

    <AppUserDrawer v-model="drawerVisible" :user-id="activeUserId" />
  </div>
</template>

<style scoped>
.sub {
  color: #909399;
}
</style>