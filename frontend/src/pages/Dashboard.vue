<template>
  <div class="dashboard">
    <el-alert v-if="!instanceId" type="warning" :closable="false"
      title="未选择实例（dev 模式可用 ?instanceId=1 指定）" show-icon style="margin-bottom: 12px" />

    <el-row :gutter="12">
      <el-col :span="6" v-for="card in cards" :key="card.label">
        <el-card shadow="never">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value" :class="card.danger ? 'danger' : ''">{{ card.value }}</div>
          <div class="stat-sub">{{ card.sub }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="12" style="margin-top: 12px">
      <el-col :span="12">
        <el-card shadow="never" header="血月状态">
          <div v-if="data.bloodMoon">
            <el-tag :type="data.bloodMoon.active ? 'danger' : 'success'" size="large">
              {{ data.bloodMoon.active ? '血月进行中' : `距血月还有 ${data.bloodMoon.daysUntil} 天` }}
            </el-tag>
            <div class="stat-sub" style="margin-top: 8px" v-if="data.gameTime">
              游戏内时间：第 {{ data.gameTime.day }} 天 {{ data.gameTime.hour }}:{{ String(data.gameTime.minute).padStart(2, '0') }}
            </div>
          </div>
          <el-empty v-else description="暂无数据" :image-size="60" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never" header="游戏连接配置（Web API）">
          <el-form label-width="90px" size="small">
            <el-form-item label="Web 端口">
              <el-input-number v-model="config.webPort" :min="1" :max="65535" />
            </el-form-item>
            <el-form-item label="认证用户">
              <el-input v-model="config.authName" placeholder="admin" />
            </el-form-item>
            <el-form-item label="认证 Token">
              <el-input v-model="config.authToken" type="password" show-password
                :placeholder="config.hasAuthToken ? '已保存（留空保持不变）' : 'WebDashboard Token'" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" size="small" :disabled="!instanceId" @click="saveConfig">保存</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { reactive, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getDashboard, getConnectionConfig, saveConnectionConfig } from '@/api'
import { useInstanceId, usePolling } from '@/composables/useInstance'

const instanceId = useInstanceId()
const data = reactive<Record<string, any>>({})
const config = reactive({ webPort: 8081, authName: '', authToken: '', hasAuthToken: false })

const cards = computed(() => [
  { label: '运行状态', value: data.runStatusDesc ?? (data.statusError ? '未知' : '-'), sub: data.instanceName ?? '', danger: false },
  { label: '在线玩家', value: data.onlinePlayers ?? '-', sub: data.onlinePlayersError ?? '', danger: false },
  { label: 'FPS', value: data.fps ?? (data.fpsError ? '不可用' : '-'), sub: data.fpsError ?? '', danger: (data.fps ?? 60) < 20 },
  {
    label: '游戏内时间',
    value: data.gameTime ? `Day ${data.gameTime.day} ${data.gameTime.hour}:${String(data.gameTime.minute).padStart(2, '0')}` : '-',
    sub: data.timeError ?? '',
    danger: false
  }
])

async function refresh(): Promise<void> {
  if (!instanceId.value) return
  try {
    Object.assign(data, await getDashboard(instanceId.value))
  } catch (e: any) {
    data.statusError = e.message
  }
}

async function loadConfig(): Promise<void> {
  if (!instanceId.value) return
  try {
    const cfg = await getConnectionConfig(instanceId.value)
    config.webPort = Number(cfg.webPort) || 8081
    config.authName = String(cfg.authName ?? '')
    config.hasAuthToken = Boolean(cfg.hasAuthToken)
  } catch {
    /* ignore */
  }
}

async function saveConfig(): Promise<void> {
  if (!instanceId.value) return
  try {
    await saveConnectionConfig(instanceId.value, {
      webPort: config.webPort,
      authName: config.authName,
      authToken: config.authToken || undefined
    })
    ElMessage.success('连接配置已保存')
    config.authToken = ''
    await loadConfig()
  } catch (e: any) {
    ElMessage.error(`保存失败: ${e.message}`)
  }
}

watch(instanceId, () => {
  void refresh()
  void loadConfig()
})
usePolling(refresh, 3000)
</script>

<style scoped>
.dashboard { padding: 4px; }
.stat-label { font-size: 13px; color: var(--el-text-color-secondary); }
.stat-value { font-size: 24px; font-weight: 600; margin: 6px 0 2px; }
.stat-value.danger { color: var(--el-color-danger); }
.stat-sub { font-size: 12px; color: var(--el-text-color-secondary); min-height: 16px; }
</style>
