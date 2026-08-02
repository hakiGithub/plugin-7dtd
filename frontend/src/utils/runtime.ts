/**
 * 前端运行时模式判定 - 详见 gotchas.md §3
 *
 * 三种模式:
 *   wujie      主应用微前端嵌入 (window.__POWERED_BY_WUJIE__ 或 props.mode==='wujie')
 *   dev        Vite 本地开发 (import.meta.env.DEV)
 *   standalone 独立 Spring Boot 应用运行 (/ui/ 路径)
 *
 * 路由 history 策略:
 *   wujie      -> createWebHashHistory()   (主应用 hash 路由)
 *   dev        -> createWebHistory('/')
 *   standalone -> createWebHistory('/ui/')
 */
export type FrontendMode = 'wujie' | 'dev' | 'standalone';

declare global {
  interface Window {
    __POWERED_BY_WUJIE__?: boolean;
    $wujie?: {
      props: Record<string, unknown>;
      bus: { $on: (e: string, cb: (...args: unknown[]) => void) => void; $emit: (e: string, ...args: unknown[]) => void };
    };
  }
}

export function detectMode(): FrontendMode {
  if (typeof window !== 'undefined') {
    if (window.__POWERED_BY_WUJIE__) return 'wujie';
    const props = window.$wujie?.props;
    if (props && (props as { mode?: string }).mode === 'wujie') return 'wujie';
  }
  if (import.meta.env.DEV) return 'dev';
  return 'standalone';
}

/**
 * 取主应用经 Wujie props 下发的初始数据。
 * dev / standalone 模式下从 URL query 或 localStorage 兜底。
 */
export function getInitialProps(): {
  instanceId?: number;
  token?: string;
  route?: string;
} {
  const mode = detectMode();
  if (mode === 'wujie' && window.$wujie?.props) {
    const p = window.$wujie.props as { instanceId?: number; token?: string; route?: string };
    return { instanceId: p.instanceId, token: p.token, route: p.route };
  }
  // dev / standalone: 从 URL query 兜底
  const url = new URL(window.location.href);
  return {
    instanceId: url.searchParams.get('instanceId')
      ? Number(url.searchParams.get('instanceId'))
      : undefined,
    token: url.searchParams.get('token') || undefined,
    route: url.searchParams.get('route') || undefined,
  };
}

/**
 * API base 路径:
 *   wujie/dev      -> /api/plugin/sdtd  (主应用代理)
 *   standalone     -> /api/plugin/sdtd  (standalone 子应用同样暴露该前缀)
 */
export function getApiBase(): string {
  return '/api/plugin/sdtd';
}

/**
 * 监听 Wujie bus 事件 - 非 wujie 模式下空操作。
 */
export function onWujieEvent(event: string, cb: (...args: unknown[]) => void): void {
  if (detectMode() === 'wujie' && window.$wujie?.bus) {
    window.$wujie.bus.$on(event, cb);
  }
}

export function emitWujieEvent(event: string, ...args: unknown[]): void {
  if (detectMode() === 'wujie' && window.$wujie?.bus) {
    window.$wujie.bus.$emit(event, ...args);
  }
}
