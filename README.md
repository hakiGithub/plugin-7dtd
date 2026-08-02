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

```bash
# 在项目根目录
mvn -DskipTests package

# 前端独立构建(可选,构建产物在 plugin-7dtd-core/frontend/dist/)
cd plugin-7dtd-core/frontend
npm install
npm run build
# 把 dist/ 内容拷贝到 plugin-7dtd-core/src/main/resources/ui/
```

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

## features 启用指南

`SdtdExtension.getManifest()` 内的 `features` map 决定宿主 `buildDefaultMenus`
生成哪些菜单 (gotchas §1)。当前留空,仅启用固定菜单。

按需放开对应行即可自动获得菜单:

| feature | 菜单 | path | requireInstance |
|---|---|---|---|
| `rcon=true` | RCON 控制台 | `/rcon` | true |
| `mapManagement=true` | 地图管理 | `/maps` | true |
| `mapManagement=true` | 地图中心 | `/map-center` | false |
| `playerManagement=true` | 玩家统计 | `/player-stats` | true |

放开后,**前端 `frontend/src/router/index.ts` 必须新增对应 path 的路由**,
否则点击菜单会白屏 (gotchas §2)。

## 后续开发路径

1. **接入实例文件**: 在控制器中注入 `InstanceFileService`,读写 `serverconfig.xml`
2. **RCON 控制台**: features.rcon=true + 实现 RCON 协议 (7dtd 原生 telnet/RCON)
3. **存档备份**: `InstanceFileService.listFiles("Saves")` 列举 + `downloadFile` 下载
4. **任务化**: 长操作 (备份压缩、地图种子生成) 走 `TaskHandler`
5. **菜单校准**: 接入主应用后,核对 `router/index.ts` 的 path 与
   `backend/core/.../PluginFrameworkServiceImpl.buildDefaultMenus()` 实际输出一致

## 关键约束 (不可不知)

- 控制器路径必须以 `/api/plugin/sdtd/` 开头,否则路径冲突拒绝加载
- `ExtensionClient` 绑定 pluginId,跨插件数据访问无例外
- `InstanceFileService.relativePath` 禁止 `..`,越界抛 `IllegalArgumentException`
- `update` 必须带读到的 `version` (乐观锁);并发改写需重新 `get`
- `TaskHandler.execute` 循环必须检查 `isCancelled()` / `isTimeout()`

详见 `docs/PLUGIN_DEV_GUIDE.md` (主应用仓库) 与本仓库 `.workbuddy/skills/gameplatform-plugin-dev/`。
