<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { api, type SdtdInfo, type SdtdFeatures } from '@/api';

const info = ref<SdtdInfo | null>(null);
const features = ref<SdtdFeatures>({});
const loading = ref(true);

onMounted(async () => {
  try {
    const [i, f] = await Promise.all([api.getInfo(), api.getFeatures()]);
    info.value = i;
    features.value = f;
  } finally {
    loading.value = false;
  }
});
</script>

<template>
  <div class="dashboard">
    <div class="panel">
      <h2 class="panel-title">插件信息</h2>
      <div v-if="loading">加载中...</div>
      <table v-else class="data-table">
        <tbody>
          <tr><th>gameCode</th><td>{{ info?.gameCode }}</td></tr>
          <tr><th>gameName</th><td>{{ info?.gameName }}</td></tr>
          <tr><th>version</th><td>{{ info?.version }}</td></tr>
          <tr><th>description</th><td>{{ info?.description }}</td></tr>
          <tr><th>basePackage</th><td>{{ info?.basePackage }}</td></tr>
          <tr><th>frontendEntry</th><td>{{ info?.frontendEntry }}</td></tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <h2 class="panel-title">已启用功能 (features)</h2>
      <p class="muted" v-if="!Object.keys(features).length">
        当前未启用任何 feature。需要时在
        <code>SdtdExtension.getManifest()</code> 内放开对应行:
      </p>
      <ul class="feature-hints">
        <li><code>features.rcon=true</code> → RCON 控制台菜单</li>
        <li><code>features.mapManagement=true</code> → 地图管理 + 地图中心</li>
        <li><code>features.playerManagement=true</code> → 玩家统计</li>
      </ul>
      <table v-if="Object.keys(features).length" class="data-table">
        <thead><tr><th>feature</th><th>enabled</th></tr></thead>
        <tbody>
          <tr v-for="(v, k) in features" :key="k">
            <td>{{ k }}</td><td>{{ v }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<style scoped>
.muted { color: var(--text-secondary); }
.feature-hints { color: var(--text-secondary); font-size: 13px; line-height: 1.8; }
code { background: rgba(255,255,255,0.06); padding: 1px 6px; border-radius: 3px; }
</style>
