/**
 * SDTD 插件 API：与后端 /api/plugin/sdtd 控制器一一对应
 */
import api from './request'

// ============ 信息 / 仪表盘 ============

export function getInfo() {
  return api.get<Record<string, any>>('/info')
}

export function getDashboard(instanceId: number) {
  return api.get<Record<string, any>>(`/instances/${instanceId}/dashboard`)
}

export function getBloodMoon(instanceId: number) {
  return api.get<Record<string, any>>(`/instances/${instanceId}/blood-moon`)
}

// ============ 控制台 / 日志 ============

export function executeConsole(instanceId: number, command: string) {
  return api.post<{ timestamp: number; command: string; output: string; error: boolean }>(
    `/instances/${instanceId}/console`,
    { command }
  )
}

export function getConsoleHistory(instanceId: number, limit = 50) {
  return api.get<
    Array<{ timestamp: number; command: string; output: string; error: boolean }>
  >(`/instances/${instanceId}/console/history`, { limit })
}

export function getLogs(instanceId: number, lines = 200) {
  return api.get<{ lines: number; content: string[] }>(
    `/instances/${instanceId}/logs`,
    { lines }
  )
}

// ============ 玩家管理 ============

export function getPlayers(instanceId: number) {
  return api.get<{ source: string; players: any[] }>(
    `/instances/${instanceId}/players`
  )
}

export function kickPlayer(instanceId: number, playerName: string, reason?: string) {
  const query = reason ? `?reason=${encodeURIComponent(reason)}` : ''
  return api.post<string>(
    `/instances/${instanceId}/players/${encodeURIComponent(playerName)}/kick${query}`,
    {}
  )
}

export function getConnectionConfig(instanceId: number) {
  return api.get<Record<string, any>>(`/instances/${instanceId}/connection-config`)
}

export function saveConnectionConfig(
  instanceId: number,
  data: { webPort?: number; authName?: string; authToken?: string; webDashboardUrl?: string }
) {
  return api.put<void>(`/instances/${instanceId}/connection-config`, data)
}

export interface BanRecord {
  id: string
  name: string
  status: string
  spec: {
    instanceId: number
    steamId: string
    playerName: string
    reason: string
    minutes: number
    bannedBy: string
    bannedAt: number
    unbannedAt: number
  }
}

export function banPlayer(instanceId: number, data: {
  steamId: string
  playerName?: string
  minutes?: number
  reason?: string
  bannedBy?: string
}) {
  return api.post<BanRecord>(`/instances/${instanceId}/bans`, data)
}

export function getBans(instanceId?: number) {
  return api.get<BanRecord[]>('/bans', { instanceId })
}

export function revokeBan(recordId: string) {
  return api.post<string>(`/bans/${recordId}/revoke`, {})
}

export interface WhitelistEntry {
  id: string
  name: string
  status: string
  spec: {
    instanceId: number
    steamId: string
    playerName: string
    note: string
    addedBy: string
    addedAt: number
  }
}

export function getWhitelist(instanceId?: number) {
  return api.get<WhitelistEntry[]>('/whitelist', { instanceId })
}

export function addWhitelist(data: {
  instanceId: number
  steamId: string
  playerName?: string
  note?: string
  addedBy?: string
}) {
  return api.post<WhitelistEntry>('/whitelist', data)
}

export function removeWhitelist(instanceId: number, steamId: string) {
  return api.delete<void>('/whitelist', { instanceId, steamId })
}

// ============ 事件 ============

export interface ChatEvent {
  id: string
  spec: {
    instanceId: number
    playerId: string
    playerName: string
    message: string
    channel: string
    gameTimestamp: number
  }
}

export interface JoinLeaveEvent {
  id: string
  spec: {
    instanceId: number
    playerId: string
    playerName: string
    eventType: string
    reason: string
    gameTimestamp: number
  }
}

export interface KillDeathEvent {
  id: string
  spec: {
    instanceId: number
    killerId: string
    killerName: string
    victimId: string
    victimName: string
    weapon: string
    damageType: string
    suicide: boolean
    gameTimestamp: number
  }
}

export function getChatEvents(instanceId: number, limit = 100) {
  return api.get<ChatEvent[]>('/events/chat', { instanceId, limit })
}

export function getJoinLeaveEvents(instanceId: number, eventType?: string, limit = 100) {
  return api.get<JoinLeaveEvent[]>('/events/join-leave', { instanceId, eventType, limit })
}

export function getKillDeathEvents(instanceId: number, limit = 100) {
  return api.get<KillDeathEvent[]>('/events/kill-death', { instanceId, limit })
}

// ============ Modlet 管理 ============

export interface InstalledModlet {
  dirName: string
  name: string
  version: string
  author: string
  description: string
  enabled: boolean
}

export interface CatalogEntry {
  name: string
  version: string
  description: string
  author: string
  downloadUrl: string
}

export function getMods(instanceId: number) {
  return api.get<InstalledModlet[]>(`/instances/${instanceId}/mods`)
}

export function getCatalog() {
  return api.get<CatalogEntry[]>('/mods/catalog')
}

export function installFromCatalog(instanceId: number, name: string) {
  return api.post<InstalledModlet>(`/instances/${instanceId}/mods/install-catalog`, { name })
}

export function installFromUpload(instanceId: number, file: File) {
  return api.upload<InstalledModlet>(`/instances/${instanceId}/mods/install-upload`, file)
}

export function enableMod(instanceId: number, dirName: string) {
  return api.post<void>(`/instances/${instanceId}/mods/${encodeURIComponent(dirName)}/enable`, {})
}

export function disableMod(instanceId: number, dirName: string) {
  return api.post<void>(`/instances/${instanceId}/mods/${encodeURIComponent(dirName)}/disable`, {})
}

export function deleteMod(instanceId: number, dirName: string) {
  return api.delete<void>(`/instances/${instanceId}/mods/${encodeURIComponent(dirName)}`)
}
