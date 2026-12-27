<template>
  <div class="events-page">
    <el-alert v-if="!instanceId" type="warning" :closable="false"
      title="未选择实例（dev 模式可用 ?instanceId=1 指定）" show-icon style="margin-bottom: 12px" />

    <el-alert type="info" :closable="false" style="margin-bottom: 12px"
      title="事件由游戏端 CSMM modlet 上报，请先在「Modlet 管理」安装并启用事件 modlet" />

    <el-tabs v-model="activeTab">
      <el-tab-pane label="聊天" name="chat">
        <el-table :data="chatEvents" size="small" stripe v-loading="loading">
          <el-table-column prop="spec.playerName" label="玩家" width="140" />
          <el-table-column prop="spec.channel" label="频道" width="100" />
          <el-table-column prop="spec.message" label="内容" min-width="300" show-overflow-tooltip />
          <el-table-column label="时间" width="160">
            <template #default="{ row }">{{ formatTime(row.spec.gameTimestamp) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="进出" name="joinleave">
        <el-table :data="joinLeaveEvents" size="small" stripe v-loading="loading">
          <el-table-column prop="spec.playerName" label="玩家" width="140" />
          <el-table-column label="类型" width="100">
            <template #default="{ row }">
              <el-tag :type="row.spec.eventType === 'JOIN' ? 'success' : 'info'" size="small">
                {{ row.spec.eventType }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="spec.reason" label="原因" min-width="200" show-overflow-tooltip />
          <el-table-column label="时间" width="160">
            <template #default="{ row }">{{ formatTime(row.spec.gameTimestamp) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="击杀/死亡" name="killdeath">
        <el-table :data="killDeathEvents" size="small" stripe v-loading="loading">
          <el-table-column prop="spec.killerName" label="击杀者" width="140" />
          <el-table-column prop="spec.victimName" label="受害者" width="140" />
          <el-table-column prop="spec.weapon" label="武器" width="140" show-overflow-tooltip />
          <el-table-column prop="spec.damageType" label="伤害类型" width="120" />
          <el-table-column label="时间" width="160">
            <template #default="{ row }">{{ formatTime(row.spec.gameTimestamp) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import {
  getChatEvents, getJoinLeaveEvents, getKillDeathEvents,
  type ChatEvent, type JoinLeaveEvent, type KillDeathEvent
} from '@/api'
import { useInstanceId, usePolling, formatTime } from '@/composables/useInstance'

const instanceId = useInstanceId()
const activeTab = ref('chat')
const loading = ref(false)

const chatEvents = ref<ChatEvent[]>([])
const joinLeaveEvents = ref<JoinLeaveEvent[]>([])
const killDeathEvents = ref<KillDeathEvent[]>([])

async function refresh(): Promise<void> {
  if (!instanceId.value) return
  loading.value = true
  try {
    if (activeTab.value === 'chat') chatEvents.value = await getChatEvents(instanceId.value)
    else if (activeTab.value === 'joinleave') joinLeaveEvents.value = await getJoinLeaveEvents(instanceId.value)
    else killDeathEvents.value = await getKillDeathEvents(instanceId.value)
  } catch {
    /* 轮询失败静默 */
  } finally {
    loading.value = false
  }
}

watch([instanceId, activeTab], () => void refresh(), { immediate: true })
usePolling(refresh, 5000)
</script>

<style scoped>
.events-page { padding: 4px; }
</style>
