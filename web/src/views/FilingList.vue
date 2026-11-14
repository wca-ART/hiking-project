<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { approveFiling, listFilings, rejectFiling } from '@/api/filing'
import AmapKeyDialog from '@/components/AmapKeyDialog.vue'
import AmapLineEditor from '@/components/AmapLineEditor.vue'
import AppUserDrawer from '@/components/AppUserDrawer.vue'
import RouteLinePreview from '@/components/RouteLinePreview.vue'
import { hasAmapKey } from '@/utils/amap'
import type { FilingVO } from '@/types/api'

const router = useRouter()
const loading = ref(false)
const list = ref<FilingVO[]>([])
const total = ref(0)

const userDrawer = ref(false)
const activeUserId = ref<number | null>(null)

const lineDialog = ref(false)
const lineTitle = ref('')
const lineData = ref<number[][]>([])
const keyDialogVisible = ref(false)
const mapKeyRefresh = ref(0)
const hasKey = ref(hasAmapKey())

function onKeySaved() {
  hasKey.value = hasAmapKey()
  mapKeyRefresh.value++
}

function openUser(row: FilingVO) {
  activeUserId.value = row.userId
  userDrawer.value = true
}

/** 列表里直接看用户报备时自绘的预定路线 */
function previewLine(row: FilingVO) {
  lineData.value = row.customLine ?? []
  lineTitle.value = `备案 #${row.id} 预定路线${row.ownerRealName ? ' · ' + row.ownerRealName : ''}`
  lineDialog.value = true
}

/** 审核通过：待审核 → 已备案 */
async function approve(row: FilingVO) {
  await ElMessageBox.confirm(
    `确认通过备案 #${row.id}（${row.ownerRealName || row.username || row.userId}）？通过后生成回执并开始计时打卡。`,
    '审核通过',
    { type: 'warning' }
  )
  await approveFiling(row.id)
  ElMessage.success('已通过审核')
  await load()
}

/** 驳回：退回草稿，用户改完可重新提交 */
async function reject(row: FilingVO) {
  const { value } = await ElMessageBox.prompt('请填写驳回原因（会推送给用户）', '驳回备案', {
    inputPlaceholder: '例如：缺少同行人紧急联系人',
    inputValidator: (v: string) => (v && v.trim().length > 0 ? true : '驳回原因不能为空')
  })
  await rejectFiling(row.id, value)
  ElMessage.success('已驳回')
  await load()
}

const query = reactive({
  status: '',
  keyword: '',
  page: 1,
  size: 20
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
  loading.value = true
  try {
    const res = await listFilings({
      status: query.status || undefined,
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

function reset() {
  query.status = ''
  query.keyword = ''
  query.page = 1
  load()
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 160px" @change="query.page = 1; load()">
        <el-option v-for="(label, key) in statusText" :key="key" :label="label" :value="key" />
      </el-select>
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
      <el-table-column label="出行人" min-width="160">
        <template #default="{ row }">
          <span>{{ row.ownerRealName || row.username || row.userId }}</span>
          <el-button link type="primary" style="margin-left: 6px" @click="openUser(row)">查看</el-button>
        </template>
      </el-table-column>
      <el-table-column label="路线" min-width="190">
        <template #default="{ row }">
          <span v-if="row.routeName">{{ row.routeName }}</span>
          <el-button v-else-if="row.customLine?.length" link type="primary" @click="previewLine(row)">
            自定义路线（{{ row.customLine.length }} 点）
          </el-button>
          <span v-else>—</span>
        </template>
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
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/filings/${row.id}`)">详情</el-button>
          <template v-if="row.status === 'AUDITING'">
            <el-button link type="success" @click="approve(row)">通过</el-button>
            <el-button link type="warning" @click="reject(row)">驳回</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="lineDialog" :title="lineTitle" width="820px">
      <div style="margin-bottom: 8px">
        <el-button link type="primary" @click="keyDialogVisible = true">地图 Key 设置</el-button>
      </div>
      <AmapLineEditor
        v-if="hasKey"
        :key="mapKeyRefresh"
        :model-value="lineData"
        :height="440"
        readonly
        @need-key="keyDialogVisible = true"
      />
      <template v-else>
        <RouteLinePreview :line="lineData" color="#67c23a" />
        <div style="margin-top: 8px; font-size: 12px; color: #909399">
          以上只是无底图示意。配置高德「Web 端(JS API)」Key 后，这里会显示真实地图与路线。
          <el-button link type="primary" @click="keyDialogVisible = true">填写 Key</el-button>
        </div>
      </template>
    </el-dialog>

    <AmapKeyDialog v-model="keyDialogVisible" @saved="onKeySaved" />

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

    <AppUserDrawer v-model="userDrawer" :user-id="activeUserId" />
  </div>
</template>