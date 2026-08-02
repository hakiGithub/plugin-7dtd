package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.SdtdExtension;
import org.pf4j.Extension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 七日杀插件信息接口 - 暴露 manifest 给前端/运维做自检。
 * <p>
 * 路径必须以 {@code /api/plugin/{gameCode}/} 开头,即 {@code /api/plugin/sdtd/}。
 * 宿主在加载插件时校验路径前缀,两个插件注册相同 URL → {@code PluginPathConflictException}。
 * </p>
 * <p>
 * 注意:本接口返回的 features 与 {@code GET /api/pf4j/plugin/sdtd/manifest} 完全一致,
 * 这里仅做封装便于前端联调。features 当前为空 map,启用功能后自动同步。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/info")
public class SdtdInfoController {

    private final SdtdExtension extension;

    @Autowired
    public SdtdInfoController(SdtdExtension extension) {
        this.extension = extension;
    }

    /** 插件基本信息(gameCode/gameName/version/description) */
    @GetMapping
    public Result<Map<String, Object>> info() {
        Map<String, Object> result = new HashMap<>();
        result.put("gameCode", extension.getGameCode());
        result.put("gameName", extension.getGameName());
        result.put("version", extension.getVersion());
        result.put("description", extension.getDescription());
        result.put("basePackage", extension.getBasePackage());
        result.put("icon", extension.getIcon());
        result.put("frontendEntry", extension.getFrontendEntry());
        return Result.success(result);
    }

    /** features map(决定宿主 buildDefaultMenus 生成的菜单) */
    @GetMapping("/features")
    public Result<Map<String, Object>> features() {
        Map<String, Object> manifest = extension.getManifest();
        Object features = manifest.get("features");
        if (features instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> cast = (Map<String, Object>) features;
            return Result.success(cast);
        }
        return Result.success(new HashMap<>());
    }
}
