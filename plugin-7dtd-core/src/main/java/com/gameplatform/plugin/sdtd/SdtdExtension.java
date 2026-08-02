package com.gameplatform.plugin.sdtd;

import com.gameplatform.plugin.api.GameEnhancementExtension;
import com.gameplatform.plugin.api.PluginContext;
import org.pf4j.Extension;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 七日杀扩展实现 - 宿主识别本插件的唯一入口。
 * <p>
 * 宿主 {@code PluginFrameworkServiceImpl.buildDefaultMenus(sdtd, this)} 依据 {@link #getManifest()}
 * 返回的 {@code features} map 决定生成哪些菜单:
 * <ul>
 *   <li>{@code rcon=true} → "RCON 控制台"(/rcon)</li>
 *   <li>{@code mapManagement=true} → "地图管理"(/maps, requireInstance) + "地图中心"(/map-center)</li>
 *   <li>{@code playerManagement=true} → "玩家统计"(/player-stats)</li>
 * </ul>
 * 当前阶段 features 留空,仅启用宿主固定菜单(仪表盘/系统监控/服务器信息/服务器配置/重启管理/备份还原/日志)。
 * 后续按需开启 features 即可自动获得对应菜单,无需改宿主代码。
 * </p>
 */
@Extension
public class SdtdExtension implements GameEnhancementExtension {

    private static final Logger log = LoggerFactory.getLogger(SdtdExtension.class);

    private static final String GAME_CODE = "sdtd";
    private static final String GAME_NAME = "七日杀";
    private static final String VERSION = "1.0.0-SNAPSHOT";
    private static final String DESCRIPTION = "Seven Days to Die (7DTD) 服务器管理插件";
    private static final String BASE_PACKAGE = "com.gameplatform.plugin.sdtd";

    @Override
    public String getGameCode() {
        return GAME_CODE;
    }

    @Override
    public String getGameName() {
        return GAME_NAME;
    }

    @Override
    public String getVersion() {
        return VERSION;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public String getBasePackage() {
        return BASE_PACKAGE;
    }

    @Override
    public String getIcon() {
        // 相对 ui/,默认 assets/icon.png
        return "assets/icon.png";
    }

    @Override
    public String getFrontendEntry() {
        return "index.html";
    }

    @Override
    public List<String> getDependencies() {
        // 本插件不依赖其他插件 gameCode
        return List.of();
    }

    /**
     * 返回插件清单数据,关键部分为 {@code features} map。
     * <p>
     * 当前阶段未启用任何 feature。需要时取消下方注释对应行即可:
     * <pre>
     * features.put("rcon", true);
     * features.put("mapManagement", true);
     * features.put("playerManagement", true);
     * </pre>
     * </p>
     */
    @Override
    public Map<String, Object> getManifest() {
        Map<String, Object> manifest = new HashMap<>();
        manifest.put("gameCode", GAME_CODE);
        manifest.put("gameName", GAME_NAME);
        manifest.put("version", VERSION);
        manifest.put("description", DESCRIPTION);

        Map<String, Object> features = new HashMap<>();
        // features.put("rcon", true);
        // features.put("mapManagement", true);
        // features.put("playerManagement", true);
        manifest.put("features", features);

        return manifest;
    }

    // ============= 生命周期回调 =============

    @Override
    public void onLoad(PluginContext ctx) {
        log.info("[plugin-sdtd] onLoad, pluginId={}, gameCode={}", ctx.getPluginId(), ctx.getGameCode());
    }

    @Override
    public void onUnload() {
        log.info("[plugin-sdtd] onUnload");
    }

    @Override
    public void onInstanceCreate(Long instanceId, Map<String, Object> config) {
        log.info("[plugin-sdtd] onInstanceCreate instanceId={}", instanceId);
    }

    @Override
    public void onInstanceStart(Long instanceId) {
        log.info("[plugin-sdtd] onInstanceStart instanceId={}", instanceId);
    }

    @Override
    public void onInstanceStop(Long instanceId) {
        log.info("[plugin-sdtd] onInstanceStop instanceId={}", instanceId);
    }

    @Override
    public void onInstanceDelete(Long instanceId) {
        log.info("[plugin-sdtd] onInstanceDelete instanceId={}", instanceId);
    }

    @Override
    public void onLoadError(PluginContext ctx, Throwable error) {
        log.error("[plugin-sdtd] onLoadError pluginId={}", ctx.getPluginId(), error);
    }
}
