# ADR-0006: M1 实时地图 — iframe 嵌入官方 WebDashboard

- **状态**: Accepted
- **日期**: 2026-08-02
- **关联**: ADR-0001

## 背景

7dtd 服务器自带 WebDashboard（在 `serverconfig.xml` 中通过 `WebDashboardEnabled=true` + `WebDashboardPort` + `WebDashboardPassword` 启用），提供实时地图、玩家位置、聊天等。CSMM 内嵌 iframe 或自己代理 WebDashboard。

## 决策

**前端 `/map-center` 页面 iframe 嵌入 7dtd 官方 WebDashboard URL。** plugin 后端仅提供 WebDashboard 配置的 CRUD（存 ExtensionClient `SdtdWebDashboardConfig`），不代理 HTTP 流量。

## 实现要点

- 前端 `/map-center` 路由（与宿主 `features.mapManagement=true` 生成的菜单 path 对齐）
- 前端从 `SdtdWebDashboardConfig` 读 URL，拼装 iframe `src`
- iframe 高度撑满主区域，宽高 100%
- 配置项：URL（如 `http://1.2.3.4:8080/`）、端口、密码（仅记录，iframe 用 URL 即可）

## 备选方案

1. **plugin 后端代理**: plugin 转发 WebDashboard 的 HTTP/WebSocket 流量，解决跨域 + 统一鉴权。但复杂度高（HTTP + WS 双协议转发）。
2. **不做地图**: M1 只做状态/玩家/血月。但用户期望移植 CSMM 完整 M1。

## 理由

- iframe 是零开发量方案，WebDashboard 自身已有完整 UI
- 用户需要在 `serverconfig.xml` 开启 `WebDashboardEnabled=true`（已在 SdtdServerConfig 字段中提供）
- 跨域问题由浏览器同源策略控制；若 WebDashboard 与主应用不同源，用户需自行配置 CORS 或反代

## 后果

- **依赖**: 用户需在 serverconfig 开启 WebDashboard 并知道访问 URL
- **跨域**: iframe 加载跨域页面时，主应用无法用 JS 操作 iframe 内容（但只是展示不需要操作，OK）
- **密码暴露**: WebDashboard 密码若嵌在 URL（如 `http://user:pass@host:port/`）会被前端可见。建议用户用反代加鉴权而非 URL 嵌密码
- **配置存储**: 用 ExtensionClient 存 `SdtdWebDashboardConfig`（每实例一份配置）
