# ADR-0007: 现有脚手架保留 + SdtdServerConfig 第一版做实

- **状态**: Accepted
- **日期**: 2026-08-02
- **关联**: ADR-0001

## 背景

脚手架阶段已建立：
- `SdtdServerConfig` (@ExtensionModel SHARED) + `SdtdServerConfigSpec` (serverconfig.xml 字段)
- `SdtdServerConfigController` (/api/plugin/sdtd/server-configs CRUD)
- 固定菜单 view: 仪表盘/系统监控/服务器信息/服务器配置/重启管理/备份还原/日志

CSMM 不擅长 serverconfig.xml 编辑、备份、进程管理，但这些恰恰是 plugin-7dtd 通过宿主能力（InstanceFileService + InstanceQueryService）能做好的差异化优势。

## 决策

**全部保留现有脚手架，并在第一版做实 `SdtdServerConfig`。**

### 做实内容

1. **读取实例 serverconfig.xml**: 在 `SdtdServerConfigController` 新增 `GET /api/plugin/sdtd/server-configs/from-instance/{instanceId}`，内部调 `InstanceFileService.readTextFile(instanceId, "serverconfig.xml")`，解析 XML，返回 `SdtdServerConfigSpec`。
2. **写回实例 serverconfig.xml**: 新增 `PUT /api/plugin/sdtd/server-configs/{name}/apply-to-instance/{instanceId}`，根据 spec 生成 XML 内容，调 `InstanceFileService.writeTextFile(instanceId, "serverconfig.xml", content)`。
3. **下发重启**: 写回后可选调用 `InstanceQueryService.restartInstance(instanceId)` 让配置生效。
4. **XML 解析**: 用 JDK 自带 `javax.xml.parsers.DocumentBuilder`，不引入新依赖。
5. **差异对比**: 提供 `GET /api/plugin/sdtd/server-configs/{name}/diff/{instanceId}` 接口，对比数据库 spec 与实例文件实际值的差异。

## 备选方案

1. **保留骨架但不做实**: 第一版只保留 CRUD 示例。后续再接 InstanceFileService。
2. **删除 SdtdServerConfig**: 不属 CSMM 移植范围。

## 理由

- serverconfig.xml 是 7dtd 服务器配置核心，CSMM 明确不擅长（产品说明 §04 标注"△ 受限"）
- plugin-7dtd 通过 InstanceFileService 可直接读写，是相对 CSMM 的差异化优势
- 用户选"完整移植除 M6 外的模块"，配置管理属 M1+M2 范畴的合理延伸

## 后果

- **依赖**: 宿主 `InstanceFileService` 必须可用
- **路径安全**: relativePath=`serverconfig.xml`，禁止 `..`（InstanceFileService 已强校验）
- **XML 字段映射**: SdtdServerConfigSpec 字段需对齐 serverconfig.xml 实际属性名（如 `ServerName`/`ServerPassword`/`ServerPort`/`WebDashboardEnabled` 等），不是驼峰
- **并发**: 同一实例同时多用户改配置需用乐观锁（已通过 version 字段实现）
- **生效方式**: serverconfig.xml 改动需重启 7dtd 进程才生效，前端需提示用户
