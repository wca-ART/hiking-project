<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createAdmin, deleteAdmin, listAdmins } from '@/api/users'
import { useUserStore } from '@/store/user'
import type { AdminUserVO } from '@/types/api'

const userStore = useUserStore()
const loading = ref(false)
const list = ref<AdminUserVO[]>([])
const forbidden = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)

const form = reactive({
  username: '',
  password: '',
  realName: '',
  nickname: ''
})

/** 当前登录人是否为初始管理员（超管）：只有超管能看列表、增删副管理员 */
const isSuper = computed(() => {
  const me = list.value.find((a) => a.userId === userStore.userId)
  return me?.superAdmin === true
})

async function load() {
  loading.value = true
  forbidden.value = false
  try {
    list.value = await listAdmins()
  } catch {
    // 副管理员调用会被后端 403 拦住
    forbidden.value = true
    list.value = []
  } finally {
    loading.value = false
  }
}

function open() {
  form.username = ''
  form.password = ''
  form.realName = ''
  form.nickname = ''
  dialogVisible.value = true
}

async function submit() {
  if (form.username.trim().length === 0 || form.password.length < 8) {
    ElMessage.warning('账号必填，密码至少 8 位')
    return
  }
  submitting.value = true
  try {
    await createAdmin({
      username: form.username.trim(),
      password: form.password,
      realName: form.realName || undefined,
      nickname: form.nickname || undefined
    })
    ElMessage.success('管理员已创建')
    dialogVisible.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

/** 撤除副管理员（仅超管可用） */
async function remove(row: AdminUserVO) {
  try {
    await ElMessageBox.confirm(
      `确定撤除管理员「${row.username}」吗？撤除后该账号将无法登录管理端。`,
      '撤除副管理员',
      { type: 'warning', confirmButtonText: '撤除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  const result = await deleteAdmin(row.userId)
  ElMessage.success(
    result === 'DISABLED' ? '该管理员有历史预警/审核记录，已改为停用（不可登录）' : '管理员已撤除'
  )
  await load()
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <div class="toolbar">
      <h4 style="margin: 0">管理员管理</h4>
      <span class="spacer" />
      <el-button v-if="isSuper" type="primary" @click="open">新增管理员</el-button>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-alert
      v-if="forbidden"
      title="只有初始管理员（超管）可以查看和维护管理员账号，当前账号无权访问。"
      type="error"
      :closable="false"
      style="margin-bottom: 12px"
    />
    <el-alert
      v-else
      title="超管可查看副管理员的完整手机号、身份证号与紧急联系人电话，并可撤除副管理员；副管理员无法查看这些信息。App 注册的出行者账号请到「用户人员管理」查看。"
      type="info"
      :closable="false"
      style="margin-bottom: 12px"
    />

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column prop="userId" label="ID" width="70" />
      <el-table-column prop="username" label="账号" width="150" />
      <el-table-column prop="realName" label="姓名" width="110" />
      <el-table-column prop="nickname" label="昵称" width="110" />
      <el-table-column label="手机号" width="140">
        <template #default="{ row }">
          {{ row.phone || row.phoneMasked || '-' }}
        </template>
      </el-table-column>
      <el-table-column label="身份证号" width="190">
        <template #default="{ row }">
          {{ row.idCard || row.idCardMasked || '-' }}
        </template>
      </el-table-column>
      <el-table-column label="紧急联系人" width="160">
        <template #default="{ row }">
          <template v-if="row.emergencyContactName || row.emergencyContactPhoneFull">
            {{ row.emergencyContactName || '' }}
            {{ row.emergencyContactPhoneFull || row.emergencyContactPhone || '' }}
          </template>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="身份" width="90">
        <template #default="{ row }">
          <el-tag :type="row.superAdmin ? 'danger' : 'primary'" size="small">
            {{ row.superAdmin ? '超管' : '副管理员' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="isSuper && !row.superAdmin && row.userId !== userStore.userId"
            type="danger"
            link
            @click="remove(row)"
          >
            撤除
          </el-button>
          <span v-else>-</span>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" title="新增管理员" width="460px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="账号">
          <el-input v-model="form.username" placeholder="登录账号" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="至少 8 位" />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="form.realName" placeholder="可选" />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="form.nickname" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>