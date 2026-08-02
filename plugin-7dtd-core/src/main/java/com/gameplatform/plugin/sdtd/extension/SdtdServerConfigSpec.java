package com.gameplatform.plugin.sdtd.extension;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Map;

/**
 * 七日杀服务器配置 Spec (POJO)。
 * <p>
 * 由 {@link SdtdServerConfig} 持有,经 {@code ExtensionClient} 持久化到 {@code extensions} 表
 * (strategy=SHARED 时;详见 {@code @ExtensionModel} 注解)。
 * </p>
 * <p>
 * 字段对齐 7dtd 服务器常见配置项(serverconfig.xml):
 * <ul>
 *   <li>serverName / serverPassword / serverPort / webDashboardEnabled</li>
 *   <li>maxPlayers / gameWorld / gameName / gameMode</li>
 *   <li>difficulty / dayNightLength / zombiesRun / enemySenseRange</li>
 *   <li>extra: 兜底自定义键值,留给后续插件版本扩展</li>
 * </ul>
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdServerConfigSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 服务器显示名 */
    private String serverName;

    /** 服务器密码(可空) */
    private String serverPassword;

    /** 服务器端口,默认 26900 */
    private Integer serverPort;

    /** Web 控制台开关,默认 false */
    private Boolean webDashboardEnabled;

    /** 最大玩家数,默认 8 */
    private Integer maxPlayers;

    /** 游戏世界,如 Navezgane / Random Gen */
    private String gameWorld;

    /** 存档名 */
    private String gameName;

    /** 游戏模式: Survival / Creative */
    private String gameMode;

    /** 难度: 0-5(Scavenger-Insane) */
    private Integer difficulty;

    /** 一天现实分钟数,默认 60 */
    private Integer dayNightLength;

    /** 丧尸奔跑模式: 0=昼夜不同 / 1=始终走 / 2=始终跑 / 3=夜间跑 */
    private Integer zombiesRun;

    /** 丧尸感知范围 */
    private Double enemySenseRange;

    /** 自定义键值,后续扩展 */
    private Map<String, Object> extra;

    /**
     * serverconfig.xml 原始 property 键值(全量,含未映射到 typed 字段的属性)。
     * 用于 from-instance 后保留未知属性,apply 时合并回写,避免往返丢失。
     */
    private Map<String, String> rawProperties;
}
