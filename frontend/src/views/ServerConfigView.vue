<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { api, type SdtdServerConfig } from '@/api';

const list = ref<SdtdServerConfig[]>([]);
const loading = ref(true);
const error = ref<string | null>(null);

async function refresh() {
  loading.value = true;
  error.value = null;
  try {
    list.value = await api.listServerConfigs();
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
  }
}

onMounted(refresh);
</script>

<template>
  <div>
    <div class="panel">
      <h2 class="panel-title">
        服务器配置 (serverconfig.xml)
        <button class="primary" style="float: right" @click="refresh">刷新</button>
      </h2>
      <p v-if="error" class="alert-error">⚠️ {{ error }}</p>
      <p v-if="loading">加载中...</p>
      <table v-else-if="list.length" class="data-table">
        <thead>
          <tr>
            <th>name</th><th>status</th><th>serverName</th><th>port</th><th>maxPlayers</th><th>version</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="cfg in list" :key="cfg.name">
            <td>{{ cfg.name }}</td>
            <td>{{ cfg.status }}</td>
            <td>{{ cfg.spec?.serverName }}</td>
            <td>{{ cfg.spec?.serverPort }}</td>
            <td>{{ cfg.spec?.maxPlayers }}</td>
            <td>{{ cfg.version }}</td>
          </tr>
        </tbody>
      </table>
      <p v-else class="muted">暂无服务器配置。接入实例后，可通过保存配置或从实例 serverconfig.xml 读取来创建。</p>
    </div>
  </div>
</template>

<style scoped>
.muted { color: var(--text-secondary); line-height: 1.7; }
.alert-error { color: #ffb4b4; }
</style>
