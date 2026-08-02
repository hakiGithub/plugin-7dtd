# ADR-0001: plugin-7dtd 第一版功能范围 — 移植 CSMM 模块边界

- **状态**: Accepted
- **日期**: 2026-08-02
- **决策者**: 用户 + AI（grill-with-docs 会话）
- **关联**: ADR-0002 / ADR-0003 / ADR-0004 / ADR-0005 / ADR-0006 / ADR-0007

## 背景

参考 CSMM (7 Days to Die Server Manager & Monitor) 开源产品说明（`C:\Users\haki\Downloads\Qwen_html_20260802_dclghjadi.html`）评估移植其 8 个功能模块到 GamePlatform 的 plugin-7dtd。CSMM 是 Node.js/Sails.js + Vue 自托管面板，通过 telnet 控制 7dtd 服务端，依赖 MySQL/Redis/modlet/SML。

CSMM 8 模块：
- M1 服务器监控与信息面板（多服务器看板/血月/地图/历史）
- M2 Web 控制台（telnet/命令历史/权限分级）
- M3 玩家管理（档案/踢封白传/行为追踪/聊天）
- M4 自定义指令与经济（!home/!tpa/!back/冷却/花费/商店）— 需 modlet
- M5 计划任务（Cron 定时广播/重启/血月提醒）
- M6 Discord 集成（聊天桥接/通知/身份联动）— 需 modlet
- M7 Mod 管理（网页安装更新 modlet/对接 SML）— 需 SML
- M8 账户与权限（Steam 登录/多服务器权限/角色）

## 决策

**第一版移植范围：M1 + M2 + M3 + M4 + M5 + M7 + M8，跳过 M6。**

各模块的实现深度（详见对应 ADR）：

| 模块 | 范围 | ADR |
|---|---|---|
| M1 服务器监控 | 状态/玩家列表/血月 + iframe 嵌入官方 WebDashboard 地图 | ADR-0010 |
| M2 RCON 控制台 | 透传宿主 executeCommand，不做权限分级与审计 | ADR-0011 |
| M3 玩家管理 | 基础（踢/封/白/列表/传送）+ 行为追踪（聊天/进出/击杀，依赖 CSMM modlet 上报） | ADR-0012 |
| M4 指令与经济 | 简化版：指令配置（冷却/权限/花费）+ 简单经济（玩家余额/付费指令扣费）。不做在线收益/商店 | ADR-0013 |
| M5 计划任务 | Spring @Scheduled + SchedulingConfigurer 动态注册 + 宿主 TaskHandler 执行 | ADR-0014 |
| M7 Mod 管理 | 完整版：基础（列举/上传 zip/删除/启停）+ ModInfo.xml 解析 + 自维护仓库清单 + 一键安装。用 InstanceFileService 操作 Mods/ | ADR-0005 |
| M8 账户与权限 | 完全由主应用承担，plugin 内不做任何账户/角色/权限代码 | ADR-0016 |

**跳过 M6 Discord 集成**：用户明确表示不需要。

## 现有脚手架保留

脚手架阶段已建立的 SdtdServerConfig（serverconfig.xml 配置管理）+ 重启管理 + 备份还原 + 日志菜单全部保留，并**第一版做实 SdtdServerConfig**（真的用 InstanceFileService 读写 serverconfig.xml）。这些是 CSMM 不擅长、但 plugin-7dtd 通过宿主能力可做好的差异化优势。

## 现阶段不做的功能（明确剔除）

为避免范围蔓延，以下功能明确不做：

- M6 Discord 集成（聊天桥接/bot/身份联动）
- M4 在线收益配置、商店、付费购买记录
- M3 传送点资源、传送历史记录
- M2 RCON 命令权限分级、命令审计日志
- M8 plugin 内 Steam 登录、多服务器权限、自定义角色
- 自写 7dtd mod（Harmony/BepInEx），统一复用 CSMM modlet 协议

## 后果

- **优点**: 范围明确，第一版聚焦"管理面板核心 + modlet 文件操作"，避免 mod/Discord/商店等大坑
- **缺点**: M4 简化版无商店/在线收益，社区运营能力弱于 CSMM；后续若加，需新增 ExtensionModel 与控制器
- **风险**: 复用 CSMM modlet 协议意味着被其协议绑死（modlet 上报字段格式、指令定义结构都跟随 CSMM）。CSMM modlet 协议若大改，plugin-7dtd 需跟随升级
