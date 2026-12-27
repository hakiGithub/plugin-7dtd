# plugin-7dtd

GamePlatform 平台的 7 Days to Die（七日杀）插件：以 [CSMM](https://github.com/CatalysmsServerManager/7-days-to-die-server-manager) 功能集为基准的全新实现（2026-08 推倒重建，见 [docs/adr/0001](docs/adr/0001-independent-repo-rebuild.md)）。

设计决策见 [CONTEXT.md](CONTEXT.md)（术语表）与 [docs/adr/](docs/adr/)（0001–0005）。

## 功能（P0）

| 模块 | 说明 | 通信 |
|---|---|---|
| 仪表盘 | 运行状态 / FPS / 在线数 / 游戏内时间 / 血月 | 宿主 InstanceQueryService + 游戏 Web API（隧道） |
| 控制台 | 命令执行 + 历史回显（内存环形缓冲 200 条） | 宿主 executeCommand |
| 玩家管理 | 在线玩家（Web API 优先 / listplayers 回退）、踢出/封禁/解封、封禁与白名单记录（ExtensionClient） | 混合 |
| 日志 | 实例日志查看 | 宿主 getInstanceLogs |
| 事件记录 | 聊天/进出/击杀死亡，CSMM modlet HTTP 上报（ADR-0003） | modlet → 插件 ingest 端点 |
| Modlet 管理 | Mods/ 目录列表、目录/zip 安装、启停、删除 | 宿主 InstanceFileService |

P1/P2（定时任务、自定义命令、地图、经济、serverconfig.xml、备份等）见 ADR-0005 分层。

## 构建

前置：平台 SDK 安装到本地仓库（独立仓库构建规约，SDK 版本随平台仓库）：

```bash
mvn -f D:/program/ai/gpm-workspace/game_platform_manger/backend/pom.xml -N install
mvn -f D:/program/ai/gpm-workspace/game_platform_manger/backend/sdk/pom.xml install -DskipTests
```

本仓库构建（前端产物自动打入 jar 的 ui/）：

```bash
cd frontend && npm install && npm run build && cd ..
mvn -DskipTests package
# 产物: plugin-7dtd-core/target/plugin-7dtd-core-1.0.0-SNAPSHOT.jar
```

改过 pom 后必须 `clean package`；Windows 编码已由 compiler 插件显式 UTF-8 固定。

## 部署与热更新

```bash
# 平台仓库 scripts/ 下
PLUGIN_ID=plugin-sdtd JAR_NAME=plugin-7dtd-core-1.0.0-SNAPSHOT.jar \
  bash scripts/deploy-plugin.sh --skip-build --jar /path/to/plugin-7dtd-core-1.0.0-SNAPSHOT.jar
```

热部署保持 `purgeTasks=false`（保留任务/计划历史）；直接覆盖 jar 文件必须先 unload 再 load（Windows 文件锁）。

## 前端开发调试

```bash
cd frontend && npm run dev   # http://localhost:3101，/api 代理到主应用 8080
```

- dev 模式无实例上下文，用 `?instanceId=<id>` 指定；
- wujie 模式由主应用注入 instanceId/token（hash 路由）；
- 菜单声明（`SdtdExtension.getMenus()`）与路由表必须严格对齐，否则白屏。

## 事件系统前置条件

1. 游戏端 `EACEnabled=false`，安装 CSMM-Patrons 等 modlet（插件内「Modlet 管理」可一键安装）；
2. 游戏 `WebDashboardEnabled=true`（Web API 依赖），并在插件「仪表盘 → 连接配置」保存 Web 端口与 Token；
3. modlet 上报端点 `POST /api/plugin/sdtd/events/ingest` 不带平台 JWT——若主应用安全配置拦截，需在主应用 SecurityConfig 放行该路径（宿主侧操作）。

## 待真实服务器校准清单

- Web API 认证方式（Basic authName/authToken 的确切取值来源）与 `getstats` FPS 解析正则；
- RCON 命令格式与输出解析（`gettime`/`listplayers`/`ban add|remove|list`）随游戏版本漂移；
- modlet 上报字段名（当前沿用旧实现的推测契约，见 ADR-0003）；
- serverconfig.xml 相对路径（P1 接入时确认）。
