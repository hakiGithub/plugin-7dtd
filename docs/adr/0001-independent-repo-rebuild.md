# 001 独立仓库推倒重建

2026-08 用户决定将 plugin-7dtd 推倒重来：旧代码已被有意从工作区清空，不再在旧骨架上填坑，而是在同一仓库内按平台 v3.8.0 插件规范**全新实现**一套以 CSMM 功能集为基准的逻辑。git 历史完整保留，旧实现仅作只读参考（RCON 输出解析、modlet 上报协议、serverconfig.xml 处理、文件路径等事实性知识）。

## Considered Options

- 移入平台 monorepo 成为 backend 模块（同 plugin-l4d2 模式）：构建链路最顺，但插件与平台发布绑定——未采纳，用户选择保持独立仓库。
- 在旧实现上增量填坑：被「重新实现一套逻辑」否决。
- 删除 git 历史全新 init：历史中的事实性知识仍有参考价值——未采纳。

## Consequences

- 必须遵守独立仓库构建四坑：SDK 需先在平台仓库 `mvn -pl api,plugin install` 安装到本地 ~/.m2；独立 pom 显式 `<parameters>true</parameters>`；自带 lombok（provided）；改 pom 后必须 `clean package`。
- 无 standalone 模块（平台已废弃该形态）；E2E 的 mock server 作为测试基建保留，不随插件发布。
- 本 ADR 开启新的 ADR 序列；旧序列（CSMM M1–M8 时代的 0001–0014）只存在于 git 历史中。
