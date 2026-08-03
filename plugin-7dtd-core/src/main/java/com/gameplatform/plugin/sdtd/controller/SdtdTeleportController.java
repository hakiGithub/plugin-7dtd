package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.service.InstanceQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * M3 玩家管理 - 管理员主动传送(ADR-0001,简化版:直接输坐标)。
 * <p>
 * 通过 RCON {@code tele} 命令将玩家传送到指定坐标:
 * {@code tele <playerName> <x> <y> <z>}
 * (TODO: 接入后校准 7dtd 版本; 部分版本 tele 接收 entityId 或玩家名)
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/players/teleport")
public class SdtdTeleportController {

    private final InstanceQueryService instanceQueryService;

    @Autowired
    public SdtdTeleportController(InstanceQueryService instanceQueryService) {
        this.instanceQueryService = instanceQueryService;
    }

    @PostMapping
    public Result<Map<String, Object>> teleport(@RequestBody TeleportRequest req) {
        if (req.getInstanceId() == null || req.getPlayerName() == null
                || req.getX() == null || req.getY() == null || req.getZ() == null) {
            return Result.fail("缺少必填参数: instanceId, playerName, x, y, z");
        }
        String cmd = String.format("tele %s %d %d %d",
                req.getPlayerName(), req.getX(), req.getY(), req.getZ());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("command", cmd);
        try {
            m.put("output", instanceQueryService.executeCommand(req.getInstanceId(), cmd));
            m.put("success", true);
        } catch (Exception e) {
            m.put("success", false);
            m.put("error", e.getMessage());
        }
        return Result.success(m);
    }

    // ============= 请求体 =============

    public static class TeleportRequest {
        private Long instanceId;
        private String playerName;
        private Integer x;
        private Integer y;
        private Integer z;

        public Long getInstanceId() { return instanceId; }
        public void setInstanceId(Long instanceId) { this.instanceId = instanceId; }
        public String getPlayerName() { return playerName; }
        public void setPlayerName(String playerName) { this.playerName = playerName; }
        public Integer getX() { return x; }
        public void setX(Integer x) { this.x = x; }
        public Integer getY() { return y; }
        public void setY(Integer y) { this.y = y; }
        public Integer getZ() { return z; }
        public void setZ(Integer z) { this.z = z; }
    }
}
