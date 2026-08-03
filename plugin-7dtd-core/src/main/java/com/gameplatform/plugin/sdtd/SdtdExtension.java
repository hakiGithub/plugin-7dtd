package com.gameplatform.plugin.sdtd;

import com.gameplatform.plugin.extension.GameEnhancementExtension;
import com.gameplatform.plugin.context.PluginContext;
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
 * 第一版已启用全部三个 feature,自动生成对应菜单(见 §11.1):
 *   /rcon、/maps(requireInstance)、/map-center、/player-stats。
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
     * 宿主 buildDefaultMenus 据 features 生成菜单:
     *   rcon=true            → /rcon
     *   mapManagement=true   → /maps(requireInstance) + /map-center
     *   playerManagement=true → /player-stats
     * 第一版三项全部开启。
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
        features.put("rcon", true);
        features.put("mapManagement", true);
        features.put("playerManagement", true);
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
