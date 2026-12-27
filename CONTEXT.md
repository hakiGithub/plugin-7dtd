# plugin-7dtd

GamePlatform 平台的 7 Days to Die（七日杀）游戏插件：把 CSMM 的服务器管理能力以平台插件形态重新实现。本文件是术语表，记录本上下文的统一语言；实现细节一律不入内。

## 平台层

**GamePlatform**:
插件接入的宿主游戏服务器管理平台，提供主机/实例/账号/任务/持久化等基础能力。

**主应用**:
GamePlatform 的后端与前端整体，插件运行于其 PF4J 插件体系内。
_Avoid_: 宿主、管理端、母体

**实例 (Instance)**:
主应用管理的一台游戏服务器运行单元，插件的一切游戏操作都作用于某个实例。
_Avoid_: 服务器、节点

**主机 (Host)**:
运行实例的物理机或虚拟机。
_Avoid_: 宿主机、机器

**宿主服务面**:
主应用注入插件的 SPI 集合：HostQueryService / InstanceQueryService / InstanceFileService / FileAccessService / SshTunnelService。
_Avoid_: 宿主 API、平台接口

**扩展资源 (Extension Resource)**:
插件经 ExtensionClient 持久化的业务对象，由 @ExtensionModel 标注类声明，按插件自动隔离。
_Avoid_: 表、实体、Model

**菜单声明 (Menu Declaration)**:
插件经 getMenus() 声明的前端页面清单，主应用据此渲染侧边栏；与前端路由必须严格对齐。

**Wujie**:
主应用的微前端框架，插件前端作为子应用加载（shadow DOM、hash 路由）。
_Avoid_: 无界

**计划任务 (Scheduled Task)**:
平台托管的定时执行单元，插件以 ScheduledTaskHandler 提供执行体，cron 由平台调度。
_Avoid_: cron job、定时器

## 7DTD 游戏层

**7DTD**:
七日杀（7 Days to Die）游戏；本插件的 gameCode 为 `sdtd`。
_Avoid_: 7d2d、七日杀（文档行文可用）

**serverconfig.xml**:
7DTD 服务端主配置文件，位于游戏数据根目录。

**Mods/**:
7DTD 服务端 modlet 加载目录，每个子目录是一个 modlet。

**modlet**:
部署到 Mods/ 的服务端 mod，可拦截游戏事件、注册聊天指令。运行 modlet 需 EAC 关闭。
_Avoid_: mod（易与客户端 mod 混淆）

**CSMM modlet**:
CSMM 提供的 modlet，向管理后端 HTTP 上报游戏事件并代执行指令，是本插件事件上报的来源。

**WebDashboard**:
7DTD 自带网页控制台（serverconfig 开启 `WebDashboardEnabled` 生效），含实时地图与 Web API 端口。

**Alloc's Server Fixes**:
7DTD 第三方服务端补丁，提供结构化 Web API（玩家坐标、服务器信息、日志等），CSMM 的数据来源。

**血月 (Blood Moon)**:
7DTD 每 7 天一次的丧尸狂潮之夜（默认 Day 7/14/21…）。

**SteamID**:
Steam 账号 17 位唯一数字标识，作玩家档案主键。
_Avoid_: SteamID64 同义，统一用 SteamID

**entityid**:
7DTD 服务端为实体分配的短数字 ID，重启后可能变化，不可作长期主键。

## CSMM

**CSMM**:
CatalysmsServerManager，开源 7DTD 服务器管理面板（Node.js/Sails.js），本插件的功能移植源头，源码位于 `D:\program\open_source\7-days-to-die-server-manager-master`。

**GBL (Global Ban List)**:
CSMM 运营的全球封禁共享库，依赖其官方外部服务；本插件明确不集成。
_Avoid_: 全球封禁、公共黑名单

**Gimme**:
CSMM 的随机掉宝玩法：玩家触发后按权重随机给予物品。

**自定义命令 (Custom Command)**:
玩家在游戏内触发的模板化指令，支持变量填充与冷却/费用约束。
_Avoid_: 自定义指令、快捷命令

**自定义 Hook (Custom Hook)**:
「某事件发生 → 执行若干命令」的自动化规则，CSMM 的自动化引擎核心。

**事件上报 (Event Ingest)**:
CSMM modlet 主动 HTTP 推送游戏事件（聊天/进出/击杀死亡）到插件端点的机制。
_Avoid_: 日志采集、埋点

## 本插件概念

**钱包 (Wallet)**:
玩家在本插件维护的虚拟余额，供商店/自定义命令扣费，独立于游戏内经济。

**混合通信基线 (Hybrid Communication)**:
本插件的通信约定：命令走宿主 executeCommand，结构化数据走 SshTunnelService 隧道 + 游戏 Web API（ADR-0002）。
