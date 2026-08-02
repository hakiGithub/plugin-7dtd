# plugin-7dtd

> GamePlatform 平台插件 — 七日杀 (7 Days to Die) 服务管理

[![gameCode](https://img.shields.io/badge/gameCode-sdtd-orange)]()
[![version](https://img.shields.io/badge/version-1.0.0--SNAPSHOT-blue)]()
[![form](https://img.shields.io/badge/form-%E5%AE%8C%E6%95%B4%E4%B8%89%E4%BB%B6%E5%A5%97-green)]()

## 形态

完整三件套 (参考 `plugin-l4d2`):

| 模块 | 说明 |
|---|---|
| `plugin-7dtd-core` | 核心模块: PF4J `SdtdPlugin` + `@Extension SdtdExtension` + 控制器 + `@ExtensionModel` 资源 + Vue3 前端 |
| `plugin-7dtd-standalone` | 独立运行模块: Spring Boot 应用 + 宿主服务占位实现,脱离主应用调试 |

## 目录结构

```
plugin-7dtd/
├── pom.xml                                # 聚合父 POM
├── README.md                              # 本文件
├── plugin-7dtd-core/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/gameplatform/plugin/sdtd/
│       │   ├── SdtdPlugin.java            # PF4J 入口
│       │   ├── SdtdExtension.java         # @Extension, GameEnhancementExtension
│       │   ├── controller/
│       │   │   ├── SdtdInfoController.java       # /api/plugin/sdtd/info
│       │   │   └── SdtdServerConfigController.java # /api/plugin/sdtd/server-configs
│       │   └── extension/
│       │       ├── SdtdServerConfigSpec.java     # Spec POJO
│       │       └── SdtdServerConfig.java         # @ExtensionModel(SHARED)
│       └── resources/
│           └── plugin.properties          # plugin.id / plugin.class / plugin.version ...
│   └── frontend/                          # Vue3 + Vite 前端子应用
│       ├── package.json
│       ├── vite.config.ts
│       ├── tsconfig.json
│       ├── index.html
│       └── src/
│           ├── main.ts / App.vue
│           ├── api/index.ts               # axios + 接口封装
│           ├── router/index.ts            # 路由 path 与宿主菜单对齐
│           ├── utils/runtime.ts           # detectMode() 三模式
│           ├── styles/main.css
│           └── views/                     # 7 个固定菜单 + NotFound
└── plugin-7dtd-standalone/
    ├── pom.xml
    └── src/main/
        ├── java/com/gameplatform/plugin/sdtd/standalone/
        │   ├── StandaloneApplication.java          # Spring Boot 入口, 端口 8081
        │   ├── controller/StandaloneInstanceController.java # /api/standalone/instances
        │   └── service/
        │       ├── StandaloneInstanceStore.java    # 内存实例存储
        │       └── impl/
        │           ├── StandaloneHostQueryService.java
        │           ├── StandaloneInstanceQueryService.java
        │           ├── StandaloneFileAccessService.java
        │           └── StandaloneExtensionClient.java
        └── resources/application.yml
```

## 快速开始

### 1. 前置条件

- JDK 17+
- Maven 3.8+
- Node.js 18+ (前端构建)
- 主应用 `game-platform-plugin` 已发布到本地 Maven 仓库 / 私服
  (或修改父 `pom.xml` 的 `<dependencyManagement>` 段,显式指定 version)

### 2. 构建

前端构建产物 (`frontend/dist`) 由 `plugin-7dtd-core/pom.xml` 在 Maven
`prepare-package` 阶段**自动拷贝**进 JAR 的 `ui/` 目录 (宿主经 `getFrontendEntry()`
从 `classpath:/ui/` 加载子应用)。无需手动拷贝。

```bash
# 1. 构建前端 (生成 frontend/dist/)
cd frontend
npm install
npm run build

# 2. 打包插件 (自动把 dist 拷进 JAR 的 ui/)
cd ..
mvn -DskipTests package
```

> 顺序要求: 必须先 `npm run build` 生成 `frontend/dist`,再 `mvn package`,
> 否则 `maven-resources-plugin` 会因源目录不存在而失败。

### 3. 接入主应用

把 `plugin-7dtd-core/target/plugin-7dtd-core-1.0.0-SNAPSHOT.jar`
(含 `ui/` 前端资源)放入主应用 `plugins/` 目录,重启主应用,验证:

```bash
curl http://<主应用>/api/pf4j/plugin/sdtd/manifest
curl http://<主应用>/api/plugin/sdtd/info
```

### 4. standalone 独立运行

```bash
java -jar plugin-7dtd-standalone/target/plugin-7dtd-standalone-1.0.0-SNAPSHOT.jar
# 浏览器访问 http://localhost:8081/ui/
```

## features 启用状态

`SdtdExtension.getManifest()` 内的 `features` map 决定宿主 `buildDefaultMenus`
生成哪些菜单 (gotchas §1)。**第一版三项 feature 已全部启用**:

| feature | 状态 | 菜单 | path | requireInstance |
|---|---|---|---|---|
| `rcon=true` | ✅ 已启用 | RCON 控制台 | `/rcon` | true |
| `mapManagement=true` | ✅ 已启用 | 地图管理 | `/maps` | true |
| `mapManagement=true` | ✅ 已启用 | 地图中心 | `/map-center` | false |
| `playerManagement=true` | ✅ 已启用 | 玩家统计 | `/player-stats` | true |

前端 `frontend/src/router/index.ts` 已对齐上述全部 path (含 7 个固定菜单),
点击菜单不会白屏 (gotchas §2)。接入主应用后,需最终核对路径与
`backend/core/.../PluginFrameworkServiceImpl.buildDefaultMenus()` 实际输出一致。

## 开发状态 (第一版)

| 模块 | 状态 | 说明 |
|---|---|---|
| M1 服务器状态 / 血月 / 日志 | ✅ | `SdtdInstanceStatusController` 透传 + 解析 |
| M2 RCON 控制台 | ✅ | `SdtdRconController` 透传宿主 (不分级不审计) |
| M3 玩家管理 (档案/封禁/白名单/传送/事件) | ✅ | `SdtdPlayerProfile/BanRecord/WhitelistEntry/Teleport` 控制器 + 事件查询 |
| M4 指令配置 + 钱包 + 执行决策 | ✅ | `SdtdCommandConfig/Wallet/Decision` 控制器 |
| M5 计划任务调度 | ✅ | `SdtdTaskScheduler` + 宿主 `TaskHandler` |
| M6 Discord | ⏭️ 跳过 | 第一版不实现 |
| M7 modlet 文件管理 | ✅ | `SdtdModletController` + 自维护仓库清单 |
| 前端三运行模式 + 路由对齐 | ✅ | wujie/dev/standalone,路由 path 与宿主菜单对齐 |
| JAR 打包 (dist→ui) | ✅ | Maven `prepare-package` 自动拷贝 |

### 仍需接入主应用后校准 / 补全

1. **serverconfig.xml 真实路径**: `SdtdServerConfigService.SERVERCONFIG_PATH` 当前假定
   `"serverconfig.xml"`,需按 `deployType` (Native/LinuxGSM/Docker) 校准相对实例根目录
2. **CSMM modlet 协议字段**: `SdtdEventIngestController` 字段映射需对照 CSMM modlet 官方源码校准 (ADR-0002)
3. **RCON 实现细节**: 当前为透传宿主 `InstanceQueryService.executeCommand`,需确认宿主是否提供原生 RCON 通道
4. **存档备份**: 固定菜单含"备份还原",但插件后端 Backup 控制器尚未实现 (前端 `BackupView` 为占位)
5. **standalone TaskService 注入**: 需确认主应用向插件子容器注入 `TaskService` bean (M5 依赖)
6. **菜单路径最终校准**: 接入主应用后,核对 `router/index.ts` 的 path 与
   `buildDefaultMenus()` 实际输出一致
7. **modlet 仓库清单 URL**: `modlet-catalog.json` 内 3 个示例 URL 需用户核实可用性

## 关键约束 (不可不知)

- 控制器路径必须以 `/api/plugin/sdtd/` 开头,否则路径冲突拒绝加载
- `ExtensionClient` 绑定 pluginId,跨插件数据访问无例外
- `InstanceFileService.relativePath` 禁止 `..`,越界抛 `IllegalArgumentException`
- `update` 必须带读到的 `version` (乐观锁);并发改写需重新 `get`
- `TaskHandler.execute` 循环必须检查 `isCancelled()` / `isTimeout()`

详见 `docs/PLUGIN_DEV_GUIDE.md` (主应用仓库) 与本仓库 `.workbuddy/skills/gameplatform-plugin-dev/`。
