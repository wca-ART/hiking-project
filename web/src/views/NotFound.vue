<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <div class="page-card not-found">
    <el-result icon="warning" title="404" sub-title="页面不存在，或者链接已经失效">
      <template #extra>
        <el-button type="primary" @click="router.replace('/filings')">回到出行备案</el-button>
      </template>
    </el-result>
  </div>
</template>

<style scoped>
.not-found {
  padding: 48px 16px;
}
</style>