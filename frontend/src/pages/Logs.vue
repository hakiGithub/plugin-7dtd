<template>
  <div class="logs-page">
    <el-alert v-if="!instanceId" type="warning" :closable="false"
      title="未选择实例（dev 模式可用 ?instanceId=1 指定）" show-icon style="margin-bottom: 12px" />

    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>实例日志</span>
          <div class="toolbar">
            <el-select v-model="lines" size="small" style="width: 110px">
              <el-option v-for="n in [100, 200, 500, 1000, 2000]" :key="n" :label="`${n} 行`" :value="n" />
            </el-select>
            <el-switch v-model="autoRefresh" active-text="自动刷新" size="small" />
            <el-button size="small" @click="refresh">刷新</el-button>
          </div>
        </div>
      </template>

      <div ref="logRef" class="log-view">
        <div v-for="(line, i) in lines_ " :key="i" class="log-line">{{ line }}</div>
        <el-empty v-if="lines_.length === 0" description="暂无日志" :image-size="60" />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, nextTick } from 'vue'
import { getLogs } from '@/api'
import { useInstanceId, usePolling } from '@/composables/useInstance'

const instanceId = useInstanceId()
const logContent = ref<string[]>([])
const lines = ref(200)
const autoRefresh = ref(true)
const logRef = ref<HTMLElement | null>(null)

const lines_ = computed(() => logContent.value)

async function refresh(): Promise<void> {
  if (!instanceId.value) return
  try {
    const result = await getLogs(instanceId.value, lines.value)
    logContent.value = result.content ?? []
    await nextTick()
    logRef.value?.scrollTo({ top: logRef.value.scrollHeight })
  } catch {
    /* 轮询失败静默 */
  }
}

watch([instanceId, lines], () => void refresh())
usePolling(refresh, 2000, autoRefresh)
</script>

<style scoped>
.logs-page { padding: 4px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.toolbar { display: flex; gap: 10px; align-items: center; }
.log-view {
  height: 60vh;
  overflow-y: auto;
  background: var(--el-fill-color-darker);
  border-radius: 6px;
  padding: 10px;
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
}
.log-line { white-space: pre-wrap; word-break: break-all; line-height: 1.6; }
</style>
