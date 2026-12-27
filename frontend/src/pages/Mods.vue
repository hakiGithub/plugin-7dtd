<template>
  <div class="mods-page">
    <el-alert v-if="!instanceId" type="warning" :closable="false"
      title="未选择实例（dev 模式可用 ?instanceId=1 指定）" show-icon style="margin-bottom: 12px" />
    <el-alert type="info" :closable="false" style="margin-bottom: 12px"
      title="modlet 需游戏端 EACEnabled=false；事件上报依赖 CSMM-Patrons modlet" />

    <el-card shadow="never" style="margin-bottom: 12px">
      <template #header>
        <div class="card-header">
          <span>已安装 Modlet（Mods/ 目录）</span>
          <div class="toolbar">
            <el-button size="small" type="primary" @click="catalogDialog = true">从目录安装</el-button>
            <el-upload :show-file-list="false" :before-upload="onUpload" accept=".zip">
              <el-button size="small">上传 zip 安装</el-button>
            </el-upload>
            <el-button size="small" @click="refresh">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="mods" size="small" stripe v-loading="loading">
        <el-table-column prop="dirName" label="目录" min-width="160" show-overflow-tooltip />
        <el-table-column prop="name" label="名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="version" label="版本" width="90" />
        <el-table-column prop="author" label="作者" width="120" show-overflow-tooltip />
        <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small">
              {{ row.enabled ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.enabled" size="small" @click="toggle(row, false)">停用</el-button>
            <el-button v-else size="small" type="success" @click="toggle(row, true)">启用</el-button>
            <el-button size="small" type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="catalogDialog" title="从目录安装" width="560px">
      <el-table :data="catalog" size="small" v-loading="loadingCatalog">
        <el-table-column prop="name" label="名称" min-width="150" />
        <el-table-column prop="version" label="版本" width="70" />
        <el-table-column prop="description" label="描述" min-width="220" show-overflow-tooltip />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button size="small" type="primary" :loading="installing === row.name"
              @click="install(row)">安装</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMods, getCatalog, installFromCatalog, installFromUpload,
  enableMod, disableMod, deleteMod,
  type InstalledModlet, type CatalogEntry
} from '@/api'
import { useInstanceId } from '@/composables/useInstance'

const instanceId = useInstanceId()
const mods = ref<InstalledModlet[]>([])
const catalog = ref<CatalogEntry[]>([])
const loading = ref(false)
const loadingCatalog = ref(false)
const catalogDialog = ref(false)
const installing = ref('')

async function refresh(): Promise<void> {
  if (!instanceId.value) return
  loading.value = true
  try {
    mods.value = (await getMods(instanceId.value)) ?? []
  } catch (e: any) {
    /* 静默，可能是实例未部署 */
  } finally {
    loading.value = false
  }
}

async function openCatalog(): Promise<void> {
  catalogDialog.value = true
  loadingCatalog.value = true
  try {
    catalog.value = (await getCatalog()) ?? []
  } catch (e: any) {
    ElMessage.error(`加载目录失败: ${e.message}`)
  } finally {
    loadingCatalog.value = false
  }
}

async function install(entry: CatalogEntry): Promise<void> {
  installing.value = entry.name
  try {
    await installFromCatalog(instanceId.value!, entry.name)
    ElMessage.success(`${entry.name} 安装完成`)
    await refresh()
  } catch (e: any) {
    ElMessage.error(`安装失败: ${e.message}`)
  } finally {
    installing.value = ''
  }
}

async function onUpload(file: File): Promise<boolean> {
  try {
    const result = await installFromUpload(instanceId.value!, file)
    ElMessage.success(`${result.name ?? result.dirName} 安装完成`)
    await refresh()
  } catch (e: any) {
    ElMessage.error(`上传安装失败: ${e.message}`)
  }
  return false
}

async function toggle(row: InstalledModlet, enabled: boolean): Promise<void> {
  try {
    if (enabled) await enableMod(instanceId.value!, row.dirName)
    else await disableMod(instanceId.value!, row.dirName)
    ElMessage.success(enabled ? '已启用（重启服务器后生效）' : '已停用（重启服务器后生效）')
    await refresh()
  } catch (e: any) {
    ElMessage.error(`操作失败: ${e.message}`)
  }
}

async function remove(row: InstalledModlet): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除 modlet「${row.name || row.dirName}」？该操作不可恢复。`, '删除', { type: 'error' })
    await deleteMod(instanceId.value!, row.dirName)
    ElMessage.success('已删除')
    await refresh()
  } catch (e: any) {
    if (e !== 'cancel' && e?.message) ElMessage.error(`删除失败: ${e.message}`)
  }
}

watch([instanceId, catalogDialog], () => {
  void refresh()
  if (catalogDialog.value && catalog.value.length === 0) void openCatalog()
}, { immediate: true })
</script>

<style scoped>
.mods-page { padding: 4px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.toolbar { display: flex; gap: 8px; align-items: center; }
</style>
