package com.gameplatform.plugin.sdtd.extension;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 七日杀玩家档案 Spec。
 * <p>
 * SteamID 主键（17 位数字字符串），每次玩家退出时累计 totalPlaytimeSeconds。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdPlayerProfileSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** SteamID64 (17 位数字字符串),全局唯一 */
    private String steamId;

    /** 玩家游戏内名称 */
    private String playerName;

    /** 总在线时长(秒),每次退出时累加 */
    private Long totalPlaytimeSeconds;

    /** 首次上线时间(epoch millis) */
    private Long firstSeenAt;

    /** 上次上线时间(epoch millis) */
    private Long lastSeenAt;

    /** 上次下线时间(epoch millis) */
    private Long lastLeftAt;

    /** 操作备注(管理员填写) */
    private String note;

    /** 标签: VIP / 嫌疑人 / 普通 等 */
    private String tag;
}
