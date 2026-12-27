package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import com.gameplatform.plugin.service.InstanceQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 实例日志接口
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@RestController
@RequestMapping(SdtdConstants.API_PREFIX + "/instances/{instanceId}")
@RequiredArgsConstructor
public class SdtdLogsController {

    private final InstanceQueryService instanceQueryService;

    @GetMapping("/logs")
    public Result<Map<String, Object>> logs(@PathVariable long instanceId,
                                            @RequestParam(defaultValue = "200") int lines) {
        String content = instanceQueryService.getInstanceLogs(instanceId, Math.min(Math.max(lines, 1), 2000));
        List<String> logLines = content == null ? List.of() : List.of(content.split("\\r?\\n"));
        return Result.success(Map.of(
                "lines", logLines.size(),
                "content", logLines
        ));
    }
}
