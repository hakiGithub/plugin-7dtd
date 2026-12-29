# plugin-7dtd

《七日杀》（7 Days to Die）游戏服务器增强插件，为 [Game Platform Manager](https://github.com/hakiGithub/game_platform_manager) 提供仪表盘、控制台、玩家管理、日志、事件记录与 Modlet 管理能力。

功能集参考 [CSMM](https://github.com/CatalysmsServerManager/7-days-to-die-server-manager)（Catalysm's Server Manager）的实现范围，于 2026-08 独立重构（背景见 [docs/adr/0001](docs/adr/0001-independent-repo-rebuild.md)）。

## 基本信息

| 项 | 值 |
|---|---|
| `plugin.id` | **`plugin-sdtd`**（注意与目录名不同） |
| `gameCode` | `sdtd` |
| 插件版本 | `1.0.0`（Maven `artifactId` 为 `plugin-7dtd-core`） |
| 通信路线 | 游戏自带 HTTP Web API（经宿主网络通道访问）+ 宿主命令执行通道 + `InstanceFileService` |
| REST 前缀 | `/api/plugin/sdtd/` |
| 前端开发端口 | `3101` |

> **命名约定**：仓库目录与 Maven 模块使用 `7dtd`，而 PF4J `plugin.id`、`gameCode`、Java 包名与 API 前缀均使用 LinuxGSM 短名 `sdtd`。

## 功能特性

### 管理菜单（6 项）

菜单由 `SdtdExtension.getMenus()` 声明：

| 菜单 | 路由 | 说明 | 通信通道 |
|---|---|---|---|
| 仪表盘 | `/dashboard` | 运行状态、FPS、在线人数、游戏内时间与血月倒计时；Web API 连接配置 | 宿主实例信息 + 游戏 Web API |
| 控制台 | `/console` | 命令执行与历史回显（内存环形缓冲保留 200 条） | 宿主命令执行通道 |
| 玩家管理 | `/players` | 在线玩家（Web API 优先、`listplayers` 回退）、踢出、封禁、解封、白名单；封禁与白名单记录持久化于 `ExtensionClient` | 混合 |
| 日志 | `/logs` | 实例运行日志查看 | 宿主实例日志服务 |
| 事件记录 | `/events` | 聊天、进出服、击杀与死亡事件，由 CSMM Modlet 主动 HTTP 上报（ADR-0003） | Modlet → 插件 ingest 端点 |
| Modlet 管理 | `/mods` | 游戏 `Mods/` 目录浏览、目录或 ZIP 安装、启停与删除 | 宿主 `InstanceFileService` |

### 定时计划

通过 `SdtdScheduleDeclarationExtension` 向平台调度器注册默认计划（用户自定义修改后不会被覆盖）：

- **每日存档命令**：默认每天 `04:00` 执行保存世界命令（cron `0 0 4 * * ?`）。
- **夜间重启预告**：默认每天 `23:50` 发送重启预告命令（cron `0 50 23 * * ?`）。

### 经济、地图等扩展规划

自定义命令、地图、经济、在线 `serverconfig.xml` 编辑等分层规划见 [docs/adr/](docs/adr/)（ADR-0005）。

## 事件与 Web API 前置条件

要让仪表盘 Web API 指标和「事件记录」正常工作，需在游戏服务器侧完成以下配置：

1. **关闭 EAC**：`serverconfig.xml` 中 `EACEnabled=false`。
2. **开启 Web Dashboard**：`WebDashboardEnabled=true`，并在插件「仪表盘 → 连接配置」中保存 Web API 端口与认证 Token。
3. **安装 Modlet**：安装 CSMM-Patrons 等支持事件上报的 Modlet（可在插件「Modlet 管理」页安装）。
4. **放行上报端点**：Modlet 上报接口 `POST /api/plugin/sdtd/events/ingest` 由游戏服务端直接调用，**不携带平台 JWT**。如果主应用 Spring Security 拦截该路径（返回 401/403），需要在主平台 `SecurityConfig` 中放行该路径（属宿主侧配置）。

## 构建与测试

### 环境要求

- JDK 17+、Maven 3.8+、Node.js 18+
- 本仓库为**无平台父 POM 继承**的独立聚合 POM，不依赖 `gpm-parent`。插件 SDK `io.github.hakigithub:gpm-plugin:1.0.0`（`provided`，传递包含 `gpm-api`）已从 Maven Central 发布，构建时直接在线解析，**无需先在主平台仓库本地 install 父 POM 或 SDK**。

### 打包步骤

本仓库前端构建产物输出到 `frontend/dist`，由 Maven `maven-resources-plugin` 在 `prepare-package` 阶段自动复制进 JAR 的 `ui/` 目录。**必须先构建前端，再执行 Maven 打包**：

```powershell
# 1. 构建前端（产物到 frontend/dist）
Push-Location frontend
npm install
npm run build
npm run typecheck   # 可选：运行 vue-tsc 类型检查
Pop-Location

# 2. 运行后端测试
mvn test

# 3. 打包插件 JAR（UTF-8 编码与 -parameters 已在 POM 中固定）
mvn clean package
```

**构建产物**：`plugin-7dtd-core/target/plugin-7dtd-core-1.0.0.jar`。

> 修改 `pom.xml` 后请使用 `clean package`，避免旧产物残留。

### GitHub Actions 自动构建

仓库内置两条互不干扰的工作流：

- **单元测试 CI（[`.github/workflows/build.yml`](.github/workflows/build.yml)，工作流名 `test`）**：push 到 `main`/`master`、提交 Pull Request 时自动触发，只从 Maven Central 解析 GamePlatform SDK 并执行 `mvn -B clean test`；**不构建前端、不打包 JAR、不上传任何产物**，推送 `v*` tag 也不会触发。
- **手动打包 JAR（[`.github/workflows/release.yml`](.github/workflows/release.yml)，工作流名 `release`）**：只在 Actions 页面手动 `Run workflow` 触发，用于功能积累一批后打包看效果。流程包含前端构建、`mvn -B clean package` 与 `plugin.properties`/`ui/index.html`/`Plugin-Id` 校验；产物只上传到该次 Actions 运行页的 **Artifacts**（名称 `plugin-7dtd-jar`，保留 30 天）供下载测试，**不会创建或上传到 GitHub Release**。

下载 Artifact 后放入主平台 `game_platform_manger/backend/plugins/`（或用 `scripts/deploy-plugin.sh` 热部署），即可在「插件扩展台」加载。

## 部署与热更新

### 手动部署

将 `plugin-7dtd-core/target/plugin-7dtd-core-1.0.0.jar` 复制到主平台 `backend/plugins/` 后启动平台。

### 热部署（免重启后端）

在主平台仓库（`game_platform_manger`）的 Git Bash 环境中执行（`--jar` 路径请替换为实际绝对路径）：

```bash
PLUGIN_ID=plugin-sdtd JAR_NAME=plugin-7dtd-core-1.0.0.jar \
  bash scripts/deploy-plugin.sh --skip-build \
    --jar "D:/program/ai/gpm-workspace/plugin-7dtd/plugin-7dtd-core/target/plugin-7dtd-core-1.0.0.jar"
```

热部署默认使用 `purgeTasks=false`，保留任务中心历史。请勿直接覆盖运行中的插件 JAR（Windows 下存在文件锁），应通过卸载 → 覆盖 → 加载流程或上述脚本操作。

## 前端开发调试

```powershell
Set-Location frontend
npm run dev    # http://localhost:3101，/api 代理到主平台 http://localhost:8080
```

- Wujie 嵌入模式：由主应用注入 `instanceId` 和 token，使用 hash 路由。
- dev 独立调试：通过 `http://localhost:3101/?instanceId=<实例ID>` 指定目标实例。
- 菜单声明（`SdtdExtension.getMenus()`）与 `frontend/src/router` 路径必须严格一致，否则菜单点击白屏。

## 项目结构

```text
plugin-7dtd/
├── pom.xml                              # 独立聚合父 POM（不继承 gpm-parent，管理依赖与插件版本）
├── plugin-7dtd-core/                    # PF4J 插件后端
│   ├── pom.xml                          # 含 copy-frontend-ui（frontend/dist -> ui/）配置
│   └── src/
│       ├── main/java/com/gameplatform/plugin/sdtd/
│       │   ├── SdtdPlugin.java          # PF4J 入口
│       │   ├── SdtdExtension.java       # GameEnhancementExtension 实现与菜单声明
│       │   ├── controller/              # 仪表盘、控制台、玩家、日志、事件、Modlet 等控制器
│       │   ├── service/                 # Web API 客户端、命令、玩家管理、Modlet 服务
│       │   ├── extension/               # ExtensionClient 持久化模型（封禁、白名单、事件、连接配置）
│       │   ├── schedule/                # 定时计划 Handler 与默认计划声明
│       │   └── exception/               # 异常映射
│       └── resources/plugin.properties  # PF4J 清单（plugin.id=plugin-sdtd）
├── frontend/                            # Vue 3 + Vite + Element Plus 子应用
├── docs/adr/                            # 架构决策记录 ADR-0001 ~ 0005
└── CONTEXT.md                           # 领域术语表
```

## 已知边界与待实测校准项

以下细节依赖真实七日杀服务器版本，上线前建议在实机环境核对：

- Web API Basic 认证（`authName` / `authToken`）的具体取值来源与 `getstats` 返回中 FPS 的解析格式。
- 游戏控制台命令输出格式（`gettime` / `listplayers` / `ban add|remove|list`）随游戏版本更新可能漂移。
- Modlet HTTP 上报字段契约沿用设计假设，需与实际安装的 CSMM Modlet 版本联调确认（见 ADR-0003）。

## 相关文档与许可证

- [CONTEXT.md](CONTEXT.md) — 领域术语与设计决策索引
- [docs/adr/](docs/adr/) — 架构决策记录（0001 独立重构、0003 事件上报契约、0005 功能分层等）
- 宿主平台：[hakiGithub/game_platform_manager](https://github.com/hakiGithub/game_platform_manager)

本仓库暂未附带 `LICENSE` 文件，默认保留所有权利。
