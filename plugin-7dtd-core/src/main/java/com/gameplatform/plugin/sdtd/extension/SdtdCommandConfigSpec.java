package com.gameplatform.plugin.sdtd.extension;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 七日杀自定义指令配置 Spec - 对齐 CSMM modlet 指令格式。
 * <p>
 * 由 modlet 在玩家发聊天指令时 HTTP 询问 plugin-7dtd 是否允许执行(冷却/权限/扣费检查)。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdCommandConfigSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 指令名(不含 !),如 home / tpa / back */
    private String commandName;

    /** 显示名 */
    private String displayName;

    /** 描述 */
    private String description;

    /** 冷却时间(秒),全玩家共享 */
    private Integer cooldownSeconds;

    /** 单玩家冷却(秒),null=用 cooldownSeconds */
    private Integer perPlayerCooldownSeconds;

    /** 执行花费(经济系统扣费) */
    private Integer cost;

    /** 所需权限级别: 0=所有人 / 1=注册 / 2=VIP / 3=管理员 */
    private Integer requiredPermissionLevel;

    /** 指令类型: TELEPORT / ECONOMY / INFO / CUSTOM */
    private String commandType;

    /** 指令执行时调用的 RCON 命令模板,占位符 {playerId} {x} {y} {z} */
    private String rconCommandTemplate;

    /** 别名列表(如 home 也可写成 h) */
    private List<String> aliases;

    /** 启用 */
    private Boolean enabled;
}
