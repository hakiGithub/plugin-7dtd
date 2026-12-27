# 002 游戏通信基线：命令走平台、结构化数据走隧道 Web API

命令执行一律走宿主 `InstanceQueryService.executeCommand`；玩家坐标、服务器信息、FPS 等结构化数据经 `SshTunnelService` 建隧道后调用游戏 Web API（Alloc's Server Fixes，与 CSMM 同源的数据面）。与 CSMM 的差异仅在通道封装：CSMM 直连游戏端口，插件必须经宿主服务面（隧道本地端口仅绑 127.0.0.1、OS 随机分配，须缓存 handle 而非端口号）。

## Considered Options

- 全走 executeCommand 文本解析：零网络依赖，但 RCON 输出格式随游戏版本漂移、解析脆弱（旧实现已验证此痛点）——未采纳。
