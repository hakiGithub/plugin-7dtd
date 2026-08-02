package com.gameplatform.plugin.sdtd.extension.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 玩家进出服事件 Spec (POJO)。
 * <p>
 * 由 {@link SdtdJoinLeaveLog} 持有,经 {@code ExtensionClient} 持久化到
 * {@code ext_plugin-sdtd_JoinLeaveLog} 表 (strategy=MODEL_ISOLATED)。
 * </p>
 * <p>
 * {@code eventType} 取值: {@code JOIN}(上线) / {@code LEAVE}(下线)。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdJoinLeaveLogSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 实例 ID (instanceId) */
    private Long instanceId;

    /** 玩家 SteamID / 平台 ID */
    private String playerId;

    /** 玩家显示名 */
    private String playerName;

    /** 事件类型: JOIN / LEAVE */
    private String eventType;

    /** 下线原因 (可选): DISCONNECT / KICK / BAN / TIMEOUT */
    private String reason;

    /** 游戏内时间戳 (epoch millis),可空 */
    private Long gameTimestamp;
}
