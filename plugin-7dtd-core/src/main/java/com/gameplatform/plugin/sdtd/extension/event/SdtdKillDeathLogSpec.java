package com.gameplatform.plugin.sdtd.extension.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 玩家击杀/死亡事件 Spec (POJO)。
 * <p>
 * 由 {@link SdtdKillDeathLog} 持有,经 {@code ExtensionClient} 持久化到
 * {@code ext_plugin-sdtd_KillDeathLog} 表 (strategy=MODEL_ISOLATED)。
 * </p>
 * <p>
 * {@code suicide=true} 时 killer 字段应为空 (环境/自伤致死)。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdKillDeathLogSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 实例 ID (instanceId) */
    private Long instanceId;

    /** 攻击者 SteamID,自杀/环境致死时为空 */
    private String killerId;

    /** 攻击者显示名 */
    private String killerName;

    /** 受害者 SteamID */
    private String victimId;

    /** 受害者显示名 */
    private String victimName;

    /** 武器 (如 "Magnum"),可空 */
    private String weapon;

    /** 伤害类型 (如 "Bullet", "Fall", "Explosion"),可空 */
    private String damageType;

    /** 是否自杀/环境致死 */
    private Boolean suicide;

    /** 游戏内时间戳 (epoch millis),可空 */
    private Long gameTimestamp;
}
