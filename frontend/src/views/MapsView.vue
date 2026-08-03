<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { api } from '@/api';
import { getInitialProps } from '@/utils/runtime';

const props = getInitialProps();
const instanceId = ref<number | undefined>(props.instanceId);
const tab = ref<'installed' | 'catalog'>('installed');
const modlets = ref<Record<string, unknown>[]>([]);
const catalog = ref<Record<string, unknown>[]>([]);
const loading = ref(false);
const error = ref('');
const infoText = ref('');

const fileInput = ref<HTMLInputElement | null>(null);
const modletName = ref('');
const catalogId = ref('');
const selectedFileName = ref('未选择任何文件');

function onFileChange(e: Event) {
  const f = (e.target as HTMLInputElement).files?.[0];
  selectedFileName.value = f ? f.name : '未选择任何文件';
}

function setError(e: unknown) {
  error.value = (e as Error).message || String(e);
}

async function loadInstalled() {
  if (!instanceId.value) return;
  loading.value = true;
  error.value = '';
  try {
    modlets.value = await api.listModlets(instanceId.value);
  } catch (e) {
    setError(e);
  } finally {
    loading.value = false;
  }
}

async function loadCatalog() {
  loading.value = true;
  try {
    catalog.value = await api.listModletCatalog();
  } catch (e) {
    setError(e);
  } finally {
    loading.value = false;
  }
}

async function upload() {
  if (!instanceId.value || !fileInput.value?.files?.length) {
    error.value = '请选择 zip 文件';
    return;
  }
  loading.value = true;
  error.value = '';
  try {
    await api.uploadModlet(instanceId.value, fileInput.value.files[0], modletName.value || undefined);
    modletName.value = '';
    if (fileInput.value) fileInput.value.value = '';
    await loadInstalled();
  } catch (e) {
    setError(e);
  } finally {
    loading.value = false;
  }
}

async function install() {
  if (!instanceId.value || !catalogId.value) return;
  loading.value = true;
  error.value = '';
  try {
    await api.installModlet(instanceId.value, catalogId.value);
    await loadInstalled();
  } catch (e) {
    setError(e);
  } finally {
    loading.value = false;
  }
}

async function toggle(name: string, enabled: boolean) {
  if (!instanceId.value) return;
  try {
    if (enabled) await api.disableModlet(instanceId.value, name);
    else await api.enableModlet(instanceId.value, name);
    await loadInstalled();
  } catch (e) {
    setError(e);
  }
}

async function remove(name: string) {
  if (!instanceId.value) return;
  if (!confirm(`确认删除 modlet "${name}"?`)) return;
  try {
    await api.deleteModlet(instanceId.value, name);
    await loadInstalled();
  } catch (e) {
    setError(e);
  }
}

async function showInfo(name: string) {
  if (!instanceId.value) return;
  try {
    const r = await api.getModletInfo(instanceId.value, name);
    infoText.value = JSON.stringify(r, null, 2);
  } catch (e) {
    setError(e);
  }
}

onMounted(() => {
  loadInstalled();
  loadCatalog();
});
</script>

<template>
  <div class="maps">
    <h2>地图管理 / Modlet 管理</h2>
    <div class="row">
      <label>实例 ID</label>
      <input v-model.number="instanceId" type="number" @change="loadInstalled" />
    </div>
    <div v-if="error" class="alert alert-error">{{ error }}</div>

    <div class="tabs">
      <button :class="{ active: tab === 'installed' }" @click="tab = 'installed'">已安装</button>
      <button :class="{ active: tab === 'catalog' }" @click="tab = 'catalog'">仓库清单</button>
    </div>

    <!-- 已安装 -->
    <div v-if="tab === 'installed'">
      <div class="toolbar">
        <label class="file-label">
          <input type="file" accept=".zip" ref="fileInput" @change="onFileChange" />
          <span class="file-btn">选择文件</span>
          <span class="file-name">{{ selectedFileName }}</span>
        </label>
        <input v-model="modletName" placeholder="modlet 名(可选,默认取文件名)" class="name" />
        <button @click="upload" :disabled="loading">上传并部署</button>
      </div>
      <table v-if="modlets.length">
        <thead>
          <tr><th>名称</th><th>状态</th><th>已装版本</th><th>仓库版本</th><th>操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="m in modlets" :key="(m.name as string)">
            <td>{{ m.name }}</td>
            <td>
              <span :class="m.enabled ? 'badge ok' : 'badge off'">
                {{ m.enabled ? '启用' : '禁用' }}
              </span>
            </td>
            <td>{{ m.installedVersion || '—' }}</td>
            <td>{{ m.catalogVersion || '—' }}</td>
            <td class="ops">
              <button class="mini" @click="toggle(m.name as string, m.enabled as boolean)">
                {{ m.enabled ? '禁用' : '启用' }}
              </button>
              <button class="mini" @click="showInfo(m.name as string)">信息</button>
              <button class="mini danger" @click="remove(m.name as string)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-else class="empty">暂无已安装 modlet。</p>
      <pre v-if="infoText" class="info">{{ infoText }}</pre>
    </div>

    <!-- 仓库清单 -->
    <div v-else>
      <div class="toolbar">
        <select v-model="catalogId">
          <option value="">选择仓库 modlet...</option>
          <option v-for="c in catalog" :key="(c.name as string)" :value="c.name">
            {{ c.name }} ({{ c.version }})
          </option>
        </select>
        <button @click="install" :disabled="loading || !catalogId">一键安装</button>
      </div>
      <table v-if="catalog.length">
        <thead><tr><th>名称</th><th>版本</th><th>作者</th><th>描述</th></tr></thead>
        <tbody>
          <tr v-for="c in catalog" :key="(c.name as string)">
            <td>{{ c.name }}</td>
            <td>{{ c.version }}</td>
            <td>{{ c.author }}</td>
            <td>{{ c.description }}</td>
          </tr>
        </tbody>
      </table>
      <p v-else class="empty">仓库清单为空（请维护 modlet-catalog.json）。</p>
    </div>
  </div>
</template>

<style scoped>
.maps { max-width: 1000px; }
.row { display: flex; gap: 8px; align-items: center; margin-bottom: 12px; }
.row label { width: 64px; color: #ccc; }
.row input { padding: 8px 10px; background: #1e1e1e; border: 1px solid #333; color: #eee; border-radius: 6px; }
.tabs button { margin-right: 6px; padding: 6px 14px; background: #222; color: #ccc; border: 1px solid #333; border-radius: 6px; cursor: pointer; }
.tabs button.active { background: #2d7d46; color: #fff; }
.toolbar { display: flex; gap: 8px; align-items: center; margin: 12px 0; flex-wrap: wrap; }
.toolbar .name { width: 220px; padding: 8px 10px; background: #1e1e1e; border: 1px solid #333; color: #eee; border-radius: 6px; }
.file-label { display: inline-flex; align-items: center; gap: 10px; cursor: pointer; }
.file-label input[type="file"] { position: absolute; opacity: 0; width: 0; height: 0; }
.file-btn { padding: 8px 14px; background: #2d7d46; color: #fff; border: none; border-radius: 6px; font-size: 14px; }
.file-name { color: #aaa; font-size: 13px; max-width: 220px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.toolbar select { padding: 8px 10px; background: #1e1e1e; border: 1px solid #333; color: #eee; border-radius: 6px; }
button { padding: 8px 14px; background: #2d7d46; color: #fff; border: none; border-radius: 6px; cursor: pointer; }
button:disabled { opacity: 0.5; }
table { width: 100%; border-collapse: collapse; margin-top: 8px; }
th, td { text-align: left; padding: 8px 10px; border-bottom: 1px solid #2a2a2a; font-size: 13px; }
th { color: #999; }
.badge { padding: 2px 8px; border-radius: 4px; font-size: 12px; }
.badge.ok { background: rgba(120,200,120,0.2); color: #aef0ae; }
.badge.off { background: rgba(200,120,120,0.2); color: #ffb4b4; }
.ops { display: flex; gap: 6px; }
.mini { padding: 4px 10px; font-size: 12px; }
.mini.danger { background: #7d2d2d; }
.empty { color: #777; padding: 24px; text-align: center; }
.info { background: #111; border: 1px solid #333; border-radius: 6px; padding: 12px; color: #aef0ae; white-space: pre-wrap; margin-top: 12px; }
.alert-error { background: #2a1a1a; border: 1px solid #6b2a2a; color: #ffb4b4; padding: 8px 12px; border-radius: 6px; margin-bottom: 12px; }
</style>
