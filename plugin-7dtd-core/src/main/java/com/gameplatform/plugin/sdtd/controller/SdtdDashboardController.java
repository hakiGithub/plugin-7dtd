package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import com.gameplatform.plugin.sdtd.service.SdtdCommandService;
import com.gameplatform.plugin.sdtd.service.SdtdServerDataParser;
import com.gameplatform.plugin.sdtd.service.SdtdWebApiService;
import com.gameplatform.vo.InstanceVO;
import com.gameplatform.plugin.service.InstanceQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 仪表盘接口：实例状态 / FPS / 游戏内时间 / 血月
 * <p>
 * 数据面遵循 ADR-0002 混合通信基线：状态与在线数来自宿主 InstanceQueryService，
 * FPS 来自游戏 Web API（getstats），游戏内时间与血月来自控制台命令 gettime 解析。
 * 每项数据独立容错：单项失败不影响整卡。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@RestController
@RequestMapping(SdtdConstants.API_PREFIX + "/instances/{instanceId}")
@RequiredArgsConstructor
public class SdtdDashboardController {

    private static final Pattern FPS_PATTERN = Pattern.compile("fps\"?\\s*[:=>]+\\s*(\\d+)", Pattern.CASE_INSENSITIVE);

    private final InstanceQueryService instanceQueryService;
    private final SdtdCommandService commandService;
    private final SdtdServerDataParser parser;
    private final SdtdWebApiService webApiService;

    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard(@PathVariable long instanceId) {
        Map<String, Object> data = new LinkedHashMap<>();

        // 实例状态与在线数（宿主数据面）
        try {
            InstanceVO vo = instanceQueryService.getInstanceStatus(instanceId);
            if (vo != null) {
                data.put("runStatus", vo.getRunStatus());
                data.put("runStatusDesc", vo.getRunStatusDesc());
                data.put("onlinePlayers", vo.getOnlinePlayers());
                data.put("instanceName", vo.getInstanceName());
            }
        } catch (Exception e) {
            data.put("statusError", e.getMessage());
        }

        // FPS（游戏 Web API）
        try {
            String stats = webApiService.getStats(instanceId);
            data.put("fps", extractFps(stats));
        } catch (Exception e) {
            data.put("fpsError", e.getMessage());
        }

        // 游戏内时间与血月（控制台命令，静默探测不入历史）
        try {
            SdtdServerDataParser.GameTime time =
                    parser.parseGettime(commandService.executeSilent(instanceId, "gettime"));
            if (time != null) {
                data.put("gameTime", Map.of("day", time.day(), "hour", time.hour(), "minute", time.minute()));
                SdtdServerDataParser.BloodMoon bloodMoon = parser.bloodMoon(time);
                data.put("bloodMoon", Map.of(
                        "active", bloodMoon.active(),
                        "daysUntil", bloodMoon.daysUntil()));
            }
        } catch (Exception e) {
            data.put("timeError", e.getMessage());
        }

        return Result.success(data);
    }

    @GetMapping("/blood-moon")
    public Result<Map<String, Object>> bloodMoon(@PathVariable long instanceId) {
        SdtdServerDataParser.GameTime time =
                parser.parseGettime(commandService.executeSilent(instanceId, "gettime"));
        if (time == null) {
            return Result.fail("无法解析游戏内时间（gettime 输出格式异常）");
        }
        SdtdServerDataParser.BloodMoon bloodMoon = parser.bloodMoon(time);
        return Result.success(Map.of(
                "gameTime", Map.of("day", time.day(), "hour", time.hour(), "minute", time.minute()),
                "bloodMoon", Map.of("active", bloodMoon.active(), "daysUntil", bloodMoon.daysUntil())));
    }

    private Integer extractFps(String statsBody) {
        if (statsBody == null) {
            return null;
        }
        Matcher m = FPS_PATTERN.matcher(statsBody);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}
