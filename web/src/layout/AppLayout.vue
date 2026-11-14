<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  AlarmClock,
  ArrowDown,
  Bell,
  Document,
  Expand,
  Fold,
  MapLocation,
  Odometer,
  Warning
} from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const collapsed = ref(false)
let mql: MediaQueryList | null = null

const menus = [
  { path: '/dashboard', title: '总览', icon: Odometer },
  { path: '/filings', title: '出行备案', icon: Document },
  { path: '/routes', title: '路线维护', icon: MapLocation },
  { path: '/risk-points', title: '风险点位', icon: Warning },
  { path: '/warnings', title: '预警推送', icon: Bell },
  { path: '/anomalies', title: '异常处置', icon: AlarmClock }
]

// 详情页等子页面通过 meta.activeMenu 指定要高亮的菜单
const active = computed(() => (route.meta.activeMenu as string) || route.path)
const pageTitle = computed(() => (route.meta.title as string) || '管理端')
const avatarText = computed(() => (user.username || 'A').slice(0, 1).toUpperCase())

function syncNarrow(event: MediaQueryList | MediaQueryListEvent) {
  if (event.matches) {
    collapsed.value = true
  }
}

onMounted(() => {
  mql = window.matchMedia('(max-width: 992px)')
  syncNarrow(mql)
  mql.addEventListener('change', syncNarrow)
})

onBeforeUnmount(() => {
  mql?.removeEventListener('change', syncNarrow)
})

async function logout() {
  const confirmed = await ElMessageBox.confirm('确认退出当前账号？', '提示', { type: 'warning' })
    .then(() => true)
    .catch(() => false)
  if (!confirmed) {
    return
  }
  user.logout()
  router.push('/login')
}
</script>

<template>
  <el-container class="app-shell">
    <el-aside :width="collapsed ? '64px' : '224px'" class="app-sidebar">
      <div class="brand" :class="{ 'is-collapsed': collapsed }">
        <svg class="brand-mark" viewBox="0 0 48 48" aria-hidden="true">
          <rect
            x="1"
            y="1"
            width="46"
            height="46"
            rx="13"
            fill="rgba(255, 255, 255, 0.12)"
            stroke="rgba(255, 255, 255, 0.35)"
            stroke-width="1.2"
          />
          <path d="M8 34.5 17.5 19l6.2 9.3 5.3-7.6L40 34.5z" fill="#ffffff" opacity="0.94" />
          <circle cx="33.5" cy="14" r="4" fill="#ffd04b" />
        </svg>
        <div v-if="!collapsed" class="brand-text">
          <strong>徒步报备</strong>
          <span>山地安全管理</span>
        </div>
      </div>

      <el-menu
        :default-active="active"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        background-color="transparent"
        text-color="#b9c8da"
        active-text-color="#ffffff"
        class="side-menu"
      >
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <template #title>{{ m.title }}</template>
        </el-menu-item>
      </el-menu>

      <button
        type="button"
        class="collapse-toggle"
        :title="collapsed ? '展开菜单' : '收起菜单'"
        @click="collapsed = !collapsed"
      >
        <el-icon><Expand v-if="collapsed" /><Fold v-else /></el-icon>
      </button>
    </el-aside>

    <el-container class="app-body">
      <el-header class="app-header">
        <div class="header-left">
          <h1>{{ pageTitle }}</h1>
          <span class="header-sub">管理端</span>
        </div>

        <div class="header-right">
          <el-dropdown trigger="click">
            <span class="user-chip">
              <span class="avatar">{{ avatarText }}</span>
              <span class="user-name">{{ user.username || '未登录' }}</span>
              <el-icon class="caret"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>{{ user.role || 'ADMIN' }}</el-dropdown-item>
                <el-dropdown-item divided @click="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="app-main">
        <router-view v-slot="{ Component }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.app-shell {
  height: 100%;
}

.app-sidebar {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: linear-gradient(170deg, #0f2740 0%, #1b3a5c 55%, #254a70 100%);
  transition: width 0.22s ease;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 20px 16px 18px;
}

.brand.is-collapsed {
  justify-content: center;
  padding: 20px 0 18px;
}

.brand-mark {
  flex: 0 0 auto;
  width: 36px;
  height: 36px;
  filter: drop-shadow(0 4px 10px rgba(0, 0, 0, 0.3));
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
  color: #fff;
}

.brand-text strong {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.5px;
}

.brand-text span {
  margin-top: 3px;
  font-size: 11px;
  letter-spacing: 1px;
  color: #9db7d3;
}

.side-menu {
  flex: 1;
  padding: 4px 10px;
  overflow-y: auto;
  border-right: none;
}

.side-menu :deep(.el-menu-item) {
  height: 46px;
  margin: 4px 0;
  line-height: 46px;
  border-radius: 10px;
  color: #b9c8da;
}

.side-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
}

.side-menu :deep(.el-menu-item.is-active) {
  color: #fff;
  font-weight: 600;
  background: linear-gradient(90deg, rgba(86, 156, 240, 0.3), rgba(86, 156, 240, 0.06));
  box-shadow: inset 3px 0 0 #6fb1ff;
}

.collapse-toggle {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 42px;
  color: #9db7d3;
  font-size: 16px;
  cursor: pointer;
  background: rgba(255, 255, 255, 0.04);
  border: none;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
  transition: background 0.15s ease, color 0.15s ease;
}

.collapse-toggle:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.1);
}

.app-body {
  min-width: 0;
}

.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 60px;
  padding: 0 24px;
  background: #fff;
  border-bottom: 1px solid var(--border);
}

.header-left {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.header-left h1 {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  color: var(--text-1);
}

.header-sub {
  padding: 2px 8px;
  font-size: 11px;
  color: var(--text-3);
  background: #f2f5f9;
  border-radius: 20px;
}

.user-chip {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 6px 10px;
  cursor: pointer;
  border-radius: 10px;
  transition: background 0.15s ease;
  outline: none;
}

.user-chip:hover {
  background: #f5f7fb;
}

.avatar {
  display: grid;
  width: 30px;
  height: 30px;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #2b6cb0, #4e8fd0);
  border-radius: 50%;
  place-items: center;
}

.user-name {
  font-size: 13px;
  color: var(--text-2);
}

.caret {
  font-size: 12px;
  color: var(--text-3);
}

.app-main {
  padding: 20px 24px;
  overflow-y: auto;
  background: var(--app-bg);
}

@media (max-width: 768px) {
  .app-header {
    padding: 0 16px;
  }

  .app-main {
    padding: 16px;
  }
}
</style>