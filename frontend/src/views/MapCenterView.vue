<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { api } from '@/api';
import { getInitialProps } from '@/utils/runtime';

const props = getInitialProps();
const instanceId = ref<number | undefined>(props.instanceId);
const config = ref<Record<string, unknown> | null>(null);
const dashboardUrl = ref('');
const enabled = ref(true);
const loading = ref(false);
const error = ref('');
const saved = ref(false);

async function load() {
  if (!instanceId.value) return;
  loading.value = true;
  error.value = '';
  try {
    const r = await api.getWebDashboard(instanceId.value);
    config.value = r;
    dashboardUrl.value = (r.spec?.dashboardUrl as string) || '';
    enabled.value = r.spec?.enabled !== false;
  } catch (e) {
    // 404 表示尚未配置,允许新建
    config.value = null;
    dashboardUrl.value = '';
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (!instanceId.value) {
    error.value = '请先指定实例 ID';
    return;
  }
  loading.value = true;
  error.value = '';
  saved.value = false;
  try {
    await api.saveWebDashboard(instanceId.value, {
      name: `web-dashboard-${instanceId.value}`,
      spec: { dashboardUrl: dashboardUrl.value, enabled },
    });
    saved.value = true;
    await load();
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
  }
}

onMounted(load);
</script>

<template>
  <div class="map-center">
    <h2>地图中心</h2>
    <p class="hint">
      在 serverconfig.xml 开启 <code>WebDashboardEnabled</code> 并设置端口/密码后，将 WebDashboard URL 填入下方，
      即可在此内嵌实时地图（iframe 方案，ADR-0006）。跨域受限时请于服务器侧放行。
    </p>

    <div class="row">
      <label>实例 ID</label>
      <input v-model.number="instanceId" type="number" @change="load" />
    </div>
    <div class="row">
      <label>Dashboard URL</label>
      <input v-model="dashboardUrl" placeholder="如 http://server:8082" />
    </div>
    <div class="row">
      <label>启用</label>
      <input type="checkbox" v-model="enabled" />
      <button @click="save" :disabled="loading">保存配置</button>
      <span v-if="saved" class="ok">已保存</span>
    </div>
    <div v-if="error" class="alert alert-error">{{ error }}</div>

    <div v-if="dashboardUrl" class="frame-wrap">
      <iframe :src="dashboardUrl" title="7dtd WebDashboard" frameborder="0"></iframe>
    </div>
    <div v-else class="empty">尚未配置 Dashboard URL，保存后将显示地图。</div>
  </div>
</template>

<style scoped>
.map-center { max-width: 1100px; }
.hint { color: #888; font-size: 13px; margin-bottom: 16px; }
.hint code { background: #222; padding: 1px 6px; border-radius: 4px; color: #aef0ae; }
.row { display: flex; gap: 8px; align-items: center; margin-bottom: 12px; }
.row label { width: 80px; color: #ccc; }
.row input[type=text], .row input:not([type=number]):not([type=checkbox]) {
  flex: 1; padding: 8px 10px; background: #1e1e1e; border: 1px solid #333; color: #eee; border-radius: 6px;
}
.row input[type=number] { width: 140px; padding: 8px 10px; background: #1e1e1e; border: 1px solid #333; color: #eee; border-radius: 6px; }
button { padding: 8px 16px; background: #2d7d46; color: #fff; border: none; border-radius: 6px; cursor: pointer; }
.ok { color: #aef0ae; }
.frame-wrap { margin-top: 16px; height: 70vh; border: 1px solid #333; border-radius: 8px; overflow: hidden; }
.frame-wrap iframe { width: 100%; height: 100%; border: 0; }
.empty { margin-top: 16px; color: #777; padding: 40px; text-align: center; border: 1px dashed #444; border-radius: 8px; }
.alert-error { background: #2a1a1a; border: 1px solid #6b2a2a; color: #ffb4b4; padding: 8px 12px; border-radius: 6px; margin-bottom: 12px; }
</style>
