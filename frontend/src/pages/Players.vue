<template>
  <div class="players-page">
    <el-alert v-if="!instanceId" type="warning" :closable="false"
      title="未选择实例（dev 模式可用 ?instanceId=1 指定）" show-icon style="margin-bottom: 12px" />

    <el-tabs v-model="activeTab">
      <!-- 在线玩家 -->
      <el-tab-pane label="在线玩家" name="online">
        <el-table :data="onlinePlayers" size="small" stripe v-loading="loadingOnline">
          <el-table-column v-for="col in playerColumns" :key="col" :prop="col" :label="col"
            min-width="110" show-overflow-tooltip />
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button size="small" type="warning" @click="onKick(row)">踢出</el-button>
              <el-button size="small" type="danger" @click="openBan(row)">封禁</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="source-tag">
          <el-tag size="small" type="info">数据源: {{ playersSource === 'webapi' ? 'Web API' : 'listplayers 解析' }}</el-tag>
        </div>
      </el-tab-pane>

      <!-- 封禁记录 -->
      <el-tab-pane label="封禁记录" name="bans">
        <el-table :data="bans" size="small" stripe v-loading="loadingBans">
          <el-table-column prop="spec.playerName" label="玩家" min-width="120" />
          <el-table-column prop="spec.steamId" label="SteamID" min-width="160" />
          <el-table-column prop="spec.reason" label="原因" min-width="140" show-overflow-tooltip />
          <el-table-column label="时长" width="90">
            <template #default="{ row }">{{ row.spec.minutes === 0 ? '永久' : row.spec.minutes + ' 分钟' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 'ACTIVE' ? 'danger' : 'info'" size="small">
                {{ row.status === 'ACTIVE' ? '生效中' : '已解封' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="封禁时间" width="160">
            <template #default="{ row }">{{ formatTime(row.spec.bannedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 'ACTIVE'" size="small" @click="onRevoke(row)">解封</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 白名单 -->
      <el-tab-pane label="白名单" name="whitelist">
        <div class="toolbar">
          <el-button type="primary" size="small" :disabled="!instanceId" @click="whitelistDialog = true">新增</el-button>
        </div>
        <el-table :data="whitelist" size="small" stripe v-loading="loadingWhitelist">
          <el-table-column prop="spec.playerName" label="玩家" min-width="120" />
          <el-table-column prop="spec.steamId" label="SteamID" min-width="160" />
          <el-table-column prop="spec.note" label="备注" min-width="140" show-overflow-tooltip />
          <el-table-column label="添加时间" width="160">
            <template #default="{ row }">{{ formatTime(row.spec.addedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button size="small" type="danger" @click="onRemoveWhitelist(row)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 封禁弹窗 -->
    <el-dialog v-model="banDialog" title="封禁玩家" width="420px">
      <el-form label-width="80px" size="small">
        <el-form-item label="SteamID">
          <el-input v-model="banForm.steamId" placeholder="17 位 SteamID" />
        </el-form-item>
        <el-form-item label="玩家名">
          <el-input v-model="banForm.playerName" />
        </el-form-item>
        <el-form-item label="时长(分)">
          <el-input-number v-model="banForm.minutes" :min="0" style="width: 100%" />
          <div class="form-tip">0 表示永久封禁</div>
        </el-form-item>
        <el-form-item label="原因">
          <el-input v-model="banForm.reason" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="banDialog = false">取消</el-button>
        <el-button type="danger" @click="confirmBan" :loading="banning">封禁</el-button>
      </template>
    </el-dialog>

    <!-- 白名单弹窗 -->
    <el-dialog v-model="whitelistDialog" title="新增白名单" width="420px">
      <el-form label-width="80px" size="small">
        <el-form-item label="SteamID">
          <el-input v-model="whitelistForm.steamId" placeholder="17 位 SteamID" />
        </el-form-item>
        <el-form-item label="玩家名">
          <el-input v-model="whitelistForm.playerName" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="whitelistForm.note" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="whitelistDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmWhitelist" :loading="addingWhitelist">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getPlayers, kickPlayer, banPlayer, getBans, revokeBan,
  getWhitelist, addWhitelist, removeWhitelist, type BanRecord, type WhitelistEntry
} from '@/api'
import { useInstanceId, usePolling, formatTime } from '@/composables/useInstance'

const instanceId = useInstanceId()
const activeTab = ref('online')

const onlinePlayers = ref<any[]>([])
const playersSource = ref('rcon')
const loadingOnline = ref(false)
const playerColumns = ref<string[]>(['name', 'steamid', 'level', 'health', 'position'])

const bans = ref<BanRecord[]>([])
const loadingBans = ref(false)

const whitelist = ref<WhitelistEntry[]>([])
const loadingWhitelist = ref(false)

const banDialog = ref(false)
const banning = ref(false)
const banForm = reactive({ steamId: '', playerName: '', minutes: 0, reason: '' })

const whitelistDialog = ref(false)
const addingWhitelist = ref(false)
const whitelistForm = reactive({ steamId: '', playerName: '', note: '' })

/** 在线玩家列：取所有条目中出现频率最高的字段（数据源不定，动态适配） */
function deriveColumns(rows: any[]): string[] {
  const counter = new Map<string, number>()
  for (const row of rows) {
    Object.keys(row ?? {}).forEach((k) => counter.set(k, (counter.get(k) ?? 0) + 1))
  }
  const preferred = ['name', 'steamid', 'level', 'health', 'position', 'ip']
  const sorted = [...counter.entries()].sort((a, b) => b[1] - a[1]).map(([k]) => k)
  return [...preferred.filter((k) => counter.has(k)), ...sorted.filter((k) => !preferred.includes(k))].slice(0, 7)
}

async function refreshOnline(): Promise<void> {
  if (!instanceId.value) return
  loadingOnline.value = true
  try {
    const result = await getPlayers(instanceId.value)
    onlinePlayers.value = result.players ?? []
    playersSource.value = result.source ?? 'rcon'
    playerColumns.value = deriveColumns(onlinePlayers.value)
  } catch {
    /* 轮询失败静默 */
  } finally {
    loadingOnline.value = false
  }
}

async function refreshBans(): Promise<void> {
  loadingBans.value = true
  try {
    bans.value = (await getBans(instanceId.value ?? undefined)) ?? []
  } catch {
    /* ignore */
  } finally {
    loadingBans.value = false
  }
}

async function refreshWhitelist(): Promise<void> {
  loadingWhitelist.value = true
  try {
    whitelist.value = (await getWhitelist(instanceId.value ?? undefined)) ?? []
  } catch {
    /* ignore */
  } finally {
    loadingWhitelist.value = false
  }
}

function rowField(row: any, ...keys: string[]): string {
  for (const k of keys) {
    if (row?.[k] !== undefined && row?.[k] !== null && row[k] !== '') return String(row[k])
  }
  return ''
}

function onKick(row: any): void {
  const name = rowField(row, 'name', 'playername', 'playerName')
  ElMessageBox.prompt('输入踢出原因（可空）', `踢出 ${name}`, { type: 'warning' })
    .then(({ value }) => kickPlayer(instanceId.value!, name, value || undefined))
    .then(() => ElMessage.success('已执行踢出命令'))
    .catch((e: any) => {
      if (e?.message && e !== 'cancel') ElMessage.error(`踢出失败: ${e.message}`)
    })
}

function openBan(row: any): void {
  banForm.steamId = rowField(row, 'steamid', 'steamId', 'playerId')
  banForm.playerName = rowField(row, 'name', 'playername', 'playerName')
  banForm.minutes = 0
  banForm.reason = ''
  banDialog.value = true
}

async function confirmBan(): Promise<void> {
  if (!banForm.steamId) {
    ElMessage.warning('SteamID 不能为空')
    return
  }
  banning.value = true
  try {
    await banPlayer(instanceId.value!, { ...banForm })
    ElMessage.success('封禁命令已执行并记录')
    banDialog.value = false
    await refreshBans()
  } catch (e: any) {
    ElMessage.error(`封禁失败: ${e.message}`)
  } finally {
    banning.value = false
  }
}

async function onRevoke(row: BanRecord): Promise<void> {
  try {
    await ElMessageBox.confirm('确认解封该玩家？', '解封', { type: 'warning' })
    await revokeBan(row.id)
    ElMessage.success('已解封')
    await refreshBans()
  } catch (e: any) {
    if (e !== 'cancel' && e?.message) ElMessage.error(`解封失败: ${e.message}`)
  }
}

async function confirmWhitelist(): Promise<void> {
  if (!whitelistForm.steamId) {
    ElMessage.warning('SteamID 不能为空')
    return
  }
  addingWhitelist.value = true
  try {
    await addWhitelist({ instanceId: instanceId.value!, ...whitelistForm })
    ElMessage.success('已加入白名单')
    whitelistDialog.value = false
    whitelistForm.steamId = ''
    whitelistForm.playerName = ''
    whitelistForm.note = ''
    await refreshWhitelist()
  } catch (e: any) {
    ElMessage.error(`添加失败: ${e.message}`)
  } finally {
    addingWhitelist.value = false
  }
}

async function onRemoveWhitelist(row: WhitelistEntry): Promise<void> {
  try {
    await ElMessageBox.confirm(`移除 ${row.spec.playerName || row.spec.steamId}？`, '移除', { type: 'warning' })
    await removeWhitelist(row.spec.instanceId, row.spec.steamId)
    ElMessage.success('已移除')
    await refreshWhitelist()
  } catch (e: any) {
    if (e !== 'cancel' && e?.message) ElMessage.error(`移除失败: ${e.message}`)
  }
}

watch([instanceId, activeTab], () => {
  if (activeTab.value === 'online') void refreshOnline()
  if (activeTab.value === 'bans') void refreshBans()
  if (activeTab.value === 'whitelist') void refreshWhitelist()
}, { immediate: true })

usePolling(() => {
  if (activeTab.value === 'online') return refreshOnline()
}, 5000)
</script>

<style scoped>
.players-page { padding: 4px; }
.toolbar { margin-bottom: 8px; }
.source-tag { margin-top: 8px; }
.form-tip { font-size: 12px; color: var(--el-text-color-secondary); }
</style>
