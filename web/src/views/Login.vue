<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useUserStore } from '@/store/user'

/** 只记住账号，不记忆密码。 */
const LAST_USER_KEY = 'hiking.admin.lastUsername'

const router = useRouter()
const route = useRoute()
const user = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const passwordFocused = ref(false)
const capsLock = ref(false)

const form = reactive({
  username: localStorage.getItem(LAST_USER_KEY) || '',
  password: '',
  remember: Boolean(localStorage.getItem(LAST_USER_KEY))
})

const rules: FormRules = {
  username: [
    { required: true, message: '请输入管理员账号', trigger: 'blur' },
    { min: 3, max: 32, message: '账号长度为 3 ~ 32 个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度为 6 ~ 64 个字符', trigger: 'blur' }
  ]
}

const currentYear = new Date().getFullYear()

/** 账号密码都不允许带首尾空格，避免复制粘贴带进来的不可见字符。 */
function normalize(value: string): string {
  return value.trim()
}

/** 登录成功后只允许回到站内路径，防止被 redirect 参数带去外站。 */
function safeRedirect(): string {
  const raw = route.query.redirect
  if (typeof raw !== 'string') {
    return '/'
  }
  if (!raw.startsWith('/') || raw.startsWith('//') || raw === '/login') {
    return '/'
  }
  return raw
}

/** 键盘事件冒泡到 form，顺便提示大写锁定，减少密码输错。 */
function detectCapsLock(event: KeyboardEvent) {
  if (typeof event.getModifierState === 'function') {
    capsLock.value = event.getModifierState('CapsLock')
  }
}

async function submit() {
  if (loading.value) {
    return
  }
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }

  const username = normalize(form.username)
  loading.value = true
  try {
    // 错误提示统一由 api/request.ts 的拦截器弹出
    await user.login(username, form.password)
    if (form.remember) {
      localStorage.setItem(LAST_USER_KEY, username)
    } else {
      localStorage.removeItem(LAST_USER_KEY)
    }
    ElMessage.success('登录成功')
    await router.replace(safeRedirect())
  } catch {
    // 忽略：拦截器已经提示过了，这里只负责恢复按钮状态
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-shell">
      <aside class="brand-panel">
        <svg class="brand-logo" viewBox="0 0 48 48" aria-hidden="true">
          <rect
            x="1"
            y="1"
            width="46"
            height="46"
            rx="13"
            fill="rgba(255, 255, 255, 0.12)"
            stroke="rgba(255, 255, 255, 0.38)"
            stroke-width="1.2"
          />
          <path d="M8 34.5 17.5 19l6.2 9.3 5.3-7.6L40 34.5z" fill="#ffffff" opacity="0.94" />
          <circle cx="33.5" cy="14" r="4" fill="#ffd04b" />
        </svg>

        <div class="brand-copy">
          <h1 class="brand-title">
            徒步报备
            <span>山地安全管理系统</span>
          </h1>
          <ul class="features">
            <li>在线报备与同行人确认</li>
            <li>轨迹回放与偏离判定</li>
            <li>超时 / 静止异常预警处置</li>
          </ul>
        </div>

        <p class="brand-foot">统一坐标系 WGS-84 · 管理端</p>

        <svg class="ridge" viewBox="0 0 600 180" preserveAspectRatio="none" aria-hidden="true">
          <path
            d="M0 180v-58l70-46 56 30 60-62 62 48 58-30 70 55 63-38 62 45 39-24v80z"
            fill="rgba(255, 255, 255, 0.07)"
          />
          <path
            d="M0 180v-32l80-30 60 22 70-40 65 30 70-22 75 34 60-18 60 20v46z"
            fill="rgba(255, 255, 255, 0.05)"
          />
        </svg>
      </aside>

      <section class="form-panel">
        <div class="mobile-brand"><span class="dot" aria-hidden="true" />徒步报备 · 管理端</div>

        <header class="form-head">
          <h2>管理员登录</h2>
          <p>请使用管理员账号进入后台</p>
        </header>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          @submit.prevent="submit"
          @keydown="detectCapsLock"
        >
          <el-form-item label="账号" prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入管理员账号"
              autocomplete="username"
              autofocus
              maxlength="32"
              clearable
            />
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              placeholder="请输入密码"
              autocomplete="current-password"
              maxlength="64"
              @focus="passwordFocused = true"
              @blur="passwordFocused = false"
            />
            <p v-if="passwordFocused && capsLock" class="caps-hint" role="status">
              大写锁定已开启，请注意密码大小写
            </p>
          </el-form-item>

          <div class="form-row">
            <el-checkbox v-model="form.remember">记住账号</el-checkbox>
          </div>

          <el-button
            class="submit-btn"
            type="primary"
            native-type="submit"
            :loading="loading"
            :disabled="loading"
          >
            登 录
          </el-button>
        </el-form>

        <p class="hint">
          默认管理员 <code>admin</code> / <code>Admin@123456</code>，首次登录后请及时修改密码。
        </p>

        <footer class="login-foot">© {{ currentYear }} 徒步报备 · 仅限授权管理员使用</footer>
      </section>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  box-sizing: border-box;
  min-height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px 20px;
  background:
    radial-gradient(1100px 620px at 8% -12%, #24496d 0%, transparent 62%),
    radial-gradient(900px 520px at 108% 112%, #453767 0%, transparent 58%),
    #0e1b2a;
}

.login-shell {
  width: min(940px, 100%);
  min-height: 560px;
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  background: #fff;
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 28px 70px rgba(2, 14, 27, 0.5);
}

/* ---------- 左侧品牌区 ---------- */

.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 20px;
  padding: 44px 40px 52px;
  color: #e8f1ff;
  background: linear-gradient(155deg, #1b3a5c 0%, #2b5a7d 55%, #493e72 100%);
  overflow: hidden;
}

.brand-logo {
  width: 52px;
  height: 52px;
  filter: drop-shadow(0 6px 14px rgba(0, 0, 0, 0.28));
}

.brand-title {
  margin: 0;
  font-size: 25px;
  font-weight: 600;
  letter-spacing: 0.5px;
  line-height: 1.35;
}

.brand-title span {
  display: block;
  margin-top: 6px;
  font-size: 15px;
  font-weight: 400;
  letter-spacing: 1px;
  color: #b9d2ec;
}

.features {
  list-style: none;
  margin: 22px 0 0;
  padding: 0;
  display: grid;
  gap: 11px;
  font-size: 13.5px;
  color: #cfe1f5;
}

.features li {
  display: flex;
  align-items: center;
  gap: 9px;
}

.features li::before {
  content: '✓';
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 17px;
  height: 17px;
  border-radius: 50%;
  font-size: 10px;
  font-weight: 700;
  color: #10304d;
  background: #86dbb2;
}

.brand-foot {
  position: relative;
  margin: 6px 0 0;
  font-size: 12px;
  letter-spacing: 0.5px;
  color: #9db7d3;
}

.ridge {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  width: 100%;
  height: 150px;
  pointer-events: none;
}

/* ---------- 右侧表单区 ---------- */

.form-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 44px 42px;
  background: #fff;
}

.form-head h2 {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 600;
  color: #1f2d3d;
}

.form-head p {
  margin: 0 0 26px;
  font-size: 13px;
  color: #8a93a0;
}

.form-panel :deep(.el-form-item__label) {
  font-weight: 500;
  color: #4b5563;
}

.form-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: -2px 0 18px;
}

.submit-btn {
  width: 100%;
  font-weight: 600;
  letter-spacing: 4px;
}

.caps-hint {
  width: 100%;
  margin: 2px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: #e6a23c;
}

.hint {
  margin: 18px 0 0;
  font-size: 12px;
  line-height: 1.8;
  color: #909399;
}

.hint code {
  padding: 1px 6px;
  border-radius: 4px;
  font-family: inherit;
  background: #f2f6fc;
  color: #5a6b7f;
}

.login-foot {
  margin-top: 22px;
  text-align: center;
  font-size: 12px;
  color: #c0c4cc;
}

.mobile-brand {
  display: none;
  align-items: center;
  gap: 8px;
  margin-bottom: 22px;
  font-size: 13px;
  font-weight: 600;
  color: #5a6b7f;
}

.mobile-brand .dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #409eff;
}

/* ---------- 窄屏 ---------- */

@media (max-width: 860px) {
  .login-shell {
    grid-template-columns: 1fr;
    min-height: 0;
  }

  .brand-panel {
    display: none;
  }

  .mobile-brand {
    display: flex;
  }

  .form-panel {
    padding: 32px 26px;
  }

  .login-page {
    padding: 20px 14px;
  }
}

@media (max-width: 420px) {
  .form-panel {
    padding: 26px 18px;
  }
}
</style>
