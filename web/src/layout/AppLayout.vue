<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const active = computed(() => route.path)

const menus = [
  { path: '/filings', title: '出行备案', icon: 'Document' },
  { path: '/routes', title: '路线维护', icon: 'Guide' },
  { path: '/risk-points', title: '风险点位', icon: 'Warning' },
  { path: '/warnings', title: '预警推送', icon: 'Bell' },
  { path: '/anomalies', title: '异常处置', icon: 'AlarmClock' },
  { path: '/feedback', title: '反馈审核', icon: 'ChatDotRound' },
  { path: '/import', title: '数据导入', icon: 'Upload' },
  { path: '/app-users', title: '用户人员管理', icon: 'Avatar' },
  { path: '/users', title: '管理员管理', icon: 'User' }
]

function logout() {
  user.logout()
  router.push('/login')
}
</script>

<template>
  <el-container style="height: 100%">
    <el-aside width="208px" style="background: #1f2d3d">
      <div class="brand">徒步报备 · 管理端</div>
      <el-menu
        :default-active="active"
        router
        background-color="#1f2d3d"
        text-color="#c0c4cc"
        active-text-color="#ffd04b"
      >
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <span>{{ m.title }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header
        style="background: #fff; display: flex; align-items: center; justify-content: flex-end; border-bottom: 1px solid #ebeef5"
      >
        <span style="margin-right: 16px; color: #606266">{{ user.username || '未登录' }}</span>
        <el-button link type="primary" @click="logout">退出</el-button>
      </el-header>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.brand {
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  padding: 18px 16px;
  letter-spacing: 1px;
}
</style>