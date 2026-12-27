# 005 首版范围分层

以 CSMM 功能集为基准移植，按价值分层交付：

- **P0（第一批）**：仪表盘（状态/FPS/在线数/血月）、Web 控制台、玩家管理（在线+坐标、档案、封禁/踢出/白名单）、日志查看、事件系统（modlet 上报+入库+查询）、modlet 管理（事件系统的前置依赖，故随 P0）。
- **P1（第二批）**：定时任务（ScheduledTaskHandler 跑游戏命令）、自定义命令（模板变量+冷却）、玩家地图（iframe WebDashboard + 坐标标注）、经济（钱包+商店+Gimme，可按需瘦身）、serverconfig.xml 可视化管理、备份还原。
- **P2（按需）**：自定义 Hook（事件→命令自动化）、监控历史图表（在线人数/FPS 趋势）、highPingKick、国家封禁、工单、角色权限。

明确不做：Discord 全家桶（bot/聊天互通/通知，平台语境无 Discord）、GBL（外部服务依赖）、多用户 OAuth 与服务器生命周期管理（平台原生能力，不重做）。

## Consequences

- 旧插件独有功能（serverconfig.xml、modlet 管理、备份还原）全部保留进新实现（用户 2026-08-29 确认）。
- Discord/GBL「不做」为推荐值，最终确认后固化。
