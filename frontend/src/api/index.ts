import axios, { type AxiosInstance } from 'axios';
import { detectMode, getApiBase, getInitialProps } from '@/utils/runtime';

const apiBase = getApiBase();

const http: AxiosInstance = axios.create({
  baseURL: apiBase,
  timeout: 15000,
});

// 自动注入 token (wujie props 或 URL query)
http.interceptors.request.use((config) => {
  const { token } = getInitialProps();
  if (token) {
    config.headers = config.headers || {};
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export interface SdtdInfo {
  gameCode: string;
  gameName: string;
  version: string;
  description: string;
  basePackage: string;
  icon: string;
  frontendEntry: string;
}

export interface SdtdFeatures {
  rcon?: boolean;
  mapManagement?: boolean;
  playerManagement?: boolean;
  [key: string]: unknown;
}

export interface SdtdServerConfig {
  id?: string;
  name: string;
  status?: string;
  version?: number;
  spec?: {
    serverName?: string;
    serverPassword?: string;
    serverPort?: number;
    webDashboardEnabled?: boolean;
    maxPlayers?: number;
    gameWorld?: string;
    gameName?: string;
    gameMode?: string;
    difficulty?: number;
    dayNightLength?: number;
    zombiesRun?: number;
    enemySenseRange?: number;
    extra?: Record<string, unknown>;
  };
}

export const api = {
  mode: detectMode(),

  getInfo(): Promise<SdtdInfo> {
    return http.get('/info').then((r) => r.data);
  },

  getFeatures(): Promise<SdtdFeatures> {
    return http.get('/info/features').then((r) => r.data);
  },

  listServerConfigs(): Promise<SdtdServerConfig[]> {
    return http.get('/server-configs').then((r) => r.data);
  },

  getServerConfig(name: string): Promise<SdtdServerConfig> {
    return http.get(`/server-configs/${name}`).then((r) => r.data);
  },

  createServerConfig(body: { name: string; status?: string; spec?: SdtdServerConfig['spec'] }) {
    return http.post('/server-configs', body).then((r) => r.data);
  },

  updateServerConfig(
    name: string,
    body: { version?: number; status?: string; spec?: SdtdServerConfig['spec'] },
  ) {
    return http.put(`/server-configs/${name}`, body).then((r) => r.data);
  },

  deleteServerConfig(name: string) {
    return http.delete(`/server-configs/${name}`);
  },

  // ============= M1 服务器状态 =============
  getInstanceStatus(instanceId: number) {
    return http.get(`/instances/${instanceId}/status`).then((r) => r.data);
  },
  listPlayers(instanceId: number) {
    return http.get(`/instances/${instanceId}/players`).then((r) => r.data);
  },
  getBloodMoon(instanceId: number) {
    return http.get(`/instances/${instanceId}/blood-moon`).then((r) => r.data);
  },
  getInstanceLogs(instanceId: number, lines = 200) {
    return http.get(`/instances/${instanceId}/logs`, { params: { lines } }).then((r) => r.data);
  },

  // ============= M1 地图中心 =============
  getWebDashboard(instanceId: number) {
    return http.get(`/web-dashboard/instance/${instanceId}`).then((r) => r.data);
  },
  saveWebDashboard(instanceId: number, body: Record<string, unknown>) {
    return http.put(`/web-dashboard/instance/${instanceId}`, body).then((r) => r.data);
  },

  // ============= M2 RCON 透传 =============
  rconExecute(instanceId: number, command: string) {
    return http.post('/rcon/execute', { instanceId, command }).then((r) => r.data);
  },
  rconInfo(instanceId: number) {
    return http.post('/rcon/info', { instanceId }).then((r) => r.data);
  },

  // ============= M3 玩家管理 =============
  listPlayerProfiles() {
    return http.get('/players').then((r) => r.data);
  },
  getPlayerProfile(steamId: string) {
    return http.get(`/players/${steamId}`).then((r) => r.data);
  },
  upsertPlayerProfile(body: Record<string, unknown>) {
    return http.post('/players', body).then((r) => r.data);
  },
  addPlaytime(steamId: string, minutes: number) {
    return http.post(`/players/${steamId}/playtime`, { minutes }).then((r) => r.data);
  },
  listBans() {
    return http.get('/players/bans').then((r) => r.data);
  },
  createBan(body: Record<string, unknown>) {
    return http.post('/players/bans', body).then((r) => r.data);
  },
  deleteBan(name: string, unban = false, instanceId?: number) {
    return http.delete(`/players/bans/${name}`, { params: { unban, instanceId } });
  },
  banExecute(instanceId: number, target: string, minutes: number, reason: string) {
    return http.post('/players/bans/execute', { instanceId, target, minutes, reason }).then((r) => r.data);
  },
  listWhitelist() {
    return http.get('/players/whitelist').then((r) => r.data);
  },
  createWhitelist(body: Record<string, unknown>) {
    return http.post('/players/whitelist', body).then((r) => r.data);
  },
  deleteWhitelist(name: string, removeFromServer = false, instanceId?: number) {
    return http.delete(`/players/whitelist/${name}`, { params: { remove: removeFromServer, instanceId } });
  },
  whitelistExecute(instanceId: number, steamId: string) {
    return http.post('/players/whitelist/execute', { instanceId, steamId }).then((r) => r.data);
  },
  teleport(instanceId: number, playerName: string, x: number, y: number, z: number) {
    return http.post('/players/teleport', { instanceId, playerName, x, y, z }).then((r) => r.data);
  },
  queryChat(instanceId: number, params: Record<string, unknown> = {}) {
    return http.get('/events/chat', { params: { instanceId, ...params } }).then((r) => r.data);
  },
  queryJoinLeave(instanceId: number, params: Record<string, unknown> = {}) {
    return http.get('/events/join-leave', { params: { instanceId, ...params } }).then((r) => r.data);
  },
  queryKillDeath(instanceId: number, params: Record<string, unknown> = {}) {
    return http.get('/events/kill-death', { params: { instanceId, ...params } }).then((r) => r.data);
  },

  // ============= M4 指令 + 经济 =============
  listCommands() {
    return http.get('/commands').then((r) => r.data);
  },
  createCommand(body: Record<string, unknown>) {
    return http.post('/commands', body).then((r) => r.data);
  },
  updateCommand(name: string, body: Record<string, unknown>) {
    return http.put(`/commands/${name}`, body).then((r) => r.data);
  },
  deleteCommand(name: string) {
    return http.delete(`/commands/${name}`);
  },
  listWallets() {
    return http.get('/wallets').then((r) => r.data);
  },
  getWallet(steamId: string) {
    return http.get(`/wallets/${steamId}`).then((r) => r.data);
  },
  deposit(steamId: string, amount: number, playerName?: string) {
    return http.post(`/wallets/${steamId}/deposit`, { amount }, { params: { playerName } }).then((r) => r.data);
  },
  deduct(steamId: string, amount: number, playerName?: string) {
    return http.post(`/wallets/${steamId}/deduct`, { amount }, { params: { playerName } }).then((r) => r.data);
  },

  // ============= M5 计划任务 =============
  listScheduledTasks() {
    return http.get('/scheduled-tasks').then((r) => r.data);
  },
  createScheduledTask(body: Record<string, unknown>) {
    return http.post('/scheduled-tasks', body).then((r) => r.data);
  },
  updateScheduledTask(name: string, body: Record<string, unknown>) {
    return http.put(`/scheduled-tasks/${name}`, body).then((r) => r.data);
  },
  deleteScheduledTask(name: string) {
    return http.delete(`/scheduled-tasks/${name}`);
  },
  triggerScheduledTask(name: string) {
    return http.post(`/scheduled-tasks/${name}/trigger`).then((r) => r.data);
  },

  // ============= M7 modlet 管理 =============
  listModlets(instanceId: number) {
    return http.get('/mods', { params: { instanceId } }).then((r) => r.data);
  },
  listModletCatalog() {
    return http.get('/mods/catalog').then((r) => r.data);
  },
  uploadModlet(instanceId: number, file: File, modletName?: string) {
    const form = new FormData();
    form.append('file', file);
    if (modletName) form.append('modletName', modletName);
    return http.post('/mods/upload', form, {
      params: { instanceId },
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data);
  },
  installModlet(instanceId: number, catalogId: string) {
    return http.post('/mods/install', null, { params: { instanceId, catalogId } }).then((r) => r.data);
  },
  deleteModlet(instanceId: number, name: string) {
    return http.delete(`/mods/${name}`, { params: { instanceId } });
  },
  enableModlet(instanceId: number, name: string) {
    return http.post(`/mods/${name}/enable`, null, { params: { instanceId } }).then((r) => r.data);
  },
  disableModlet(instanceId: number, name: string) {
    return http.post(`/mods/${name}/disable`, null, { params: { instanceId } }).then((r) => r.data);
  },
  getModletInfo(instanceId: number, name: string) {
    return http.get(`/mods/${name}/info`, { params: { instanceId } }).then((r) => r.data);
  },
};
