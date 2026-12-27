package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 插件信息接口
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@RestController
@RequestMapping(SdtdConstants.API_PREFIX)
@RequiredArgsConstructor
public class SdtdInfoController {

    @GetMapping("/info")
    public Result<Map<String, Object>> info() {
        return Result.success(Map.of(
                "gameCode", SdtdConstants.GAME_CODE,
                "gameName", "七日杀",
                "version", "1.0.0"
        ));
    }

    @GetMapping("/features")
    public Result<Map<String, Boolean>> features() {
        return Result.success(Map.of(
                "dashboard", true,
                "console", true,
                "players", true,
                "logs", true,
                "events", true,
                "mods", true
        ));
    }
}
