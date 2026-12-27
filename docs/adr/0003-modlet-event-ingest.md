# 003 事件接入复用 CSMM modlet 上报协议

聊天/进出/死亡等游戏事件由部署在游戏端 Mods/ 目录的 CSMM modlet 主动 HTTP 上报给插件（复用旧实现验证过的上报协议与字段映射），插件自身不做日志轮询解析。

## Considered Options

- 轮询 `getInstanceLogs` 正则解析：零游戏端侵入，但实时性差、格式解析脆弱——未采纳，用户明确要求复用 modlet。

## Consequences

- modlet 的部署/启停/目录管理必须与事件系统同为第一批交付（P0），否则事件功能整体不可用。
- 游戏端需满足 modlet 运行条件（如 `EACEnabled=false`、`WebDashboardEnabled` 等），插件应在文档与界面上提示前置条件。
- 事件入库沿用 MODEL_ISOLATED 扩展资源（每类事件独立物理表），上报端点须容错（字段缺失不拒收）。
