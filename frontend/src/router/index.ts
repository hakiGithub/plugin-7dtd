import { createRouter, createWebHashHistory, createWebHistory, RouteRecordRaw } from 'vue-router';
import { detectMode } from '@/utils/runtime';

/**
 * 路由 path 必须与宿主 buildDefaultMenus 生成的菜单 path 严格对齐 (gotchas.md §2)。
 * 当前 features 为空 → 仅启用宿主固定菜单 (gotchas.md §1):
 *   仪表盘 / 系统监控 / 服务器信息 / 服务器配置 / 重启管理 / 备份还原 / 日志
 *
 * TODO: 实际 path 以主应用 backend/core/.../PluginFrameworkServiceImpl.buildDefaultMenus() 为准,
 *       接入主应用后请校准下列 path 字符串,菜单不显示或点击白屏时优先核对。
 *
 * 后续开启 features 时新增:
 *   /rcon                    (features.rcon=true)
 *   /maps, /map-center       (features.mapManagement=true)
 *   /player-stats            (features.playerManagement=true)
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/dashboard',
    name: 'dashboard',
    component: () => import('@/views/DashboardView.vue'),
    meta: { title: '仪表盘', requireInstance: false },
  },
  {
    path: '/system-monitor',
    name: 'system-monitor',
    component: () => import('@/views/SystemMonitorView.vue'),
    meta: { title: '系统监控', requireInstance: true },
  },
  {
    path: '/server-info',
    name: 'server-info',
    component: () => import('@/views/ServerInfoView.vue'),
    meta: { title: '服务器信息', requireInstance: true },
  },
  {
    path: '/server-config',
    name: 'server-config',
    component: () => import('@/views/ServerConfigView.vue'),
    meta: { title: '服务器配置', requireInstance: true },
  },
  {
    path: '/restart',
    name: 'restart',
    component: () => import('@/views/RestartView.vue'),
    meta: { title: '重启管理', requireInstance: true },
  },
  {
    path: '/backup',
    name: 'backup',
    component: () => import('@/views/BackupView.vue'),
    meta: { title: '备份还原', requireInstance: true },
  },
  {
    path: '/logs',
    name: 'logs',
    component: () => import('@/views/LogsView.vue'),
    meta: { title: '日志', requireInstance: true },
  },
  // 根路径重定向到仪表盘
  { path: '/', redirect: '/dashboard' },
  // 404 兜底
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
  },
];

const mode = detectMode();
const history =
  mode === 'wujie'
    ? createWebHashHistory()
    : mode === 'dev'
      ? createWebHistory('/')
      : createWebHistory('/ui/');

const router = createRouter({ history, routes });

router.afterEach((to) => {
  const title = (to.meta?.title as string) || '七日杀';
  document.title = `${title} - 七日杀`;
});

export default router;
