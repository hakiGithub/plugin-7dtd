<template>
  <div class="console-page">
    <el-alert v-if="!instanceId" type="warning" :closable="false"
      title="未选择实例（dev 模式可用 ?instanceId=1 指定）" show-icon style="margin-bottom: 12px" />

    <el-card shadow="never" class="console-card">
      <template #header>
        <div class="card-header">
          <span>Web 控制台</span>
          <div class="quick-commands">
            <el-button v-for="cmd in quickCommands" :key="cmd" size="small" @click="command = cmd">
              {{ cmd }}
            </el-button>
          </div>
        </div>
      </template>

      <div ref="outputRef" class="console-output">
        <div v-for="(entry, i) in history" :key="i" class="console-line">
          <span class="console-time">{{ formatTs(entry.timestamp) }}</span>
          <span class="console-cmd">&gt; {{ entry.command }}</span>
          <pre class="console-text">{{ entry.output }}</pre>
        </div>
        <el-empty v-if="history.length === 0" description="暂无命令记录" :image-size="60" />
      </div>

      <div class="console-input">
        <el-input v-model="command" placeholder="输入游戏控制台命令，如 gettime / listplayers"
          @keyup.enter="send" :disabled="!instanceId" clearable>
          <template #append>
            <el-button type="primary" @click="send" :loading="sending" :disabled="!instanceId">执行</el-button>
          </template>
        </el-input>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { executeConsole, getConsoleHistory } from '@/api'
import { useInstanceId, usePolling, formatTime } from '@/composables/useInstance'

const instanceId = useInstanceId()
const history = ref<Array<{ timestamp: number; command: string; output: string; error: boolean }>>([])
const command = ref('')
const sending = ref(false)
const outputRef = ref<HTMLElement | null>(null)

const quickCommands = ['gettime', 'listplayers', 'ban list', 'version', 'help']

function formatTs(ts: number): string {
  return formatTime(ts).split(' ').pop() ?? ''
}

async function refresh(): Promise<void> {
  if (!instanceId.value) return
  try {
    history.value = await getConsoleHistory(instanceId.value, 50)
    await nextTick()
    outputRef.value?.scrollTo({ top: 0 })
  } catch {
    /* 轮询失败静默 */
  }
}

async function send(): Promise<void> {
  if (!instanceId.value || !command.value.trim()) return
  sending.value = true
  try {
    await executeConsole(instanceId.value, command.value.trim())
    command.value = ''
    await refresh()
  } catch (e: any) {
    ElMessage.error(`执行失败: ${e.message}`)
  } finally {
    sending.value = false
  }
}

usePolling(refresh, 3000)
</script>

<style scoped>
.console-page { padding: 4px; height: 100%; display: flex; flex-direction: column; }
.console-card { flex: 1; display: flex; flex-direction: column; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.quick-commands { display: flex; gap: 6px; }
.console-output {
  flex: 1;
  min-height: 320px;
  max-height: 55vh;
  overflow-y: auto;
  background: var(--el-fill-color-darker);
  border-radius: 6px;
  padding: 10px;
  font-family: Consolas, Monaco, monospace;
}
.console-line { margin-bottom: 8px; }
.console-time { color: var(--el-text-color-secondary); font-size: 12px; margin-right: 8px; }
.console-cmd { color: var(--el-color-primary); font-weight: 600; }
.console-text {
  margin: 4px 0 0 0;
  white-space: pre-wrap;
  word-break: break-all;
  color: var(--el-text-color-regular);
  font-size: 12px;
}
.console-input { margin-top: 10px; }
</style>
