<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getAppUser } from '@/api/users'
import type { AppUserDetailVO, FilingVO } from '@/types/api'

/**
 * 用户信息抽屉：账号全量信息 + 该用户所有报备。
 * 出行备案列表/详情里的「查看」都用它，保证各处入口看到的是同一份数据。
 */
const props = defineProps<{
  modelValue: boolean
  userId?: number | null
}>()

const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

const router = useRouter()
const loading = ref(false)
const detail = ref<AppUserDetailVO | null>(null)

const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v)
})

const statusText: Record<string, string> = {
  DRAFT: '草稿',
  SUBMITTED: '待同行人确认',
  AUDITING: '待审核',
  FILED: '已备案',
  ONGOING: '进行中',
  DONE: '已完成',
  CANCELED: '已取消'
}

const statusTag: Record<string, string> = {
  DRAFT: 'info',
  SUBMITTED: 'warning',
  AUDITING: 'danger',
  FILED: 'primary',
  ONGOING: 'success',
  DONE: '',
  CANCELED: 'info'
}

async function load() {
  if (!props.userId) {
    detail.value = null
    return
  }
  loading.value = true
  try {
    detail.value = await getAppUser(props.userId)
  } finally {
    loading.value = false
  }
}

watch(
  () => [props.modelValue, props.userId],
  () => {
    if (props.modelValue) {
      load()
    }
  },
  { immediate: true }
)

function openFiling(row: FilingVO) {
  visible.value = false
  router.push(`/filings/${row.id}`)
}

function fmt(v?: string | null): string {
  return v ? new Date(v).toLocaleString() : '—'
}
</script>

<template>
  <el-drawer v-model="visible" title="用户信息" size="760px" destroy-on-close>
    <div v-loading="loading">
      <template v-if="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="账号 ID">{{ detail.id }}</el-descriptions-item>
          <el-descriptions-item label="用户名">{{ detail.username }}</el-descriptions-item>
          <el-descriptions-item label="昵称">{{ detail.nickname || '—' }}</el-descriptions-item>
          <el-descriptions-item label="实名">{{ detail.realName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="手机号">
            {{ detail.phone || detail.phoneMasked || '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="身份证">
            {{ detail.idCard || detail.idCardMasked || '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="紧急联系人">
            {{ detail.emergencyContactName || '—' }}
            <span v-if="detail.emergencyContactPhone">（{{ detail.emergencyContactPhone }}）</span>
          </el-descriptions-item>
          <el-descriptions-item label="账号状态">
            <el-tag :type="detail.enabled ? 'success' : 'info'" effect="light">
              {{ detail.enabled ? '正常' : '已停用' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="注册时间">{{ fmt(detail.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="最近登录">{{ fmt(detail.lastLoginAt) }}</el-descriptions-item>
        </el-descriptions>

        <div class="section-title">
          报备记录
          <span class="count">共 {{ detail.filingTotal }} 条</span>
        </div>
        <el-table :data="detail.filings || []" border stripe size="small" max-height="420">
          <el-table-column prop="receiptNo" label="回执号" width="140">
            <template #default="{ row }">{{ row.receiptNo || '—' }}</template>
          </el-table-column>
          <el-table-column label="路线" min-width="150">
            <template #default="{ row }">{{ row.routeName || '自定义路线' }}</template>
          </el-table-column>
          <el-table-column label="计划时段" min-width="200">
            <template #default="{ row }">
              {{ fmt(row.planStartAt) }} → {{ fmt(row.planEndAt) }}
            </template>
          </el-table-column>
          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              <el-tag :type="statusTag[row.status] || 'info'" effect="light">
                {{ statusText[row.status] || row.status }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openFiling(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>
      </template>
      <el-empty v-else description="没有用户信息" />
    </div>
  </el-drawer>
</template>

<style scoped>
.section-title {
  margin: 20px 0 10px;
  font-weight: 600;
  font-size: 14px;
  color: #303133;
  display: flex;
  align-items: center;
  gap: 8px;
}
.count {
  font-weight: 400;
  color: #909399;
}
</style>