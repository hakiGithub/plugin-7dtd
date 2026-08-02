package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.sdtd.service.SdtdCommandDecisionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * M4 指令执行决策入口 - CSMM modlet 调用。
 * <p>
 * 路径前缀 {@code /api/plugin/sdtd/command-decisions}。
 * modlet 在玩家发聊天指令(如 {@code !home})时:
 *   1. POST /check   询问是否允许(权限/冷却/余额)
 *   2. 若 allowed,modlet 执行返回的 rconCommand
 *   3. POST /confirm 执行成功后扣费 + 刷新冷却
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/command-decisions")
public class SdtdCommandDecisionController {

    private final SdtdCommandDecisionService decisionService;

    @Autowired
    public SdtdCommandDecisionController(SdtdCommandDecisionService decisionService) {
        this.decisionService = decisionService;
    }

    @PostMapping("/check")
    public Map<String, Object> check(@RequestBody Map<String, Object> body) {
        long instanceId = asLong(body.get("instanceId"), 0L);
        String commandName = (String) body.get("commandName");
        String playerId = (String) body.get("playerId");
        String playerName = (String) body.getOrDefault("playerName", playerId);
        int playerPermissionLevel = (int) asLong(body.get("playerPermissionLevel"), 0L);

        if (commandName == null || playerId == null) {
            Map<String, Object> err = new java.util.HashMap<>();
            err.put("allowed", false);
            err.put("reason", "commandName 与 playerId 必填");
            return err;
        }
        return decisionService.check(instanceId, commandName, playerId, playerName, playerPermissionLevel);
    }

    @PostMapping("/confirm")
    public Map<String, Object> confirm(@RequestBody Map<String, Object> body) {
        long instanceId = asLong(body.get("instanceId"), 0L);
        String commandName = (String) body.get("commandName");
        String playerId = (String) body.get("playerId");
        String playerName = (String) body.getOrDefault("playerName", playerId);

        if (commandName == null || playerId == null) {
            Map<String, Object> err = new java.util.HashMap<>();
            err.put("success", false);
            err.put("reason", "commandName 与 playerId 必填");
            return err;
        }
        return decisionService.confirm(instanceId, commandName, playerId, playerName);
    }

    private long asLong(Object o, long def) {
        if (o == null) return def;
        if (o instanceof Number) return ((Number) o).longValue();
        try {
            return Long.parseLong(o.toString());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
