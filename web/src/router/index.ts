import { createRouter, createWebHashHistory } from 'vue-router'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/Login.vue'),
      meta: { public: true, title: '登录' }
    },
    {
      path: '/',
      component: () => import('@/layout/AppLayout.vue'),
      redirect: '/filings',
      children: [
        {
          path: 'filings',
          name: 'filings',
          component: () => import('@/views/FilingList.vue'),
          meta: { title: '出行备案' }
        },
        {
          path: 'filings/:id',
          name: 'filing-detail',
          component: () => import('@/views/FilingDetail.vue'),
          meta: { title: '备案详情' }
        },
        {
          path: 'routes',
          name: 'routes',
          component: () => import('@/views/RouteList.vue'),
          meta: { title: '路线维护' }
        },
        {
          path: 'risk-points',
          name: 'risk-points',
          component: () => import('@/views/RiskPointList.vue'),
          meta: { title: '风险点位' }
        },
        {
          path: 'warnings',
          name: 'warnings',
          component: () => import('@/views/WarningPublish.vue'),
          meta: { title: '预警推送' }
        },
        {
          path: 'anomalies',
          name: 'anomalies',
          component: () => import('@/views/AnomalyList.vue'),
          meta: { title: '异常处置' }
        },
        {
          path: 'feedback',
          name: 'feedback',
          component: () => import('@/views/FeedbackReview.vue'),
          meta: { title: '反馈审核' }
        },
        {
          path: 'import',
          name: 'import',
          component: () => import('@/views/ImportData.vue'),
          meta: { title: '数据导入' }
        },
        {
          path: 'app-users',
          name: 'app-users',
          component: () => import('@/views/AppUserList.vue'),
          meta: { title: '用户人员管理' }
        },
        {
          path: 'users',
          name: 'users',
          component: () => import('@/views/UserManage.vue'),
          meta: { title: '管理员管理' }
        }
      ]
    }
  ]
})

router.beforeEach((to) => {
  const token = localStorage.getItem('hiking.admin.token')
  if (!to.meta.public && !token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.path === '/login' && token) {
    return { path: '/' }
  }
  return true
})

router.afterEach((to) => {
  const title = (to.meta.title as string) || ''
  document.title = title ? `${title} · 徒步报备后台` : '徒步报备后台'
})

export default router