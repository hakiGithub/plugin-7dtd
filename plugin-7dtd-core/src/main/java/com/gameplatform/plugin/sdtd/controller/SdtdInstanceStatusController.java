package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.api.InstanceQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * M1 服务器监控与信息面板 - 实例级实时数据。
 * <p>
 * 数据来源:
 * <ul>
 *   <li>状态/日志 - {@link InstanceQueryService#getInstanceStatus(Long)} / {@link InstanceQueryService#getInstanceLogs(Long, int)}</li>
 *   <li>玩家列表 - 执行 RCON {@code listplayers},解析输出</li>
 *   <li>血月信息 - 执行 RCON {@code gettime} 取当前天数,推算下一个血月日(每 7 天)</li>
 * </ul>
 * 命令输出格式依赖 7dtd 版本,解析为正则容错,解析失败返回原始文本供前端排查。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/instances")
public class SdtdInstanceStatusController {

    private static final Pattern PLAYER_LINE = Pattern.compile(
            "EntityID:\\s*(\\d+),\\s*PlayerID:\\s*(\\S+),\\s*PlayerName:\\s*([^,]+),\\s*Level:\\s*(\\d+)");

    private final InstanceQueryService instanceQueryService;

    @Autowired
    public SdtdInstanceStatusController(InstanceQueryService instanceQueryService) {
        this.instanceQueryService = instanceQueryService;
    }

    /** 实例最新状态(透传宿主 InstanceVO) */
    @GetMapping("/{instanceId}/status")
    public ResponseEntity<Object> status(@PathVariable Long instanceId) {
        return ResponseEntity.ok(instanceQueryService.getInstanceStatus(instanceId));
    }

    /** 在线玩家列表 - 解析 listplayers 输出 */
    @GetMapping("/{instanceId}/players")
    public ResponseEntity<List<PlayerEntry>> players(@PathVariable Long instanceId) {
        String out = instanceQueryService.executeCommand(instanceId, "listplayers");
        return ResponseEntity.ok(parsePlayers(out));
    }

    /** 血月信息 - 解析 gettime 取当前天数 */
    @GetMapping("/{instanceId}/blood-moon")
    public ResponseEntity<Map<String, Object>> bloodMoon(@PathVariable Long instanceId) {
        String out = instanceQueryService.executeCommand(instanceId, "gettime");
        return ResponseEntity.ok(parseBloodMoon(out));
    }

    /** 最近日志(默认 200 行) */
    @GetMapping("/{instanceId}/logs")
    public ResponseEntity<String> logs(@PathVariable Long instanceId,
                                       @RequestParam(defaultValue = "200") int lines) {
        return ResponseEntity.ok(instanceQueryService.getInstanceLogs(instanceId, lines));
    }

    // ============= 解析 =============

    private List<PlayerEntry> parsePlayers(String out) {
        List<PlayerEntry> list = new ArrayList<>();
        if (out == null || out.isBlank()) return list;
        for (String line : out.split("\\R")) {
            Matcher m = PLAYER_LINE.matcher(line);
            if (m.find()) {
                PlayerEntry e = new PlayerEntry();
                e.setEntityId(Long.parseLong(m.group(1)));
                e.setPlayerId(m.group(2));
                e.setPlayerName(m.group(3).trim());
                e.setLevel(Integer.parseInt(m.group(4)));
                list.add(e);
            }
        }
        return list;
    }

    private Map<String, Object> parseBloodMoon(String out) {
        Map<String, Object> result = new LinkedHashMap<>();
        int currentDay = -1;
        if (out != null) {
            Matcher m = Pattern.compile("Day\\s+(\\d+)").matcher(out);
            if (m.find()) {
                currentDay = Integer.parseInt(m.group(1));
            }
        }
        int bloodMoonInterval = 7;
        result.put("currentDay", currentDay);
        result.put("bloodMoonInterval", bloodMoonInterval);
        if (currentDay >= 0) {
            int nextDay = ((currentDay - 1) / bloodMoonInterval + 1) * bloodMoonInterval;
            int daysUntil = nextDay - currentDay;
            result.put("nextBloodMoonDay", nextDay);
            result.put("daysUntilBloodMoon", daysUntil);
            result.put("isBloodMoonToday", daysUntil == 0);
        } else {
            result.put("raw", out);
        }
        return result;
    }

    // ============= DTO =============

    public static class PlayerEntry {
        private Long entityId;
        private String playerId;
        private String playerName;
        private Integer level;

        public Long getEntityId() { return entityId; }
        public void setEntityId(Long entityId) { this.entityId = entityId; }
        public String getPlayerId() { return playerId; }
        public void setPlayerId(String playerId) { this.playerId = playerId; }
        public String getPlayerName() { return playerName; }
        public void setPlayerName(String playerName) { this.playerName = playerName; }
        public Integer getLevel() { return level; }
        public void setLevel(Integer level) { this.level = level; }
    }
}
