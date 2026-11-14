<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getAmapKey, getAmapSecurity, saveAmapKey } from '@/utils/amap'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'saved'): void
}>()

const key = ref('')
const security = ref('')

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      key.value = getAmapKey()
      security.value = getAmapSecurity()
    }
  }
)

function save() {
  if (!key.value.trim()) {
    ElMessage.warning('请填写 Web 端（JS API）Key')
    return
  }
  saveAmapKey(key.value, security.value)
  emit('saved')
  emit('update:modelValue', false)
  ElMessage.success('已保存，地图将重新加载')
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="配置高德地图 Key"
    width="560px"
    @update:model-value="(v: boolean) => emit('update:modelValue', v)"
  >
    <el-alert type="info" :closable="false" style="margin-bottom: 14px">
      <template #title>这里填的是「Web 端（JS API）」Key，不是安卓 Key</template>
      <div style="line-height: 1.7; font-size: 13px">
        1. 打开
        <a href="https://console.amap.com/dev/key/app" target="_blank">高德控制台 → 应用管理 → 添加 Key</a><br />
        2. 服务平台选 <b>Web端(JS API)</b>，提交后拿到 Key 与「安全密钥」<br />
        3. 两个都填到下面（安全密钥在 Key 详情里，缺了会报 INVALID_USER_SCODE）
      </div>
    </el-alert>
    <el-form label-width="92px">
      <el-form-item label="Key">
        <el-input v-model="key" placeholder="例如 8a1b2c3d4e5f..." clearable />
      </el-form-item>
      <el-form-item label="安全密钥">
        <el-input v-model="security" placeholder="Key 详情里的「安全密钥」，可留空" clearable />
      </el-form-item>
    </el-form>
    <div style="font-size: 12px; color: #909399; line-height: 1.7">
      安卓 App 用的是另一个 Key（Android 平台），填在高德控制台的 SHA1 + 包名里，与此处无关。
    </div>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>