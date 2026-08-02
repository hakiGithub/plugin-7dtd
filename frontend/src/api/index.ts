import axios, { AxiosInstance } from 'axios';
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
};
