package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import com.gameplatform.plugin.sdtd.extension.SdtdChatLog;
import com.gameplatform.plugin.sdtd.extension.SdtdJoinLeaveLog;
import com.gameplatform.plugin.sdtd.extension.SdtdKillDeathLog;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;
import com.gameplatform.plugin.sdtd.service.SdtdEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 事件接口：modlet 上报（ADR-0003 协议）与查询
 * <p>
 * 上报协议沿用旧实现验证过的 CSMM modlet 契约：接受扁平 JSON
 * （{type, instanceId, playerId, message, ...}）或嵌套 {type, instanceId, data:{...}}。
 * 事件类型：CHAT / JOIN / LEAVE / KILL / DEATH。字段名待真实 modlet 校准。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@RestController
@RequestMapping(SdtdConstants.API_PREFIX + "/events")
@RequiredArgsConstructor
public class SdtdEventController {

    private final SdtdEventRepository eventRepository;

    // ============ 查询 ============

    @GetMapping("/chat")
    public Result<List<SdtdChatLog>> chat(@RequestParam Long instanceId,
                                          @RequestParam(defaultValue = "100") int limit) {
        return Result.success(eventRepository.listChat(instanceId, limit));
    }

    @GetMapping("/join-leave")
    public Result<List<SdtdJoinLeaveLog>> joinLeave(@RequestParam Long instanceId,
                                                    @RequestParam(required = false) String eventType,
                                                    @RequestParam(defaultValue = "100") int limit) {
        return Result.success(eventRepository.listJoinLeave(instanceId, eventType, limit));
    }

    @GetMapping("/kill-death")
    public Result<List<SdtdKillDeathLog>> killDeath(@RequestParam Long instanceId,
                                                    @RequestParam(defaultValue = "100") int limit) {
        return Result.success(eventRepository.listKillDeath(instanceId, limit));
    }

    // ============ 上报（modlet 调用） ============

    @PostMapping("/ingest")
    public Result<Void> ingest(@RequestBody Map<String, Object> body) {
        String type = str(body.get("type"));
        Long instanceId = num(body.get("instanceId"));
        if (type == null || instanceId == null) {
            throw new IllegalArgumentException("event ingest requires 'type' and 'instanceId'");
        }
        // 兼容嵌套 data 与扁平两种 payload
        @SuppressWarnings("unchecked")
        Map<String, Object> data = body.get("data") instanceof Map
                ? (Map<String, Object>) body.get("data")
                : body;

        switch (type.toUpperCase()) {
            case "CHAT" -> eventRepository.saveChat(toChatSpec(instanceId, data));
            case "JOIN" -> eventRepository.saveJoinLeave(toJoinLeaveSpec(instanceId, data, "JOIN"));
            case "LEAVE" -> eventRepository.saveJoinLeave(toJoinLeaveSpec(instanceId, data, "LEAVE"));
            case "KILL" -> eventRepository.saveKillDeath(toKillDeathSpec(instanceId, data, false));
            case "DEATH" -> eventRepository.saveKillDeath(toKillDeathSpec(instanceId, data, true));
            default -> throw new IllegalArgumentException("unknown event type: " + type);
        }
        return Result.success();
    }

    // ============ 映射（字段名待真实 modlet 校准） ============

    private SdtdSpecs.ChatLog toChatSpec(Long instanceId, Map<String, Object> d) {
        return SdtdSpecs.ChatLog.builder()
                .instanceId(instanceId)
                .playerId(str(d.get("playerId")))
                .playerName(str(d.get("playerName")))
                .message(str(d.get("message")))
                .channel(str(d.get("channel")))
                .gameTimestamp(num(d.get("gameTimestamp")))
                .build();
    }

    private SdtdSpecs.JoinLeaveLog toJoinLeaveSpec(Long instanceId, Map<String, Object> d, String eventType) {
        return SdtdSpecs.JoinLeaveLog.builder()
                .instanceId(instanceId)
                .playerId(str(d.get("playerId")))
                .playerName(str(d.get("playerName")))
                .eventType(eventType)
                .reason(str(d.get("reason")))
                .gameTimestamp(num(d.get("gameTimestamp")))
                .build();
    }

    private SdtdSpecs.KillDeathLog toKillDeathSpec(Long instanceId, Map<String, Object> d, boolean suicide) {
        return SdtdSpecs.KillDeathLog.builder()
                .instanceId(instanceId)
                .killerId(str(d.get("killerId")))
                .killerName(str(d.get("killerName")))
                .victimId(str(d.get("victimId")))
                .victimName(str(d.get("victimName")))
                .weapon(str(d.get("weapon")))
                .damageType(str(d.get("damageType")))
                .suicide(suicide)
                .gameTimestamp(num(d.get("gameTimestamp")))
                .build();
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static Long num(Object v) {
        if (v == null) return null;
        if (v instanceof Long l) return l;
        if (v instanceof Integer i) return i.longValue();
        if (v instanceof Double d) return d.longValue();
        if (v instanceof String s) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
