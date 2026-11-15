<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'

const router = useRouter()
const route = useRoute()
const user = useUserStore()

const form = reactive({ username: 'admin', password: 'Admin@123456' })
const loading = ref(false)

async function submit() {
  // 防止连点导致重复提交
  if (loading.value) return
  if (!form.username || !form.password) {
    ElMessage.warning('请填写账号和密码')
    return
  }
  loading.value = true
  try {
    await user.login(form.username, form.password)
    ElMessage.success('登录成功')
    const redirect = (route.query.redirect as string) || '/'
    router.push(redirect)
  }  catch {
    // request.ts 若已统一弹错，这里兜底提示，避免用户无反馈
    ElMessage.error('登录失败，请检查账号和密码')
  }finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-wrap">
    <div class="login-card">
      <h2>徒步报备 · 管理端</h2>
      <p class="sub">山地户外活动安全管理后台</p>
      <el-form :model="form" label-position="top" >
        <el-form-item label="账号">
          <el-input v-model="form.username" placeholder="请输入管理员账号"@keyup.enter="submit" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" :loading="loading" style="width: 100%" @click="submit">
          登录
        </el-button>
      </el-form>
      <p class="hint">默认账号 admin / Admin@123456（首次登录后请改密）</p>
    </div>
  </div>
</template>

<style scoped>
.login-wrap {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #2b5876, #4e4376);
}
.login-card {
  width: 360px;
  background: #fff;
  border-radius: 10px;
  padding: 28px 28px 18px;
}
h2 {
  margin: 0 0 6px;
  font-size: 19px;
}
.sub {
  margin: 0 0 20px;
  color: #909399;
  font-size: 13px;
}
.hint {
  margin: 14px 0 0;
  font-size: 12px;
  color: #c0c4cc;
  text-align: center;
}
</style>
