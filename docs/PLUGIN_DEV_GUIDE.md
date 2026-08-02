# GamePlatform 插件开发指南

> **版本: 3.0.0** ｜ 更新日期: 2026-08-02 ｜ 对齐主应用: `backend/` @ 2026-08-02
> 历史快照: `docs/PLUGIN_DEV_GUIDE_V2.md`（v2.2.0）

本指南面向插件开发者，目标是让一个不熟悉本项目的开发者照此文档能把一个插件接入主应用跑通。所有接口与机制以 `backend/plugin/`、`backend/core/`、`backend/plugin-l4d2/` 源码为权威来源。

---

## 0. 版本与维护约定

| 项 | 规则 |
|---|---|
| 现行版本 | `docs/PLUGIN_DEV_GUIDE.md` 始终为最新版，顶部维护版本号与"对齐主应用版本/commit"标注 |
| 物理快照 | 每逢**主版本**变更（插件 API 破坏性改动或重大重构），将旧版另存为 `docs/PLUGIN_DEV_GUIDE_V{N}.md`（如 `PLUGIN_DEV_GUIDE_V2.md`）归档保留 |
| Changelog | 文末维护 changelog；主应用新增/变更 API 时追加条目并升版本号 |
| 升版规则 | minor 变更只更 changelog 与版本号；major 变更才产出新快照文件 |
| 权威来源 | 接口签名、路径常量、异常类均以 `backend/plugin/` 源码为准，新增即补登记 |

---

## 1. 概述与架构

GamePlatform 插件系统基于 **PF4J**，采用"宿主 + 插件 Spring 子容器"模型。一个插件可以是：

- **纯后端插件**：只有 Extension + 控制器，无前端 UI
- **纯前端插件**：只有前端子应用（**当前无实现，本章预留**，见 §12.2）
- **双端插件**：后端 Extension + 前端子应用，两端通过清单（manifest）配对

### 1.1 核心角色

| 角色 | 说明 |
|---|---|
| `GameEnhancementExtension` | 游戏增强扩展点，插件后端入口（§5） |
| `TaskHandlerExtension` | 任务处理器注册扩展点（§8） |
| `ExtensionClient` | 插件唯一的持久化入口（§6） |
| 宿主服务面 | `HostQueryService` / `InstanceQueryService` / `InstanceFileService` / `FileAccessService`（§7） |
| `PluginManifestVO` | 插件清单契约，前端据此加载 UI 与菜单（§10、§11） |

### 1.2 双端配对链路（关键）

```
插件 getManifest() 声明 features
        ↓
宿主 PluginFrameworkServiceImpl.buildDefaultMenus() 据 features 生成菜单
        ↓
GET /api/pf4j/plugin/{gameCode}/manifest  →  PluginManifestVO（含 frontend.menus）
        ↓
主应用读取 manifest.frontend.menus 渲染侧边栏
        ↓
Wujie 加载子应用（frontendEntry），hash 路由，props 下发初始数据
```

> ⚠️ **注意**：菜单由**宿主**根据 `features` 生成，插件在 `getManifest()` 里声明的 `frontend.menus` **不会被使用**（见 §11）。子应用前端路由 path 必须与宿主生成的菜单 path 对齐。

### 1.3 前端三种运行模式

通过 `detectMode()` 区分（详见 §12.3）：

| 模式 | 检测条件 | 路由 history |
|---|---|---|
| Wujie 插件模式 | `window.__POWERED_BY_WUJIE__` 或 `props.mode==='wujie'` | `createWebHashHistory()` |
| Vite 开发模式 | `import.meta.env.DEV` | `createWebHistory('/')` |
| Standalone 部署模式 | 其余 | `createWebHistory('/ui/')` |

---

## 2. 快速开始：最小插件

最小可运行插件只需三件物：`plugin.properties`、`{GameCode}Plugin`（PF4J 入口）、`{GameCode}Extension`（扩展点实现）。

```java
// 1) PF4J 入口
public class MyGamePlugin extends Plugin {
    public MyGamePlugin(PluginWrapper wrapper) { super(wrapper); }
    @Override public void start() { log.info("MyGame 启动"); }
    @Override public void stop() { log.info("MyGame 停止"); }
}

// 2) 扩展点实现
@Extension
public class MyGameExtension implements GameEnhancementExtension {
    @Override public String getGameCode() { return "mygame"; }
    @Override public String getGameName() { return "我的游戏"; }
    @Override public String getVersion() { return "1.0.0"; }
    @Override public String getDescription() { return "示例插件"; }
    @Override public String getBasePackage() { return "com.gameplatform.plugin.mygame"; }
}
```

```properties
# 3) src/main/resources/plugin.properties
plugin.id=plugin-mygame
plugin.class=com.gameplatform.plugin.mygame.MyGamePlugin
plugin.version=1.0.0
plugin.gameCode=mygame
plugin.basePackage=com.gameplatform.plugin.mygame
```

打包为单个 JAR 放入主应用 `plugins/` 目录，启动主应用即被加载。验收标准见 §18。

---

## 3. 项目结构与命名规范

### 3.1 模块布局

```
plugin-{gameCode}/
├── pom.xml
├── src/main/java/com/gameplatform/plugin/{gameCode}/
│   ├── {GameCode}Plugin.java          ← PF4J Plugin 入口类
│   ├── {GameCode}Extension.java        ← GameEnhancementExtension 实现
│   ├── controller/                     ← REST 控制器
│   ├── service/                        ← 业务逻辑
│   ├── extension/                      ← @ExtensionModel 资源类 + Spec
│   └── util/
├── src/main/resources/
│   ├── plugin.properties               ← 必须
│   └── ui/                             ← 前端资源（纯后端插件可无）
│       ├── index.html
│       └── assets/
└── src/test/java/
```

> **纯后端插件**：可省略 `ui/` 目录，`getFrontendEntry()` 返回默认值即可，主应用不会为其渲染前端入口。

### 3.2 命名约定

| 元素 | 规范 | 示例 |
|---|---|---|
| Maven artifactId | `plugin-{gameCode}` | `plugin-l4d2` |
| Java 包名 | `com.gameplatform.plugin.{gameCode}` | `com.gameplatform.plugin.l4d2` |
| Plugin 入口类 | `{GameCode}Plugin` | `L4D2Plugin` |
| Extension 实现类 | `{GameCode}Extension` | `L4D2Extension` |
| 扩展资源类 | `{GameCode}{Purpose}Resource` | `AdminResource` |
| 业务 Spec 类 | `{GameCode}{Purpose}Spec` | `AdminSpec` |
| API 路径前缀 | `/api/plugin/{gameCode}/` | `/api/plugin/l4d2/` |

---

## 4. plugin.properties 配置

每个插件 JAR 根目录必须包含 `plugin.properties`：

```properties
# === 必填 ===
plugin.id=plugin-l4d2
plugin.class=com.gameplatform.plugin.l4d2.L4D2Plugin
plugin.version=1.0.0

# === 可选（可由 Extension 方法替代） ===
plugin.gameCode=l4d2
plugin.basePackage=com.gameplatform.plugin.l4d2

# === 自定义属性（通过 PluginContext.getCustomProperties() 获取） ===
rcon.defaultPort=27015
rcon.timeout=5000
```

**配置优先级**：`plugin.basePackage` > `extension.getBasePackage()`。

---

## 5. Extension 实现（GameEnhancementExtension）

`GameEnhancementExtension` 继承 PF4J `ExtensionPoint`，是插件后端的核心扩展点。每个插件应恰好提供一个 `@Extension` 标注的实现。

### 5.1 元数据（必须实现）

```java
@Extension
public class MyGameExtension implements GameEnhancementExtension {
    @Override public String getGameCode()    { return "mygame"; }      // 全局唯一，小写英文+连字符
    @Override public String getGameName()    { return "我的游戏"; }
    @Override public String getVersion()     { return "1.0.0"; }       // 语义化版本
    @Override public String getDescription() { return "游戏描述"; }
}
```

### 5.2 清单（getManifest）

`getManifest()` 返回的 Map 会被宿主合并进 `PluginManifestVO.extensions` 字段。**其中 `features` map 是菜单生成的关键依据**（见 §11）：

```java
@Override
public Map<String, Object> getManifest() {
    Map<String, Object> manifest = new HashMap<>();
    manifest.put("gameCode", getGameCode());
    manifest.put("gameName", getGameName());
    manifest.put("version", getVersion());

    Map<String, Object> features = new HashMap<>();
    features.put("rcon", true);              // 宿主据此生成 "RCON 控制台" 菜单
    features.put("mapManagement", true);      // 生成 "地图管理" + "地图中心" 菜单
    features.put("playerManagement", true);   // 生成 "玩家统计" 菜单
    manifest.put("features", features);
    return manifest;
}
```

### 5.3 配置字段（getConfigFields）

声明后框架在前端自动渲染配置表单：

```java
@Override
public List<PluginConfigField> getConfigFields() {
    return List.of(
        PluginConfigField.builder()
            .key("rcon_port").label("RCON 端口")
            .type(PluginConfigField.FieldType.NUMBER)
            .defaultValue("27015").required(true).build(),
        PluginConfigField.builder()
            .key("rcon_password").label("RCON 密码")
            .type(PluginConfigField.FieldType.PASSWORD)
            .required(true).build(),
        PluginConfigField.builder()
            .key("game_mode").label("游戏模式")
            .type(PluginConfigField.FieldType.SELECT)
            .options(List.of("coop", "versus", "survival"))
            .defaultValue("coop").build()
    );
}
```

### 5.4 生命周期钩子（完整）

```java
@Override public void onLoad(PluginContext context) { /* 子容器就绪后初始化 */ }
@Override public void onUnload()                    { /* 卸载前清理 */ }

@Override public void onInstanceCreate(Long instanceId, Map<String, Object> config) { /* 实例创建 */ }
@Override public void onInstanceStart(Long instanceId)  { /* 实例启动前 */ }
@Override public void onInstanceStop(Long instanceId)   { /* 实例停止后 */ }
@Override public void onInstanceDelete(Long instanceId) { /* 实例删除 */ }

@Override public void onLoadError(PluginContext context, Throwable error) { /* 加载失败 */ }
```

> `PluginContext`（v3.0.0）仅持有插件元数据：`getPluginId()` / `getGameCode()` / `getGameName()` / `getVersion()` / `getCustomProperties()`。**数据持久化通过 `ExtensionClient` 完成，不再经 PluginContext。**

### 5.5 前端资源与依赖

```java
@Override public String getIcon()           { return "assets/icon.png"; }   // 相对 ui/ 目录
@Override public String getFrontendEntry()  { return "index.html"; }
@Override public String getBasePackage()    { return "com.gameplatform.plugin.mygame"; }
@Override public List<String> getDependencies() { return List.of("common-lib"); } // 依赖的 gameCode
```

---

## 6. 扩展资源持久化（ExtensionClient + @ExtensionModel）

### 6.1 声明资源模型

通过 `@ExtensionModel` 标注继承 `AbstractExtension<T>` 的资源类，框架自动建表：

```java
@ExtensionModel(strategy = Strategy.MODEL_ISOLATED)  // 可选 group="..." kind="..."
public class MyPlayerResource extends AbstractExtension<PlayerSpec> {}
```

| 策略 | 物理表名 | 隔离粒度 |
|---|---|---|
| `SHARED`（默认） | `extensions` | 逻辑隔离（group_name + kind 过滤） |
| `PLUGIN_ISOLATED` | `ext_{pluginId}` | 插件间物理隔离 |
| `MODEL_ISOLATED` | `ext_{pluginId}_{kind}` | 模型级物理隔离 |

`@ExtensionModel` 还支持 `group()`（空则用 pluginId）与 `kind()`（空则用类 simpleName）覆盖属性。

> 框架自动填充 `id`（雪花ID）、`groupName`（pluginId）、`kind`、`version`（乐观锁）、`metadata`（时间戳）。`name` 为业务标识，同类型内唯一。

### 6.2 ExtensionClient 全方法

`ExtensionClient` 由框架在插件子容器注册为单例，绑定 pluginId，所有方法自动带 `group_name`+`kind` 身份过滤：

| 方法 | 用途 | 抛出 |
|---|---|---|
| `create(T)` | 创建（自动填 group/kind/version=1） | `DuplicateExtensionException` |
| `update(T)` | 更新（乐观锁，需带 version） | `OptimisticLockException` / `ExtensionNotFoundException` |
| `get(Class<T>, name)` → `Optional<T>` | 按 name 查 | — |
| `getById(Class<T>, id)` → `Optional<T>` | 按雪花ID查 | — |
| `list(Class<T>, ListOptions)` → `List<T>` | 条件查询 | — |
| `listAll(Class<T>)` → `List<T>` | 当前类型全量 | — |
| `count(Class<?>, ListOptions)` → `long` | 计数 | — |
| `delete(Class<T>, name)` / `deleteById(Class<T>, id)` | 删除 | `ExtensionNotFoundException` |
| `updateStatus(Class<T>, name, status)` / `updateStatusById(...)` | 更新状态字段 | — |
| `getManagedTables()` → `Set<String>` | 当前插件物理表名（调试用） | — |

```java
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/plugin/mygame/players")
public class PlayerController {
    private final ExtensionClient extensionClient;

    @PostMapping
    public Result<Void> add(@RequestBody PlayerSpec spec) {
        MyPlayerResource r = new MyPlayerResource();
        r.setName(spec.getInstanceId() + "-" + spec.getName());
        r.setSpec(spec);
        extensionClient.create(r);
        return Result.success();
    }

    @GetMapping
    public Result<List<PlayerSpec>> list(@RequestParam Long instanceId) {
        ListOptions opts = ListOptions.builder()
            .specFilter("$.instanceId", "=", instanceId)
            .orderBy("creation_timestamp").build();
        return Result.success(
            extensionClient.list(MyPlayerResource.class, opts).stream()
                .map(MyPlayerResource::getSpec).toList());
    }
}
```

### 6.3 ListOptions 查询选项

```java
ListOptions opts = ListOptions.builder()
    .status("ACTIVE")                                   // status 列过滤
    .label("instanceId", "55")                          // metadata.labels 过滤
    .specFilter("$.score", ">", 100)                    // spec JSON 路径过滤（参数化，防注入）
    .createdAfter(System.currentTimeMillis() - 86400000)
    .limit(20).offset(0)
    .orderBy("creation_timestamp")
    .build();
```

### 6.4 安全约束

| 规则 | 说明 |
|---|---|
| 模型白名单 | 只能访问自身插件下已声明的 `@ExtensionModel` 资源类 |
| 身份隔离 | `ExtensionClient` 绑定 pluginId，SQL 自动注入 `group_name = pluginId` |
| SQL 注入防护 | `specFilter` 由框架构造参数化查询，禁止插件直接拼 SQL |
| 跨插件隔离 | 插件 A 无法通过任何方法访问插件 B 的数据 |

---

## 7. 宿主服务面（Host Services）★

除持久化外，宿主还通过以下 SPI 向插件暴露主机/实例/文件能力。实现由宿主核心模块提供，通过插件 Spring 子容器注入。

### 7.1 HostQueryService — 主机查询

```java
public interface HostQueryService {
    HostResourceVO getHostResourceInfo(Long hostId);  // CPU/内存/磁盘/网络监控
    HostVO getHostById(Long hostId);                  // IP/端口/SSH 凭据等
}
```

### 7.2 InstanceQueryService — 实例查询与控制

```java
public interface InstanceQueryService {
    InstanceVO getInstanceById(Long id);
    List<InstanceVO> getInstancesByHostId(Long hostId);
    List<InstanceVO> getInstancesByGameId(Long gameId);
    List<InstanceVO> listByGameCode(String gameCode);
    InstanceVO getInstanceStatus(Long id);            // 刷新并返回最新状态
    boolean startInstance(Long id);
    boolean stopInstance(Long id);
    boolean restartInstance(Long id);
    String getInstanceLogs(Long id, int lines);       // 最近日志
    String executeCommand(Long id, String command);   // 实例控制台执行命令
}
```

> 不含实例创建/更新/删除（属宿主核心职责）。

### 7.3 InstanceFileService — 实例感知文件 SPI

调用方传 `(instanceId, relativePath)`，实现层根据实例 `deployType` **自动路由**到 SFTP（Native/LinuxGSM）或 `docker exec/cp`（Docker 类）。`relativePath` 相对于实例"游戏数据根目录"，使用正斜杠。

```java
public interface InstanceFileService {
    // 文本读写
    String readTextFile(long instanceId, String relativePath);
    String readTextFile(long instanceId, String relativePath, Charset charset);
    void   writeTextFile(long instanceId, String relativePath, String content);

    // 二进制 / 范围
    byte[] downloadFileToMemory(long instanceId, String relativePath);
    byte[] getFileBytes(long instanceId, String relativePath, long offset, long length);

    // 上传 / 下载
    void uploadLocalFile(long instanceId, String relativePath, String localPath);
    void downloadFile(long instanceId, String relativePath, String localPath);

    // 文件管理
    void deleteFile(long instanceId, String relativePath);
    void moveFile(long instanceId, String oldRel, String newRel);
    void copyFile(long instanceId, String srcRel, String dstRel);
    boolean exists(long instanceId, String relativePath);
    FileInfo getFileInfo(long instanceId, String relativePath);

    // 目录
    List<FileInfo> listFiles(long instanceId, String relativePath);
    void createDirectory(long instanceId, String relativePath);
    void deleteDirectory(long instanceId, String relativePath, boolean recursive);
    void copyDirectory(long instanceId, String srcRel, String dstRel);  // 目标先清空

    // 流式增量（日志 tail）
    long tailFile(long instanceId, String relativePath, long offset, Charset charset, Consumer<String> lineConsumer);

    // 摘要
    String computeDigest(long instanceId, String relativePath, String algorithm); // MD5/SHA-1/SHA-256
    default String md5(long instanceId, String relativePath) { return computeDigest(instanceId, relativePath, "MD5"); }
}
```

> ⚠️ **路径安全**：禁止 `..` 跳出根目录，越界抛 `IllegalArgumentException`。

### 7.4 FileAccessService — 主机级远程文件 + 命令执行

基于 SFTP 的主机级文件操作（不绑定实例）：

```java
public interface FileAccessService {
    String readTextFile(Long hostId, String remotePath);
    void   writeTextFile(Long hostId, String remotePath, String content);
    String readTextFile(Long hostId, String remotePath, Charset charset);
    byte[] downloadFileToMemory(Long hostId, String remotePath);
    byte[] getFileBytes(Long hostId, String remotePath, long offset, long length);

    void uploadFile(Long hostId, String remotePath, MultipartFile file);  // Spring multipart
    void uploadLocalFile(Long hostId, String remotePath, String localPath);
    void downloadFile(Long hostId, String remotePath, String localPath);
    void deleteFile(Long hostId, String remotePath);
    void moveFile(Long hostId, String oldPath, String newPath);

    List<FileInfo> listFiles(Long hostId, String remotePath);
    void createDirectory(Long hostId, String remotePath);
    void deleteDirectory(Long hostId, String remotePath, boolean recursive);
    boolean exists(Long hostId, String remotePath);
    FileInfo getFileInfo(Long hostId, String remotePath);

    long tailFile(Long hostId, String remotePath, long offset, Charset charset, Consumer<String> lineConsumer);

    // 远程命令执行
    CommandResult executeCommand(Long hostId, String command, long timeoutMs);
    default CommandResult executeCommand(Long hostId, String command) { return executeCommand(hostId, command, 30_000L); }

    @Data class FileInfo { String name; String path; boolean directory; long size; long lastModified; String permissions; String owner; }
    @Data class CommandResult { boolean success; int exitCode; String output; String error; }
}
```

### 7.5 注入示例

```java
@Service
@RequiredArgsConstructor
public class MyMapService {
    private final InstanceQueryService instanceQueryService;
    private final InstanceFileService instanceFileService;

    public String readServerCfg(Long instanceId) {
        return instanceFileService.readTextFile(instanceId, "cfg/server.cfg");
    }
}
```

---

## 8. 任务处理器（TaskHandler）

任务中心提供统一的异步任务提交、执行、监控、重试能力（ADR-025）。插件通过实现 `TaskHandlerExtension` 注册处理器，通过注入 `TaskService` 提交任务。

### 8.1 核心接口

| 接口 | 职责 |
|---|---|
| `TaskHandler` | 任务处理器，定义执行逻辑与生命周期钩子 |
| `TaskHandlerExtension` | 扩展点入口，将 Handler 注册到任务中心（`@Component`） |
| `TaskService` | 任务服务，提交/查询/取消任务（注入子容器） |
| `TaskContext` | 执行上下文，进度上报、取消/超时检查、日志 |
| `TaskPayload` | 任务参数载体，类型安全 Map 访问 |
| `TaskResult` | 执行结果，封装输出数据与状态 |

### 8.2 注册 Handler

```java
@Component
public class MyTaskHandlerExtension implements TaskHandlerExtension {
    private final Map<String, TaskHandler> handlers;
    public MyTaskHandlerExtension(CrawlTaskHandler crawl, BackupTaskHandler backup) {
        this.handlers = Map.of("crawl", crawl, "backup", backup);  // 构造时缓存
    }
    @Override public Map<String, TaskHandler> getTaskHandlers() { return handlers; }
}
```

> 任务来源（source）由框架自动填充为 gameCode 大写（如 `L4D2`），无需插件指定。Handler 必须无状态，状态通过 `TaskContext` 传递。

### 8.3 实现 Handler

```java
@Component
@RequiredArgsConstructor
public class CrawlTaskHandler implements TaskHandler {
    private final OrangetageCrawler crawler;

    @Override public String getType()             { return "crawl"; }
    @Override public String getDisplayName()      { return "地图爬取"; }
    @Override public boolean isRetryable()        { return true; }      // 幂等允许重试
    @Override public int getMaxRetryCount()       { return 3; }
    @Override public long getDefaultTimeoutMs()   { return 30 * 60 * 1000L; }

    @Override
    public void onSubmit(TaskSubmitContext ctx) {  // 提交前校验，抛异常阻止提交
        String t = ctx.getPayload().getString("crawlType", "FULL");
        if (!"FULL".equalsIgnoreCase(t) && !"INCREMENTAL".equalsIgnoreCase(t))
            throw new IllegalArgumentException("无效的爬取类型: " + t);
    }

    @Override
    public TaskResult execute(TaskContext context, TaskPayload payload) throws Exception {
        context.reportProgress(0, "开始抓取");
        for (int page = 1; page <= totalPages; page++) {
            if (context.isCancelled())  return TaskResult.failure("任务已取消");
            if (context.isTimeout())    return TaskResult.failure("任务执行超时");
            context.reportProgress(page * 100 / totalPages, "已抓取 " + page + "/" + totalPages);
        }
        return TaskResult.success(Map.of("totalMaps", allItems.size()));
    }

    @Override
    public String getResultSummary(TaskResult result) {
        return result.isSuccess() ? "成功爬取 " + result.getData().get("totalMaps") + " 张地图" : result.getMessage();
    }
}
```

### 8.4 提交任务

```java
@RequiredArgsConstructor
public class MapCenterService {
    private final TaskService taskService;
    public String triggerCrawl(String crawlType) {
        return taskService.submit(TaskSubmitRequest.builder()
            .taskType("crawl").source("L4D2").scopeType("GLOBAL")
            .payload(Map.of("crawlType", crawlType)).build());
    }
}
```

> 插件只能提交和取消自己来源的任务。

### 8.5 进度上报节流（ADR-014）

`reportProgress` 内部已节流，可高频调用：相同 percent 忽略；不同 percent 距上次写入 <1s 仅更新内存；≥1s 或 percent=100 或终态强制刷盘。

### 8.6 取消与超时（ADR-009 混合模式）

循环中定期检查 `context.isCancelled()` / `context.isTimeout()`，命中即返回 `TaskResult.failure`。超时阈值后再等 30s grace period，仍不结束则 `Future.cancel(true)` 强制中断，状态置 FAILED。

### 8.7 互斥键（getMutexKey）

| 返回值 | 含义 |
|---|---|
| `null` | 默认：scopeKey 非空按 (taskType, scopeKey) 互斥；为空按 (source, taskType) 互斥 |
| `"backup:host1+instance1"` | 自定义键，相同键互斥 |
| `""` | 完全不互斥 |

### 8.8 TaskPayload 类型安全访问

```java
String  crawlType  = payload.getString("crawlType", "FULL");
Integer limit      = payload.getInteger("limit", 100);
Long    instanceId = payload.getLong("instanceId");
Boolean force      = payload.getBoolean("force", false);
```

> payload 序列化上限 64KB（ADR-026）；`TaskResult` 数据上限 256KB；日志每任务最多 500 条（ADR-010/023）。

### 8.9 生命周期钩子顺序

```
submit() 线程：  └─ onSubmit()              提交前校验
executeAsync()： ├─ onBeforeExecute() → execute() → onAfterExecute() → onSuccess/onFailure/onCancel
retry() 线程：   └─ onRetry()               重试前校验
```

### 8.10 maxRetryCount 选取

| 任务类型 | 建议 | 理由 |
|---|---|---|
| 爬取/导出/状态查询（幂等） | 3 | 无副作用 |
| 部署/备份（有副作用） | 1 | 容器/文件可能已部分写入 |

> 约束：不要在 `execute` 吞掉 `InterruptedException`；不要在 `finally` 调 `reportProgress`（终态已刷盘）；Handler 必须无状态。

---

## 9. 控制器开发规范

```java
@RestController
@RequestMapping("/api/plugin/mygame/rcon")  // 必须以 /api/plugin/{gameCode}/ 开头
public class RconController { /* ... */ }
```

- **路径前缀约束**：所有控制器路径必须以 `/api/plugin/{gameCode}/` 开头（框架注册时自动去掉 `/api`，因主应用 context-path 为 `/api`）。
- **路径冲突检测**：两个插件注册相同 URL 会抛 `PluginPathConflictException` 阻止加载（见 §15）。
- **统一响应**：建议返回 `{code, message, data}` 格式。

---

## 10. 插件清单契约（PluginManifestVO）★

`PluginManifestVO` 是宿主向前端暴露的插件清单，由 `PluginFrameworkServiceImpl` 根据扩展点构建（`buildManifestFromExtension`），也可由插件 `ui/manifest.json` 覆盖（见 §11.3）。

```java
public class PluginManifestVO {
    String pluginId, gameCode, gameName, version, description, icon;
    String frontendEntry;                       // Wujie 子应用入口 URL
    FrontendConfig frontend;                    // 前端配置（含菜单）
    ApiConfig api;                              // API 配置
    Map<String, Object> extensions;             // 扩展点 getManifest() 原始数据（含 features）

    static class FrontendConfig { String entry; List<RouteConfig> routes; List<MenuConfig> menus; List<String> assets; }
    static class RouteConfig   { String path, component, name; Map<String,Object> meta; }
    static class MenuConfig    {
        String title, path, icon, parent; Integer order;
        Boolean requireInstance;   // true=需选中实例才能进入；false=纯资源浏览页
    }
    static class ApiConfig     { String basePath; List<ApiEndpoint> endpoints; }
    static class ApiEndpoint   { String path, method, description; }
}
```

> `MenuConfig.requireInstance` 控制前端是否弹出实例选择对话框：`true`（如 RCON、地图管理）需携带 instanceId；`false`（如地图中心）可直接访问。该字段由宿主 `buildDefaultMenus()` 设置，插件无需关心。

获取清单：`GET /api/pf4j/plugin/{gameCode}/manifest`。

---

## 11. 菜单与前端加载机制 ★（重要修正）

### 11.1 菜单由宿主生成，不是插件声明

**菜单不是**由插件 `getManifest()` 里的 `frontend.menus` 决定。实际由宿主 `PluginFrameworkServiceImpl.buildDefaultMenus(gameCode, extension)` 根据扩展点 manifest 的 **`features` map** 生成：

| features 标志 | 生成的菜单 | requireInstance |
|---|---|---|
| `rcon=true` | RCON 控制台（`/rcon`） | — |
| `mapManagement=true` | 地图管理（`/maps`） | true |
| `mapManagement=true` | 地图中心（`/map-center`） | false |
| `playerManagement=true` | 玩家统计（`/player-stats`） | — |
| — | 仪表盘/系统监控/服务器信息/服务器配置/重启管理/备份还原/日志（固定） | — |

> 插件在 `getManifest()` 里声明的 `menus` 列表**仅作元数据透传，前端实际读取的是宿主构建的 `manifest.frontend.menus`**。要新增菜单，需协调宿主 `buildDefaultMenus()` 逻辑（当前仅 L4D2 适用）。

### 11.2 完整加载链路

1. 插件 `getManifest()` 返回 `features` map
2. 宿主 `buildDefaultMenus()` 据 features 生成 `MenuConfig` 列表
3. `GET /api/pf4j/plugin/{gameCode}/manifest` 返回 `PluginManifestVO`（含 `frontend.menus`、`frontendEntry`）
4. 主应用读取 `manifest.frontend.menus` 渲染侧边栏
5. 用户点击菜单 → 主应用 `PluginTab` 计算子应用 URL → Wujie 加载子应用（hash 路由）→ props 下发 instanceId 等

> **强约束**：子应用前端路由 path（`plugin-{gameCode}/frontend/src/router/index.ts`）必须与宿主生成的菜单 path 对齐，否则点击菜单白屏。

### 11.3 ui/manifest.json（可选覆盖）

当存在 `ui/manifest.json` 时，框架优先使用文件清单而非从 Extension 构建（字段结构同 `PluginManifestVO`）。一般无需手写，依赖 Extension 自动构建即可。

---

## 12. 前端插件开发 ★

### 12.1 三种形态

| 形态 | 后端 | 前端 | 说明 |
|---|---|---|---|
| 纯后端插件 | ✅ Extension+控制器 | ❌ | 无 `ui/` 目录，主应用不渲染前端入口 |
| 纯前端插件 | ❌ | ✅ | **当前无实现，预留**。理论上需后端壳提供 manifest，暂不支持 |
| 双端插件 | ✅ | ✅ | 通过 `features` → 宿主菜单 → Wujie 加载配对（§11） |

### 12.2 纯前端插件（预留）

当前平台无纯前端插件实现。若未来支持，需后端提供一个最小 `GameEnhancementExtension` 壳以产出 manifest，前端子应用独立部署。**本章暂留**，不杜撰未实现的流程。

### 12.3 运行模式检测（detectMode）

子应用通过 `utils/runtime.ts` 的 `detectMode()` 区分模式：

```ts
export type RuntimeMode = 'wujie' | 'standalone' | 'dev'
export function detectMode(props: Record<string, any> = {}): RuntimeMode {
  if (props.mode === 'wujie' || window.__POWERED_BY_WUJIE__) return 'wujie'
  if (import.meta.env.DEV) return 'dev'
  return 'standalone'
}
```

路由 history 按模式选择：

```ts
// router/index.ts
const isWujie = Boolean(window.__POWERED_BY_WUJIE__)
const isDev   = Boolean(import.meta.env.DEV)
const history = isWujie ? createWebHashHistory()        // Wujie: hash 路由
              : isDev   ? createWebHistory('/')          // dev: 根路径
                         : createWebHistory('/ui/')      // standalone: /ui/ 前缀
```

主应用通过 Wujie `props.route` 可指定子应用初始路由。

### 12.4 前后端通信（Wujie）

- **初始化数据**：主应用通过 Wujie `props` 下发（如 instanceId、token）。
- **运行时事件**：通过 Wujie `bus` 广播（`window.$wujie.bus`）。
- 子应用内通过 `window.$wujie.props` 读取初始数据，`window.$wujie.bus.$on/$emit` 收发事件。

> 已切换为 Wujie 微前端架构，旧版 postMessage 通信仅作兼容。

### 12.5 Standalone 模式后端

Standalone 模式让插件脱离主应用独立运行（如 `plugin-l4d2-standalone`）。它提供独立的 Spring Boot 应用与宿主服务的独立实现：

| 独立实现 | 替代的宿主服务 |
|---|---|
| `L4D2StandaloneApp` | 主应用启动类 |
| `StandaloneHostQueryService` | `HostQueryService` |
| `StandaloneInstanceQueryService` | `InstanceQueryService` |
| `StandaloneFileAccessService` | `FileAccessService` |
| `StandaloneExtensionClient` | `ExtensionClient` |
| `StandaloneSpaController` | 主应用前端资源服务（`/ui/`） |

前端通过 `/api/standalone/*` 端点获取实例列表（`StandaloneInstanceController`、`StandaloneHostController`），实例信息持久化到 localStorage。

### 12.6 前端目录结构

```
plugin-{gameCode}/frontend/
├── src/
│   ├── api/           # API 封装（Wujie/standalone 行为一致）
│   ├── pages/         # 页面（路径须与宿主菜单 path 对齐）
│   ├── router/index.ts
│   ├── stores/        # Pinia
│   ├── utils/runtime.ts    # detectMode
│   └── utils/pluginSDK.ts  # Wujie 通信封装
├── vite.config.ts
└── package.json
```

---

## 13. Plugin 入口类

```java
public class MyGamePlugin extends Plugin {
    public MyGamePlugin(PluginWrapper wrapper) { super(wrapper); }
    @Override public void start()  { log.info("MyGame 启动"); }
    @Override public void stop()   { log.info("MyGame 停止"); }
    @Override public void delete() { log.info("MyGame 卸载"); }
}
```

> Plugin 类是 PF4J 生命周期入口，业务逻辑应放在 Extension 实现中。

---

## 14. pom.xml 规范

```xml
<project>
    <parent>
        <groupId>com.gameplatform</groupId>
        <artifactId>game-platform-parent</artifactId>
        <version>1.0.0</version>
    </parent>
    <artifactId>plugin-mygame</artifactId>
    <packaging>jar</packaging>
    <dependencies>
        <!-- 插件 API 模块（provided scope） -->
        <dependency>
            <groupId>com.gameplatform</groupId>
            <artifactId>game-platform-plugin</artifactId>
            <version>${project.version}</version>
            <scope>provided</scope>
        </dependency>
        <!-- Spring 相关依赖全部 provided -->
    </dependencies>
</project>
```

| 规则 | 说明 |
|---|---|
| 依赖 scope | 所有框架级依赖必须 `provided`，避免打包进插件 JAR |
| 插件 JAR | 单个 JAR 放入主应用 `plugins/` 目录 |
| Spring Boot repackage | 用 `standalone` classifier 区分原始 JAR 与重打包 JAR |

---

## 15. 异常体系与 FAQ ★

### 15.1 异常类层级

```
RuntimeException
├── PluginException (基类，持有 pluginId)
│   ├── PluginLoadException         插件加载失败（如 DDL 执行失败）
│   ├── PluginConfigException       配置异常（如缺少必填配置）
│   └── PluginPathConflictException 控制器路径冲突（含 conflictPath + existingPluginId）
└── ExtensionStoreException (扩展资源存储基类)
    ├── DuplicateExtensionException create 时 name 已存在
    ├── OptimisticLockException     update 时版本号不匹配
    └── ExtensionNotFoundException  get/update/delete 目标不存在
```

### 15.2 使用框架异常

```java
throw new PluginConfigException(pluginId, "缺少必填配置: rcon_port");
throw new PluginLoadException(pluginId, "DDL 执行失败", cause);
throw new ExtensionNotFoundException("plugin-mygame: 玩家不存在");
```

建议在插件控制器用 `@RestControllerAdvice` + `@ExceptionHandler` 统一处理。

### 15.3 FAQ（基于真实异常）

| 异常 / 现象 | 触发条件 | 规避方式 |
|---|---|---|
| `PluginPathConflictException` | 两个插件注册相同 URL 路径 | 控制器路径严格按 `/api/plugin/{gameCode}/` 前缀，gameCode 全局唯一 |
| `DuplicateExtensionException` | `create` 时 name 已存在 | 创建前 `get` 判重，或用幂等 key |
| `OptimisticLockException` | `update` 时 version 不匹配（并发修改） | 重新 `get` 拿最新 version 再更新；高并发场景用状态机 |
| `ExtensionNotFoundException` | `get/update/delete` 目标缺失 | 操作前判空，或捕获后返回业务错误 |
| `PluginConfigException` | 缺少必填配置项 | `onLoad` 中校验 `PluginContext.getCustomProperties()` |
| `PluginLoadException` | 加载阶段失败（DDL、依赖缺失等） | `onLoadError` 钩子记录原因，检查依赖 gameCode 是否已加载 |
| 菜单点击白屏 | 子应用路由 path 与宿主菜单 path 不对齐 | `frontend/src/router/index.ts` 的 path 必须与 `buildDefaultMenus` 生成的 path 一致 |
| `IllegalArgumentException`（文件） | `InstanceFileService` 路径含 `..` 越界 | relativePath 仅用正斜杠相对路径，禁止 `..` |
| 任务卡死不结束 | 未检查 `isCancelled`/`isTimeout` | 循环中定期检查，命中即 return |

---

## 16. 参考实现剖析（plugin-l4d2）

`plugin-l4d2` 是完整的双端插件参考实现，含三个子模块：

```
plugin-l4d2/
├── plugin-l4d2-core/         # 核心 JAR（嵌入式）
├── plugin-l4d2-standalone/   # standalone 独立运行模式
└── frontend/                 # Vue 3 + Vite 子应用
```

### 16.1 后端入口

**L4D2Plugin**（`plugin-l4d2-core`）：标准 PF4J 入口，仅日志。

**L4D2Extension**（`GameEnhancementExtension` 实现）：
- `getGameCode()` = `"l4d2"`，`getGameName()` = `"求生之路2"`
- `getManifest()` 返回 `features={rcon,mapManagement,playerManagement,vpkParser}` + `apiEndpoints` + `frontend.menus`（menus 实际被宿主忽略，见 §11）
- 实现全部生命周期钩子：`onInstanceCreate`（懒初始化插件库）、`onInstanceStart/Stop/Delete`
- `getIcon()` = `"assets/l4d2-icon.png"`，`getBasePackage()` = `"com.gameplatform.plugin.l4d2"`

**plugin.properties**：`plugin.id=plugin-l4d2`、`plugin.class=...L4D2Plugin`、`plugin.gameCode=l4d2`、`plugin.basePackage=...`。

### 16.2 扩展资源（@ExtensionModel）

L4D2 声明了多个资源模型：`AdminResource`/`AdminSpec`、`PluginConfigResource`/`PluginConfigSpec`、`PluginBackupResource`/`PluginBackupSpec`、`DownloadTaskResource`、`SystemMetricResource`、`ChunkUploadResource`、`PlayerStatSnapshotResource` 等，均通过 `ExtensionClient` 持久化。

### 16.3 控制器与宿主服务

控制器按 `/api/plugin/l4d2/*` 前缀：`MapController`、`BackupController`、`DownloadController`、`PresetController`、`LogsController`、`ChunkUploadController`、`PlaytimeController`、`PluginStoreController`。通过注入 `InstanceQueryService`、`InstanceFileService`、`FileAccessService`、`ExtensionClient`、`TaskService` 实现业务。

### 16.4 任务处理器

`TaskHandlerExtension` 实现（`@Component`）注册 `crawl`、`backup` 等 Handler，`source` 自动填充为 `L4D2`。

### 16.5 前端子应用

- `utils/runtime.ts` 的 `detectMode()` 区分三模式
- `router/index.ts` 路由 path（`/dashboard`、`/maps`、`/map-center`、`/rcon`、`/monitor`、`/player-stats` 等）与宿主 `buildDefaultMenus` 生成的菜单对齐
- `stores/plugin.ts` 在 Wujie 模式从 `window.$wujie.props` 读取实例信息，standalone 模式从 localStorage + `/api/standalone/instances` 读取

### 16.6 Standalone 模式

`plugin-l4d2-standalone` 提供 `L4D2StandaloneApp`（独立 Spring Boot 启动）+ 宿主服务独立实现（`StandaloneHostQueryService` 等）+ `/api/standalone/*` 端点 + `StandaloneSpaController` 服务 `/ui/` 前端，使 L4D2 插件可脱离主应用独立部署运行。

---

## 17. 路径常量速查

| 用途 | 路径 / 常量 | 来源 |
|---|---|---|
| 框架 API 前缀 | `/pf4j` | `PluginConstants.FRAMEWORK_API_PREFIX` |
| 插件静态资源 URL | `/api/pf4j/plugin/{gameCode}/ui/**` | `PLUGIN_RESOURCE_URL_PREFIX` |
| 插件 API 基础路径 | `/api/plugin/{gameCode}/**` | `PLUGIN_API_BASE_TEMPLATE` |
| 插件前端入口模板 | `/api/pf4j/plugin/{gameCode}/ui/{entry}` | `PLUGIN_FRONTEND_ENTRY_TEMPLATE` |
| 插件清单 API | `/api/pf4j/plugin/{gameCode}/manifest` | — |
| 插件框架管理 API | `/api/pf4j/plugins/**` | — |
| 默认前端入口 | `index.html` | `DEFAULT_FRONTEND_ENTRY` |
| 默认图标 | `assets/icon.png` | `DEFAULT_ICON` |
| 静态资源缓存 | 7 天（index.html 为 no-store） | `STATIC_RESOURCE_CACHE_DAYS` |

> `PluginConstants` 统一管理路径前缀与配置键名，避免硬编码。`plugin.properties` 键名：`plugin.id`/`plugin.class`/`plugin.version`/`plugin.gameCode`/`plugin.basePackage`。

---

## 18. 发布检查清单与验收

### 18.1 检查清单

- [ ] `plugin.properties` 配置完整（id/class/version/gameCode/basePackage）
- [ ] `getGameCode()` 全局唯一，`getVersion()` 语义化版本
- [ ] 持久化资源类标注 `@ExtensionModel` 并继承 `AbstractExtension<T>`
- [ ] 控制器路径以 `/api/plugin/{gameCode}/` 开头
- [ ] `specFilter` 不直接拼 SQL
- [ ] 所有框架依赖 `provided` scope
- [ ] 前端入口 `ui/index.html` 存在（纯后端插件可无）
- [ ] 生命周期钩子正确实现（含 onInstanceCreate/Stop/Delete）
- [ ] 异常使用 `PluginException` / `ExtensionStoreException` 体系
- [ ] 任务 Handler 无状态，`@Component` 标注，Map 构造时缓存
- [ ] `execute` 循环检查 `isCancelled()`/`isTimeout()`
- [ ] `getDefaultTimeoutMs()` 返回合理超时；`maxRetryCount` 按副作用选取
- [ ] 前端路由 path 与宿主菜单 path 对齐

### 18.2 验收标准

开发者照本指南可完成一个最小插件并接入主应用跑通，至少包含：

1. 一个 `GameEnhancementExtension` 实现（含 `features` 声明）
2. 一个控制器（`/api/plugin/{gameCode}/` 前缀）
3. 一个 `@ExtensionModel` 资源 + `ExtensionClient` CRUD
4. 插件 JAR 放入 `plugins/` 后被主应用成功加载，`GET /api/pf4j/plugin/{gameCode}/manifest` 返回正确清单
5. （双端插件）前端子应用被 Wujie 加载，菜单可点击进入对应页面

---

## Changelog

| 版本 | 日期 | 变更 |
|---|---|---|
| 3.0.0 | 2026-08-02 | 重大重写：新增宿主服务面章（HostQueryService/InstanceQueryService/InstanceFileService/FileAccessService）；新增 PluginManifestVO 契约；修正菜单机制（features→buildDefaultMenus，纠正 v2.2.0 manifest.json 控菜单的误导）；新增前端三形态章（含 standalone 后端与 Wujie 通信）；补全生命周期钩子（onInstanceCreate/Stop/Delete）；ExtensionClient 补全 updateStatus/deleteById/getById/listAll/count/getManagedTables；修正不存在的 PluginDataAccessException；新增基于真实异常类的 FAQ；新增 plugin-l4d2 walkthrough 章；新增版本与维护约定（物理快照 V1/V2 + changelog）；新增验收标准 |
| 2.2.0 | 2026-08-02 | 任务处理器规范（ADR-009/010/014/023/025/026）；ExtensionModel 存储策略；PluginContextHolder（见 `PLUGIN_DEV_GUIDE_V2.md`） |
