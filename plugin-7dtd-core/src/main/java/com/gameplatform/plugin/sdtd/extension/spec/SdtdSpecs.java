package com.gameplatform.plugin.sdtd.extension.spec;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * SDTD 扩展资源 Spec 集合
 * <p>
 * 全部业务数据以静态嵌套类集中声明，经 Jackson 序列化进扩展资源的 spec 列。
 * 字段命名沿用旧实现验证过的 CSMM modlet 上报协议（ADR-0003，playerId 待真实 modlet 校准）。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
public final class SdtdSpecs {

    private SdtdSpecs() {
    }

    /** 封禁记录 */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BanRecord {
        private Long instanceId;
        private String steamId;
        private String playerName;
        private String reason;
        /** 封禁时长（分钟），0 = 永久 */
        private Long minutes;
        private String bannedBy;
        private Long bannedAt;
        private Long unbannedAt;
    }

    /** 白名单条目（插件侧记录，游戏端无原生白名单，执行拦截由 modlet 负责） */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WhitelistEntry {
        private Long instanceId;
        private String steamId;
        private String playerName;
        private String note;
        private String addedBy;
        private Long addedAt;
    }

    /** 玩家档案 */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlayerProfile {
        private Long instanceId;
        private String steamId;
        private String playerName;
        private Integer entityId;
        private Integer level;
        private Long lastSeenAt;
        private Long playtimeMinutes;
        private Integer health;
        private Integer zombieKills;
        private Integer playerKills;
        private Integer deaths;
    }

    /** 实例连接配置：游戏 Web API（WebDashboard/Alloc）端口与凭据 */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConnectionConfig {
        private Long instanceId;
        private Integer webPort;
        private String authName;
        private String authToken;
        /** 可选：完整 WebDashboard URL（含 token），供地图 iframe 使用 */
        private String webDashboardUrl;
    }

    /** 聊天事件 */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatLog {
        private Long instanceId;
        private String playerId;
        private String playerName;
        private String message;
        private String channel;
        private Long gameTimestamp;
    }

    /** 进出事件 */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JoinLeaveLog {
        private Long instanceId;
        private String playerId;
        private String playerName;
        private String eventType;
        private String reason;
        private Long gameTimestamp;
    }

    /** 击杀/死亡事件 */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KillDeathLog {
        private Long instanceId;
        private String killerId;
        private String killerName;
        private String victimId;
        private String victimName;
        private String weapon;
        private String damageType;
        private Boolean suicide;
        private Long gameTimestamp;
    }
}
