import { createRouter, createWebHistory, createWebHashHistory } from 'vue-router'
import type { RouteRecordRaw, Router } from 'vue-router'

/**
 * 路由表必须与后端 SdtdExtension.getMenus() 声明严格对齐（ADR-0001），
 * 否则点击菜单白屏。
 */
export const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: '/dashboard'
  },
  {
    path: '/dashboard',
    name: 'Dashboard',
    component: () => import('@/pages/Dashboard.vue'),
    meta: { title: '仪表盘', icon: 'Odometer' }
  },
  {
    path: '/console',
    name: 'Console',
    component: () => import('@/pages/Console.vue'),
    meta: { title: '控制台', icon: 'Monitor' }
  },
  {
    path: '/players',
    name: 'Players',
    component: () => import('@/pages/Players.vue'),
    meta: { title: '玩家管理', icon: 'User' }
  },
  {
    path: '/logs',
    name: 'Logs',
    component: () => import('@/pages/Logs.vue'),
    meta: { title: '日志', icon: 'Document' }
  },
  {
    path: '/events',
    name: 'Events',
    component: () => import('@/pages/Events.vue'),
    meta: { title: '事件记录', icon: 'Bell' }
  },
  {
    path: '/mods',
    name: 'Mods',
    component: () => import('@/pages/Mods.vue'),
    meta: { title: 'Modlet 管理', icon: 'Box' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/pages/NotFound.vue'),
    meta: { title: '页面不存在' }
  }
]

/**
 * 创建路由实例
 * @param props Wujie 传入的 props；可能包含 route 指定初始路由
 */
export function createPluginRouter(props: Record<string, any> = {}): Router {
  const isWujie = typeof window !== 'undefined' && Boolean(window.__POWERED_BY_WUJIE__)

  const history = isWujie
    ? createWebHashHistory()
    : createWebHistory('/')

  const router = createRouter({ history, routes })

  const initialRoute = props?.route
  if (initialRoute && initialRoute !== '/') {
    router.replace(initialRoute).catch(() => {
      // 忽略重复导航错误
    })
  }

  return router
}

export default createPluginRouter()
