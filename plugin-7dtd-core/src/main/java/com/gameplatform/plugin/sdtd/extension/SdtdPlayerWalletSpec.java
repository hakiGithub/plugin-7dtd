package com.gameplatform.plugin.sdtd.extension;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 七日杀玩家钱包 Spec - M4 简化版经济系统。
 * <p>
 * 余额由付费指令扣费/充值累积。不做交易历史(后续可加)。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdPlayerWalletSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** SteamID64 */
    private String steamId;

    /** 玩家名(冗余) */
    private String playerName;

    /** 当前余额 */
    private Long balance;

    /** 累计充值 */
    private Long totalDeposited;

    /** 累计消费 */
    private Long totalSpent;

    /** 上次更新时间(epoch millis) */
    private Long updatedAt;
}
