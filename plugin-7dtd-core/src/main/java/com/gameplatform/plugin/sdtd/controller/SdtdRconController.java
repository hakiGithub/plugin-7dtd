package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.service.InstanceQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * M2 Web 控制台(RCON 透传) - 按 ADR-0007 决策: 透传宿主 {@link InstanceQueryService#executeCommand},
 * 不做命令权限分级,不做命令审计日志。
 * <p>
 * 命令执行实际通道由宿主实现(telnet/RCON/控制台),插件仅作 HTTP 透传层。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/rcon")
public class SdtdRconController {

    private final InstanceQueryService instanceQueryService;

    @Autowired
    public SdtdRconController(InstanceQueryService instanceQueryService) {
        this.instanceQueryService = instanceQueryService;
    }

    /** 透传执行一条命令,返回游戏端输出文本 */
    @PostMapping("/execute")
    public Result<Map<String, Object>> execute(@RequestBody ExecuteRequest req) {
        if (req.getInstanceId() == null || req.getCommand() == null || req.getCommand().isBlank()) {
            return Result.fail("instanceId and command are required");
        }
        String output = instanceQueryService.executeCommand(req.getInstanceId(), req.getCommand());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("instanceId", req.getInstanceId());
        result.put("command", req.getCommand());
        result.put("output", output);
        return Result.success(result);
    }

    /** RCON 透传元信息(协议说明,非实际连接配置) */
    @GetMapping("/info")
    public Result<Map<String, Object>> info() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("protocol", "host-executeCommand");
        info.put("note", "命令由宿主实例通道(telnet/RCON/控制台)执行,插件仅作 HTTP 透传,不分级不审计");
        return Result.success(info);
    }

    /**
     * RCON 连接信息(POST,与前端 /api/index.ts 调用一致)。
     * connected 反映目标实例是否处于 RUNNING(可下发 RCON 命令)状态。
     */
    @PostMapping("/info")
    public Result<Map<String, Object>> info(@RequestBody(required = false) InfoRequest req) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("protocol", "host-executeCommand");
        info.put("note", "命令由宿主实例通道(telnet/RCON/控制台)执行,插件仅作 HTTP 透传,不分级不审计");
        Long instanceId = req == null ? null : req.getInstanceId();
        boolean connected = false;
        if (instanceId != null) {
            Object status = instanceQueryService.getInstanceStatus(instanceId);
            connected = status instanceof com.gameplatform.vo.InstanceVO
                    && "RUNNING".equals(((com.gameplatform.vo.InstanceVO) status).getStatus());
        }
        info.put("connected", connected);
        return Result.success(info);
    }

    // ============= 请求体 =============

    public static class InfoRequest {
        private Long instanceId;

        public Long getInstanceId() { return instanceId; }
        public void setInstanceId(Long instanceId) { this.instanceId = instanceId; }
    }

    public static class ExecuteRequest {
        private Long instanceId;
        private String command;

        public Long getInstanceId() { return instanceId; }
        public void setInstanceId(Long instanceId) { this.instanceId = instanceId; }
        public String getCommand() { return command; }
        public void setCommand(String command) { this.command = command; }
    }
}
