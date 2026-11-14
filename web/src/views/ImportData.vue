<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { importRiskPoints, importRoute } from '@/api/import'
import { listRoutes } from '@/api/route'
import type { ImportResult, RouteVO } from '@/types/api'

const tab = ref<'risk' | 'route'>('risk')
const routes = ref<RouteVO[]>([])
const submitting = ref(false)
const result = ref<ImportResult | null>(null)

const riskForm = reactive({
  content: '',
  routeId: undefined as number | undefined,
  defaultType: 'ROCKFALL',
  defaultLevel: 'MEDIUM'
})

const routeForm = reactive({
  content: '',
  name: '',
  difficulty: 'MEDIUM',
  description: ''
})

const types = [
  { label: '落石', value: 'ROCKFALL' },
  { label: '滑坡', value: 'LANDSLIDE' },
  { label: '山洪', value: 'FLASH_FLOOD' },
  { label: '陡坡', value: 'STEEP' },
  { label: '野生动物', value: 'ANIMAL' },
  { label: '信号盲区', value: 'LOST_SIGNAL' },
  { label: '其他', value: 'OTHER' }
]

const geoJsonSample =
  '{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point",' +
  '"coordinates":[120.13,30.25]},"properties":{"name":"塌方","type":"LANDSLIDE","level":"HIGH"}}]}'

const gpxSample =
  '<?xml version="1.0"?><gpx version="1.1" creator="hiking"><trk><trkseg>' +
  '<trkpt lat="30.25" lon="120.13"></trkpt><trkpt lat="30.26" lon="120.14"></trkpt>' +
  '</trkseg></trk></gpx>'

function fillSample() {
  if (tab.value === 'risk') {
    riskForm.content = geoJsonSample
  } else {
    routeForm.content = gpxSample
  }
}

async function submitRisk() {
  if (riskForm.content.trim().length === 0) {
    ElMessage.warning('请粘贴 GeoJSON 或 GPX 内容')
    return
  }
  submitting.value = true
  try {
    result.value = await importRiskPoints({
      content: riskForm.content,
      routeId: riskForm.routeId,
      defaultType: riskForm.defaultType,
      defaultLevel: riskForm.defaultLevel
    })
    ElMessage.success(`导入完成：新增 ${result.value.created} 条`)
  } finally {
    submitting.value = false
  }
}

async function submitRoute() {
  if (routeForm.content.trim().length === 0 || routeForm.name.trim().length === 0) {
    ElMessage.warning('路线名称和轨迹内容都要填')
    return
  }
  submitting.value = true
  try {
    result.value = await importRoute({
      content: routeForm.content,
      name: routeForm.name,
      difficulty: routeForm.difficulty,
      description: routeForm.description
    })
    ElMessage.success(`导入完成：新增 ${result.value.created} 条`)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  routes.value = await listRoutes()
})
</script>

<template>
  <div class="page-card">
    <el-tabs v-model="tab">
      <el-tab-pane label="批量导入风险点" name="risk">
        <el-form :model="riskForm" label-width="100px">
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="所属路线">
                <el-select v-model="riskForm.routeId" placeholder="可不选" clearable style="width: 100%">
                  <el-option v-for="r in routes" :key="r.id" :label="r.name" :value="r.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="默认类型">
                <el-select v-model="riskForm.defaultType" style="width: 100%">
                  <el-option v-for="t in types" :key="t.value" :label="t.label" :value="t.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="默认等级">
                <el-radio-group v-model="riskForm.defaultLevel">
                  <el-radio-button value="LOW">低</el-radio-button>
                  <el-radio-button value="MEDIUM">中</el-radio-button>
                  <el-radio-button value="HIGH">高</el-radio-button>
                </el-radio-group>
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="内容">
            <el-input
              v-model="riskForm.content"
              type="textarea"
              :rows="10"
              placeholder="粘贴 GeoJSON（FeatureCollection / Feature / Point）或 GPX 的 wpt 列表"
            />
          </el-form-item>
          <el-form-item>
            <el-button @click="fillSample">填入示例</el-button>
            <el-button type="primary" :loading="submitting" @click="submitRisk">开始导入</el-button>
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="批量导入路线" name="route">
        <el-form :model="routeForm" label-width="100px">
          <el-row :gutter="16">
            <el-col :span="10">
              <el-form-item label="路线名称">
                <el-input v-model="routeForm.name" placeholder="例如：午潮山北坡线" />
              </el-form-item>
            </el-col>
            <el-col :span="10">
              <el-form-item label="难度">
                <el-select v-model="routeForm.difficulty" style="width: 100%">
                  <el-option label="轻松" value="EASY" />
                  <el-option label="中等" value="MEDIUM" />
                  <el-option label="困难" value="HARD" />
                  <el-option label="极难" value="EXTREME" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="描述">
            <el-input v-model="routeForm.description" placeholder="可选" />
          </el-form-item>
          <el-form-item label="内容">
            <el-input
              v-model="routeForm.content"
              type="textarea"
              :rows="10"
              placeholder="粘贴 GeoJSON LineString 或 GPX 的 trkpt 轨迹"
            />
          </el-form-item>
          <el-form-item>
            <el-button @click="fillSample">填入示例</el-button>
            <el-button type="primary" :loading="submitting" @click="submitRoute">开始导入</el-button>
          </el-form-item>
        </el-form>
      </el-tab-pane>
    </el-tabs>

    <div v-if="result" style="margin-top: 16px">
      <el-alert
        :title="`新增 ${result.created} 条，跳过 ${result.skipped} 条，失败 ${result.errors.length} 条`"
        :type="result.errors.length > 0 ? 'warning' : 'success'"
        :closable="false"
      />
      <el-table v-if="result.errors.length > 0" :data="result.errors" border size="small" style="margin-top: 12px">
        <el-table-column prop="index" label="第几条" width="100" />
        <el-table-column prop="message" label="原因" min-width="300" />
      </el-table>
    </div>
  </div>
</template>