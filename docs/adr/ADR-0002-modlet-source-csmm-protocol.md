# ADR-0002: modlet 来源 — 复用 CSMM modlet 协议

- **状态**: Accepted
- **日期**: 2026-08-02
- **关联**: ADR-0001 / ADR-0012 / ADR-0013

## 背景

M3 玩家行为追踪（聊天/进出/击杀日志）与 M4 自定义指令（!home/!tpa/!back）都需要"7dtd 游戏端 mod 配合"：
- modlet 拦截玩家聊天事件并 HTTP 上报到 plugin 后端
- modlet 拦截自定义指令（如 !home），询问 plugin 是否允许（扣费/冷却检查）后执行
- modlet 主动上报玩家进/出/击杀/死亡事件

modlet 是部署到 7dtd 服务器 `Mods/` 目录的 C# 程序，与 plugin-7dtd（宿主侧 Java 插件）是不同层次。

## 决策

**复用 CSMM 官方 modlet 协议。** plugin-7dtd 在后端暴露兼容 CSMM modlet 的 HTTP 接收端点（事件上报 / 指令查询 / 心跳等），并复用 CSMM 的指令定义数据结构（指令名/冷却/花费/权限）。

## 备选方案

1. **自写 7dtd mod**（Harmony/BepInEx）：协议可控，但需额外维护 7dtd C# mod，要懂 7dtd modding 框架。
2. **RCON 主动轮询，不依赖 modlet**：plugin 周期性发 `listplayers`/`getgamepref` 拉数据。零依赖但拿不到聊天内容、拿不到精确击杀事件、M4 的 !home/!tpa 指令无法实现。
3. **M3/M4 暂缓**：第一版只做 M1+M2+M5+M7+M8，等用户装好 modlet 后再补。

## 理由

- CSMM modlet 是社区事实标准，成熟稳定，省去自写 mod 的工作
- 复用协议意味着可以借鉴 CSMM 的字段定义和事件类型，减少设计成本
- 用户已有 CSMM modlet 部署经验，迁移成本低

## 后果

- **依赖**: plugin-7dtd 后续需查 CSMM modlet 源码确定 HTTP 上报端点路径、payload schema、指令查询协议
- **协议绑定**: CSMM modlet 协议若大改，plugin-7dtd 需跟随升级
- **未做的事**: 不写自家的 7dtd mod，不维护 C# 代码
- **modlet 部署**: 用户自行通过 M7 modlet 文件管理上传 CSMM modlet 到 `Mods/`，或在 plugin 外手动部署
