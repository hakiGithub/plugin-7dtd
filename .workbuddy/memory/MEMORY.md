# plugin-7dtd 项目长期记忆

## 项目定位

GamePlatform 平台的七日杀 (7 Days to Die) 服务管理插件。形态: 完整三件套 (core + standalone)。
参考实现: 主应用仓库 `backend/plugin-l4d2/`。

## 关键标识

- gameCode: `sdtd`
- plugin.id: `plugin-sdtd`
- Maven 坐标: `com.gameplatform.plugin:plugin-7dtd:1.0.0-SNAPSHOT`
- basePackage: `com.gameplatform.plugin.sdtd`
- 主应用依赖: `com.gameplatform:game-platform-plugin` (scope=provided, 版本由主应用 BOM 管理)

## 架构约束 (务必遵守)

1. **菜单由宿主生成,非插件声明** - `getManifest()` 的 features map 决定宿主 `buildDefaultMenus` 输出
2. **控制器路径必须以 `/api/plugin/sdtd/` 开头** - 否则路径冲突拒绝加载
3. **ExtensionClient 绑定 pluginId** - 跨插件数据访问无例外
4. **InstanceFileService.relativePath 禁止 `..`** - 越界抛 IllegalArgumentException
5. **update 必须带 version (乐观锁)** - 并发改写需重新 get
6. **前端三运行模式**: wujie (hash 路由) / dev (base=/) / standalone (base=/ui/)
7. **前端路由 path 必须与 buildDefaultMenus 实际输出严格对齐** - 不一致则白屏

## 当前阶段

第一版范围: 移植 CSMM (7dtd 开源管理面板) M1+M2+M3+M4+M5+M7+M8 模块,跳过 M6 Discord。
完整决策见 docs/adr/ADR-0001~0007。

已完成的阶段:
- 脚手架: 三件套 (core + standalone + frontend) 完整结构
- 第一阶段: 8 个 ExtensionModel 资源类 (SdtdServerConfig/PlayerProfile/BanRecord/WhitelistEntry/CommandConfig/PlayerWallet/ScheduledTask/WebDashboardConfig)

后续阶段 (待做):
- 第二阶段: 4 张事件表 DDL + Repository
- 第三阶段: CSMM modlet 事件上报入口
- 第四阶段: SdtdServerConfig 做实 + M1+M2 控制器
- 第五阶段: M3 玩家管理控制器
- 第六阶段: M4 指令与经济控制器
- 第七阶段: M5 计划任务调度
- 第八阶段: M7 modlet 文件管理完整版
- 第九阶段: features 开启 + 前端路由对齐
- 第十阶段: 自检 + 文档更新

## 技能引用

- 本项目 `.workbuddy/skills/gameplatform-plugin-dev/` 是 plugin 开发权威技能
- 本项目 `.workbuddy/skills/grill-with-docs/` 是设计 grilling + ADR 文档产出技能
- 主应用 `docs/PLUGIN_DEV_GUIDE.md` 是完整开发指南
- `backend/plugin-l4d2/` 是完整双端参考实现

## 待办

- [ ] 查 CSMM modlet 官方源码确认 HTTP 上报协议,补到 ADR-0002
- [ ] 接入主应用后校准前端 router 的 path 字符串
- [ ] 核对 import 路径 (异常类 / ExtensionClient / VO 类) 与主应用 SDK 一致
- [ ] 实现 InstanceFileService 读写 serverconfig.xml (SdtdServerConfig 做实)
- [ ] RCON 协议实现 (features.rcon=true 后)
- [ ] 存档备份功能 (features.mapManagement=true 后)
- [ ] 确认主应用是否向插件子容器注入 JdbcTemplate / TaskService bean
