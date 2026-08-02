package com.gameplatform.plugin.sdtd.extension.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 玩家聊天事件 Spec (POJO)。
 * <p>
 * 由 {@link SdtdChatLog} 持有,经 {@code ExtensionClient} 持久化到
 * {@code ext_plugin-sdtd_ChatLog} 表 (strategy=MODEL_ISOLATED)。
 * 数据来源: CSMM modlet HTTP 上报 (ADR-0002) 或 RCON 轮询解析。
 * </p>
 * <p>
 * 时间字段说明:
 * <ul>
 *   <li>{@code gameTimestamp} - 7dtd 游戏内时间 (modlet 上报时携带),可空</li>
 *   <li>接收时间由框架 {@code metadata.creation_timestamp} 自动填充,查询排序用</li>
 * </ul>
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdChatLogSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 实例 ID (instanceId),用于插件内多实例隔离查询 */
    private Long instanceId;

    /** 玩家 SteamID / 平台 ID */
    private String playerId;

    /** 玩家显示名 */
    private String playerName;

    /** 聊天内容 */
    private String message;

    /** 频道: GLOBAL / PARTY / LOCAL,可空 */
    private String channel;

    /** 游戏内时间戳 (epoch millis),可空 */
    private Long gameTimestamp;
}
