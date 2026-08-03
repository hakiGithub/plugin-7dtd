<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { RouterView } from 'vue-router';
import { api, type SdtdInfo } from '@/api';
import { detectMode, getInitialProps } from '@/utils/runtime';

const info = ref<SdtdInfo | null>(null);
const mode = detectMode();
const initialProps = getInitialProps();
const loadError = ref<string | null>(null);

/** 将后端返回的资源路径适配到当前部署 base,避免 standalone /ui/ 下 404
 *  - 绝对路径(/assets/x) → /ui/assets/x
 *  - 相对路径(assets/x) → /ui/assets/x
 *  - 外链/DataURI 原样返回 */
const base = (import.meta.env.BASE_URL || '/').replace(/\/$/, '');
function resolveAsset(url: string): string {
  if (!url) return url;
  if (/^(https?:|data:)/i.test(url)) return url;
  const norm = url.startsWith('/') ? url : `/${url}`;
  return `${base}${norm}`;
}

onMounted(async () => {
  try {
    info.value = await api.getInfo();
  } catch (e) {
    loadError.value = (e as Error).message || '加载插件信息失败';
  }
});
</script>

<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="app-title">
        <img v-if="info?.icon" :src="resolveAsset(info.icon)" :alt="info.gameName || 'icon'" class="app-icon" />
        <h1>{{ info?.gameName ?? '七日杀' }} 服务管理</h1>
        <span v-if="info?.version" class="version-tag">v{{ info.version }}</span>
        <span class="mode-tag">{{ mode }}</span>
      </div>
      <div v-if="initialProps.instanceId" class="instance-tag">
        实例 #{{ initialProps.instanceId }}
      </div>
    </header>

    <main class="app-main">
      <div v-if="loadError" class="alert alert-error">
        ⚠️ {{ loadError }}
        <span class="hint">请检查后端 /api/plugin/sdtd/info 是否可达</span>
      </div>
      <RouterView v-else />
    </main>
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 24px;
  background: var(--app-header-bg, #1a1a1a);
  color: #fff;
  border-bottom: 1px solid #333;
}
.app-title {
  display: flex;
  align-items: center;
  gap: 12px;
}
.app-icon {
  width: 32px;
  height: 32px;
  border-radius: 4px;
}
.app-title h1 {
  font-size: 18px;
  margin: 0;
  font-weight: 600;
}
.version-tag,
.mode-tag,
.instance-tag {
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
  background: rgba(255, 255, 255, 0.12);
}
.mode-tag {
  background: rgba(120, 200, 120, 0.25);
  color: #aef0ae;
}
.app-main {
  flex: 1;
  padding: 24px;
  overflow: auto;
}
.alert {
  padding: 12px 16px;
  border-radius: 6px;
  margin-bottom: 16px;
}
.alert-error {
  background: #2a1a1a;
  border: 1px solid #6b2a2a;
  color: #ffb4b4;
}
.hint {
  display: block;
  font-size: 12px;
  opacity: 0.7;
  margin-top: 4px;
}
</style>
