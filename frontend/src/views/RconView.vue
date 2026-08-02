<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { api } from '@/api';
import { getInitialProps } from '@/utils/runtime';

const props = getInitialProps();
const instanceId = ref<number | undefined>(props.instanceId);
const command = ref('');
const output = ref('');
const loading = ref(false);
const error = ref('');

async function execute() {
  if (!instanceId.value || !command.value.trim()) {
    error.value = '请填写实例 ID 与命令';
    return;
  }
  error.value = '';
  loading.value = true;
  output.value = '执行中...';
  try {
    const r = await api.rconExecute(instanceId.value, command.value.trim());
    output.value = JSON.stringify(r, null, 2);
  } catch (e) {
    error.value = (e as Error).message;
    output.value = '';
  } finally {
    loading.value = false;
  }
}

async function loadInfo() {
  if (!instanceId.value) return;
  loading.value = true;
  try {
    const r = await api.rconInfo(instanceId.value);
    output.value = JSON.stringify(r, null, 2);
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  if (instanceId.value) loadInfo();
});
</script>

<template>
  <div class="rcon">
    <h2>RCON 控制台</h2>
    <p class="hint">透传宿主 RCON 通道执行 7dtd 控制台命令（不分级、不审计，权限由主应用账户体系控制）。</p>
    <div class="row">
      <label>实例 ID</label>
      <input v-model.number="instanceId" type="number" placeholder="如 1001" />
      <button @click="loadInfo" :disabled="loading">连接信息</button>
    </div>
    <div class="row">
      <input
        v-model="command"
        placeholder="输入 RCON 命令, 如 listplayers / gettime / say hello"
        @keyup.enter="execute"
      />
      <button @click="execute" :disabled="loading || !command.trim()">执行</button>
    </div>
    <div v-if="error" class="alert alert-error">{{ error }}</div>
    <pre v-if="output" class="output">{{ output }}</pre>
  </div>
</template>

<style scoped>
.rcon { max-width: 880px; }
.hint { color: #888; font-size: 13px; margin-bottom: 16px; }
.row { display: flex; gap: 8px; margin-bottom: 12px; align-items: center; }
.row label { width: 64px; color: #ccc; }
.row input { flex: 1; padding: 8px 10px; background: #1e1e1e; border: 1px solid #333; color: #eee; border-radius: 6px; }
.row input[type=number] { flex: 0 0 140px; }
button { padding: 8px 16px; background: #2d7d46; color: #fff; border: none; border-radius: 6px; cursor: pointer; }
button:disabled { opacity: 0.5; cursor: not-allowed; }
.output { background: #111; border: 1px solid #333; border-radius: 6px; padding: 12px; color: #aef0ae; white-space: pre-wrap; min-height: 120px; }
.alert-error { background: #2a1a1a; border: 1px solid #6b2a2a; color: #ffb4b4; padding: 8px 12px; border-radius: 6px; margin-bottom: 12px; }
</style>
