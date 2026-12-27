package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import com.gameplatform.plugin.sdtd.service.SdtdCommandService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Web 控制台接口：命令执行 + 历史查询
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@RestController
@RequestMapping(SdtdConstants.API_PREFIX + "/instances/{instanceId}/console")
@RequiredArgsConstructor
public class SdtdConsoleController {

    private final SdtdCommandService commandService;

    @PostMapping
    public Result<SdtdCommandService.ConsoleEntry> execute(@PathVariable long instanceId,
                                                           @RequestBody ExecuteRequest request) {
        if (request.getCommand() == null || request.getCommand().isBlank()) {
            throw new IllegalArgumentException("command 不能为空");
        }
        String output = commandService.execute(instanceId, request.getCommand().trim());
        return Result.success(new SdtdCommandService.ConsoleEntry(
                System.currentTimeMillis(), request.getCommand().trim(), output, false));
    }

    @GetMapping("/history")
    public Result<List<SdtdCommandService.ConsoleEntry>> history(@PathVariable long instanceId,
                                                                 @RequestParam(defaultValue = "50") int limit) {
        return Result.success(commandService.history(instanceId, limit));
    }

    /** 命令执行请求体 */
    @Data
    public static class ExecuteRequest {
        private String command;
    }
}
