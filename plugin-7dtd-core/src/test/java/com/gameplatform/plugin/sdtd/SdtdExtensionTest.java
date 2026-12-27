package com.gameplatform.plugin.sdtd;

import com.gameplatform.plugin.extension.PluginMenuDeclaration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SdtdExtension 单元测试
 * <p>
 * 扩展点是宿主加载插件的契约面，字段写错会导致菜单不显示或前端空白。
 * 这里锁住三类关键契约：游戏标识、菜单清单、manifest 端点表。
 *
 * @author GamePlatform
 */
@DisplayName("插件主扩展点")
class SdtdExtensionTest {

    private final SdtdExtension extension = new SdtdExtension();

    @Test
    @DisplayName("游戏标识与 gameCode 常量一致")
    void exposesGameIdentity() {
        assertThat(extension.getGameCode()).isEqualTo(SdtdConstants.GAME_CODE).isEqualTo("sdtd");
        assertThat(extension.getGameName()).isEqualTo("七日杀");
        assertThat(extension.getVersion()).isNotBlank();
        assertThat(extension.getDescription()).isNotBlank();
    }

    @Test
    @DisplayName("前端入口指向 index.html")
    void exposesFrontendEntry() {
        assertThat(extension.getFrontendEntry()).isEqualTo("index.html");
        assertThat(extension.getIcon()).isNotBlank();
    }

    @Test
    @DisplayName("菜单清单与 P0 范围一致（ADR-0005）")
    void declaresP0Menus() {
        List<PluginMenuDeclaration> menus = extension.getMenus();

        assertThat(menus).hasSize(6);
        assertThat(menus)
                .extracting(PluginMenuDeclaration::getTitle)
                .containsExactly("仪表盘", "控制台", "玩家管理", "日志", "事件记录", "Modlet 管理");
        assertThat(menus)
                .extracting(PluginMenuDeclaration::getPath)
                .containsExactly("/dashboard", "/console", "/players", "/logs", "/events", "/mods");
    }

    @Test
    @DisplayName("菜单 path 唯一，order 严格递增")
    void menusAreOrderedAndUnique() {
        List<PluginMenuDeclaration> menus = extension.getMenus();

        assertThat(menus).extracting(PluginMenuDeclaration::getPath).doesNotHaveDuplicates();

        List<Integer> orders = menus.stream().map(PluginMenuDeclaration::getOrder).toList();
        assertThat(orders).doesNotContainNull().isSorted().doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("每个菜单都有图标，宿主侧边栏才不会出现空图标位")
    void everyMenuHasIcon() {
        assertThat(extension.getMenus())
                .allSatisfy(m -> assertThat(m.getIcon()).isNotBlank());
    }

    @Test
    @DisplayName("manifest 含 P0 端点且前缀统一")
    @SuppressWarnings("unchecked")
    void manifestDeclaresEndpoints() {
        Map<String, Object> manifest = extension.getManifest();

        assertThat(manifest).containsEntry("gameCode", "sdtd");
        assertThat(manifest).containsKeys("gameName", "version", "description", "apiEndpoints");

        Map<String, String> endpoints = (Map<String, String>) manifest.get("apiEndpoints");
        assertThat(endpoints).containsKeys(
                "dashboard", "console", "logs", "players", "bans", "whitelist", "events", "eventIngest", "mods");

        // 所有端点必须落在 SdtdConstants.API_PREFIX 下，否则前端会 404
        assertThat(endpoints.values())
                .allSatisfy(url -> assertThat(url).startsWith(SdtdConstants.API_PREFIX));
    }
}
