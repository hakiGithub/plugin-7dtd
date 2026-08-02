import { createRouter, createWebHashHistory, createWebHistory, type RouteRecordRaw } from 'vue-router';
import { detectMode } from '@/utils/runtime';

/**
 * 路由 path 必须与宿主 buildDefaultMenus 生成的菜单 path 严格对齐 (gotchas.md §2 / PLUGIN_DEV_GUIDE §11.1)。
 * features 三项全开 → 固定菜单 + 以下 feature 菜单:
 *   固定: 仪表盘 / 系统监控 / 服务器信息 / 服务器配置 / 重启管理 / 备份还原 / 日志
 *   /rcon              (features.rcon=true)
 *   /maps              (features.mapManagement=true, requireInstance=true)
 *   /map-center        (features.mapManagement=true, requireInstance=false)
 *   /player-stats      (features.playerManagement=true)
 *
 * 注: 实际 path 以主应用 buildDefaultMenus() 输出为准,接入后若有差异请校准。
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
  // ---- features 菜单 (§11.1) ----
  {
    path: '/rcon',
    name: 'rcon',
    component: () => import('@/views/RconView.vue'),
    meta: { title: 'RCON 控制台', requireInstance: true },
  },
  {
    path: '/maps',
    name: 'maps',
    component: () => import('@/views/MapsView.vue'),
    meta: { title: '地图管理', requireInstance: true },
  },
  {
    path: '/map-center',
    name: 'map-center',
    component: () => import('@/views/MapCenterView.vue'),
    meta: { title: '地图中心', requireInstance: false },
  },
  {
    path: '/player-stats',
    name: 'player-stats',
    component: () => import('@/views/PlayerStatsView.vue'),
    meta: { title: '玩家统计', requireInstance: true },
  },
  // 根路径重定向到仪表盘 (用命名路由, 避免 standalone base=/ui/ 下绝对路径重定向丢失前缀)
  { path: '/', redirect: { name: 'dashboard' } },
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
