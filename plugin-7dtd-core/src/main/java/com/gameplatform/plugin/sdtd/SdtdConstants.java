package com.gameplatform.plugin.sdtd;

/**
 * SDTD 插件常量
 *
 * @author GamePlatform
 * @version 1.0.0
 */
public final class SdtdConstants {

    private SdtdConstants() {
    }

    /** 游戏编码 */
    public static final String GAME_CODE = "sdtd";

    /** 插件 API 前缀（主应用 context-path /api 会被框架剥离，控制器实际注册为 /api/plugin/sdtd/**） */
    public static final String API_PREFIX = "/api/plugin/sdtd";

    /** 游戏 Web API（WebDashboard/Alloc's Server Fixes）默认端口，对应平台端口声明 rcon: 8081 */
    public static final int DEFAULT_WEB_PORT = 8081;

    /** 隧道远端目标：linuxgsm-docker 部署为 network_mode: host，游戏端口绑定在主机回环上 */
    public static final String TUNNEL_REMOTE_HOST = "127.0.0.1";

    /** Modlet 部署目录（相对游戏数据根目录） */
    public static final String MODS_DIR = "Mods";

    /** serverconfig.xml 相对路径 */
    public static final String SERVERCONFIG_PATH = "serverconfig.xml";
}
