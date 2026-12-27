package com.gameplatform.plugin.sdtd;

import com.gameplatform.plugin.extension.GameEnhancementExtension;
import com.gameplatform.plugin.extension.PluginMenuDeclaration;
import lombok.extern.slf4j.Slf4j;
import org.pf4j.Extension;

import java.util.List;
import java.util.Map;

/**
 * SDTD 游戏增强扩展点实现
 * <p>
 * 菜单清单（ADR-0001）须与 frontend/src/router/index.ts 路由严格对齐，
 * P0 范围见 docs/adr/0005-v1-scope-tiers.md。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
@Extension
public class SdtdExtension implements GameEnhancementExtension {

    @Override
    public String getGameCode() {
        return SdtdConstants.GAME_CODE;
    }

    @Override
    public String getGameName() {
        return "七日杀";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getDescription() {
        return "七日杀游戏服务器增强插件，提供仪表盘、Web 控制台、玩家管理、事件上报（CSMM modlet 协议）与 Modlet 管理能力";
    }

    @Override
    public List<PluginMenuDeclaration> getMenus() {
        return List.of(
                PluginMenuDeclaration.builder()
                        .title("仪表盘").path("/dashboard").icon("Odometer").order(1).build(),
                PluginMenuDeclaration.builder()
                        .title("控制台").path("/console").icon("Monitor").order(10).build(),
                PluginMenuDeclaration.builder()
                        .title("玩家管理").path("/players").icon("User").order(20).build(),
                PluginMenuDeclaration.builder()
                        .title("日志").path("/logs").icon("Document").order(30).build(),
                PluginMenuDeclaration.builder()
                        .title("事件记录").path("/events").icon("Bell").order(40).build(),
                PluginMenuDeclaration.builder()
                        .title("Modlet 管理").path("/mods").icon("Box").order(50).build()
        );
    }

    @Override
    public Map<String, Object> getManifest() {
        Map<String, Object> manifest = new java.util.HashMap<>();
        manifest.put("gameCode", getGameCode());
        manifest.put("gameName", getGameName());
        manifest.put("version", getVersion());
        manifest.put("description", getDescription());

        Map<String, String> apiEndpoints = new java.util.HashMap<>();
        apiEndpoints.put("dashboard", "/api/plugin/sdtd/instances/{id}/dashboard");
        apiEndpoints.put("console", "/api/plugin/sdtd/instances/{id}/console");
        apiEndpoints.put("logs", "/api/plugin/sdtd/instances/{id}/logs");
        apiEndpoints.put("players", "/api/plugin/sdtd/instances/{id}/players");
        apiEndpoints.put("bans", "/api/plugin/sdtd/bans");
        apiEndpoints.put("whitelist", "/api/plugin/sdtd/whitelist");
        apiEndpoints.put("events", "/api/plugin/sdtd/events/{type}");
        apiEndpoints.put("eventIngest", "/api/plugin/sdtd/events/ingest");
        apiEndpoints.put("mods", "/api/plugin/sdtd/instances/{id}/mods");
        manifest.put("apiEndpoints", apiEndpoints);

        return manifest;
    }

    @Override
    public String getIcon() {
        return "assets/icon.png";
    }

    @Override
    public String getFrontendEntry() {
        return "index.html";
    }
}
