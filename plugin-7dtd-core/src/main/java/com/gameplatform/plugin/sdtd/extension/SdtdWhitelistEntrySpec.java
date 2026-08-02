package com.gameplatform.plugin.sdtd.extension;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 七日杀白名单条目 Spec。
 * <p>
 * 7dtd serverconfig 的 ServerDisabledEacEnabled=true 时,白名单生效。
 * name = SteamID。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdWhitelistEntrySpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** SteamID64 */
    private String steamId;

    /** 玩家名(便于识别) */
    private String playerName;

    /** 添加人(主应用账户 ID) */
    private String addedBy;

    /** 添加时间(epoch millis) */
    private Long addedAt;

    /** 备注 */
    private String note;
}
