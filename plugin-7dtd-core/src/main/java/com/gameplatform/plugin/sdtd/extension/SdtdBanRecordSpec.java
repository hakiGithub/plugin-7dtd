package com.gameplatform.plugin.sdtd.extension;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 七日杀封禁记录 Spec。
 * <p>
 * name = SteamID 或 IP,过期时间到则自动解封。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdBanRecordSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 封禁对象类型: STEAM_ID / IP / PLAYER_NAME */
    private String targetType;

    /** 封禁对象值(SteamID / IP / 玩家名) */
    private String targetValue;

    /** 玩家名(冗余便于查询) */
    private String playerName;

    /** 封禁原因 */
    private String reason;

    /** 封禁时长(秒); null = 永久 */
    private Long durationSeconds;

    /** 封禁生效时间(epoch millis) */
    private Long bannedAt;

    /** 过期时间(epoch millis); null = 永久 */
    private Long expiresAt;

    /** 操作人(主应用账户 ID) */
    private String bannedBy;
}
