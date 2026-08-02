# ADR-0005: M7 modlet 文件管理 — 完整版（增删启停 + ModInfo 解析 + 仓库清单 + 一键安装）

- **状态**: Accepted (Revised)
- **日期**: 2026-08-02（初版）/ 2026-08-02（修订）
- **关联**: ADR-0001

## 背景

用户选择"使用主应用的文件管理进行安装 modlet"，即用宿主 `InstanceFileService` 操作 7dtd 服务器的 `Mods/` 目录。modlet 通常打包为 zip，上传后需解压。

## 决策

**M7 第一版范围（完整版）**：
1. **基础**: 列举已装 modlet + 上传 zip + 删除 + 启用/禁用
2. **ModInfo.xml 解析**: 解析已装 modlet 的 `Mods/{name}/ModInfo.xml`，前端展示 Name/Version/Description/Author
3. **仓库清单**: plugin 内置 JSON 清单（`docs/default-modlet-catalog.json`），列出推荐 modlet 及其 zip 下载 URL
4. **版本展示**: 只展示已装 version 与仓库 version，**不做对比**（7dtd modlet Version 字段格式不统一，"1.0" / "V2.3" / "2024-08-15" 都有）
5. **一键安装**: 前端点"安装" → plugin 后端用 Java HttpClient 从清单 downloadUrl 下载 zip 到本地临时目录 → 走混合解压流程部署到 `Mods/`

### 启用/禁用机制

7dtd 加载 `Mods/` 下所有子目录作为 modlet。启用/禁用通过重命名目录后缀实现：
- 启用：`Mods/{modletName}/`
- 禁用：`Mods/{modletName}.disabled/`

实现：调 `InstanceFileService.moveFile(instanceId, "Mods/{modletName}", "Mods/{modletName}.disabled")`。

### modlet zip 解压策略（混合）

1. **第一步**：plugin 上传整个 zip 到 `Mods/.staging/{modletName}.zip`（用 `InstanceFileService.uploadLocalFile`）。一键安装路径下，zip 是从外网下载到 plugin 本地临时目录的，等同上传。
2. **第二步**：尝试远程命令解压：
   - Linux: `unzip -o Mods/.staging/{modletName}.zip -d Mods/{modletName}/`
   - Windows: `powershell -Command "Expand-Archive -Path 'Mods\.staging\{modletName}.zip' -DestinationPath 'Mods\{modletName}\' -Force"`
   - 通过 `FileAccessService.executeCommand(hostId, command, timeoutMs)` 执行
3. **第三步**：远程命令失败（exitCode != 0 或检测到无 unzip/PowerShell）→ 回退到 Java 解压：
   - Java `ZipInputStream` 在 plugin 本地解压到临时目录
   - 递归 `InstanceFileService.createDirectory` + `uploadLocalFile` 逐文件上传
4. **第四步**：清理 `Mods/.staging/{modletName}.zip`。

### ModInfo.xml 解析
7dtd modlet 在 `Mods/{modletName}/ModInfo.xml` 暴露元数据。示例：

```xml
<xml>
    <ModInfo>
        <Name value="MyModlet"/>
        <Description value="Does something cool"/>
        <Author value="someuser"/>
        <Version value="1.2.3"/>
        <Website value="https://github.com/..."/>
    </ModInfo>
</xml>
```

实现：调 `InstanceFileService.readTextFile(instanceId, "Mods/{modletName}/ModInfo.xml")` → JDK `DocumentBuilder` 解析 → 提取 Name/Description/Author/Version/Website 字段。

### 仓库清单格式

`docs/default-modlet-catalog.json`:

```json
{
  "version": "1.0",
  "updated": "2026-08-02",
  "modlets": [
    {
      "name": "CSMM-Modlet",
      "displayName": "CSMM 官方 modlet",
      "description": "提供聊天指令、玩家行为追踪、自定义指令等",
      "author": "7d2d-servers",
      "version": "1.0.0",
      "downloadUrl": "https://github.com/7d2d-servers/CSMM-Modlet/releases/download/v1.0.0/CSMM-Modlet.zip",
      "homepageUrl": "https://github.com/7d2d-servers/CSMM-Modlet",
      "category": "management"
    }
  ]
}
```

清单随 plugin JAR 打包到 `src/main/resources/modlet-catalog.json`，plugin 启动时加载到内存。后续可通过更新 plugin 升级清单。

### 一键安装流程

1. 前端 GET `/api/plugin/sdtd/mods/catalog` 拉清单
2. 前端 POST `/api/plugin/sdtd/mods/install-from-catalog` body: `{instanceId, modletName}`
3. 后端从内存清单查 downloadUrl
4. 后端用 `java.net.http.HttpClient` 下载 zip 到 `System.getProperty("java.io.tmpdir")/sdtd-modlet-staging/{modletName}.zip`
5. 后端走"modlet zip 解压策略（混合）"流程部署到 `Mods/{modletName}/`
6. 返回安装结果（成功/失败 + 解压方式）

## 备选方案

- **仓库源**: 7dtd-mods.com 爬取 / GitHub API 检索 / 多源汇总 — 都被自维护清单替代，理由是可控无外部依赖
- **版本对比**: SemVer 优先 + 字符串回退 — 被只展示不对比替代，规避 7dtd Version 格式不统一问题
- **一键安装域名白名单**: 限白名单域名 — 不做，简化使用

## 后果

- **依赖**: 宿主 `InstanceFileService` + `FileAccessService.executeCommand` 必须可用
- **临时空间**: Java 回退路径需要 plugin 本地临时目录（用 `java.io.tmpdir/sdtd-modlet-staging/`）
- **外网访问**: 一键安装要求 plugin 后端能访问清单中 downloadUrl 指向的外网地址（GitHub 等）。若主应用部署在内网/防火墙后，需配置 HTTP 代理
- **删除接口**: 启用/禁用重命名会污染 `Mods/` 目录（出现 `.disabled` 后缀目录），需在前端明确展示状态
- **并发**: 同一实例同时上传/安装多个 modlet 需要互斥（用 mutexKey=instanceId 防冲突）
- **清单维护**: 清单是静态的，新增 modlet 需更新 plugin 代码并重新发布。后续可考虑改为外部可配置（存 ExtensionClient）
- **ModInfo.xml 缺失**: 部分 modlet 可能没有 ModInfo.xml，前端需容错（显示"无元数据"）

## 实施修正（2026-08-02 第八阶段落地）

落地时与初版决策有一处关键技术变更与若干命名差异，记录如下：

### 解压策略：Java 解压为主，远程 unzip 暂缓

初版决策"远程 unzip 优先 + Java 回退"。实施发现 `InstanceFileService` SPI 只暴露 `relativePath`（相对游戏数据根），**不暴露远程主机绝对路径**，`InstanceQueryService.executeCommand` 执行的命令不知道 `Mods/` 的绝对位置，远程 `unzip` 无法可靠定位目标目录。因此实际落地为 **Java `ZipInputStream` 解压到本地临时目录 → 逐文件 `uploadLocalFile` 到 `Mods/{modletName}/`**（即原回退方案作为主路径）。该路径跨 `deployType`（SFTP/Docker）均稳定。远程 unzip 快速路径待 SPI 暴露远程绝对路径后补。

### 与初版的命名/接口差异（以实际代码为准）

- 仓库清单文件：`src/main/resources/modlet-catalog.json`，**顶层为数组**（非初版设想的 `{version, modlets:[]}` 对象）；字段为 `name/version/description/author/downloadUrl`。
- 一键安装端点：`POST /api/plugin/sdtd/mods/install?instanceId=&catalogId=`（初版记为 `install-from-catalog`，入参 `modletName` 改为按 `catalogId` 从清单查）。
- ModInfo.xml 解析：采用**子元素形式** `<Name>value</Name>`（非属性形式 `<Name value=".."/>`）；解析器对缺失标签返回 null，前端容错。
- 启用/禁用：沿用 `Mods/{name}` ↔ `Mods/{name}.disabled` 重命名（`moveFile`），与初版一致。
- 新增 `GET /mods/catalog`（拉清单）、`GET /mods/{name}/info`（解析 ModInfo.xml）。

