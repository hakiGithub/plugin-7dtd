package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.extension.event.SdtdChatLogSpec;
import com.gameplatform.plugin.sdtd.extension.event.SdtdJoinLeaveLogSpec;
import com.gameplatform.plugin.sdtd.extension.event.SdtdKillDeathLogSpec;
import com.gameplatform.plugin.sdtd.repository.SdtdEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * CSMM modlet 事件上报入口 (ADR-0002)。
 * <p>
 * 7dtd 服务器安装 CSMM modlet 后,modlet 通过 HTTP 把玩家聊天/进出/击杀事件推给本端点,
 * 由 {@link SdtdEventRepository} 落库 (ext_plugin-sdtd_* 表)。
 * </p>
 * <p>
 * <b>协议容错</b>: 接受扁平 JSON ({@code {type, instanceId, playerId, message, ...}})
 * 或嵌套 {@code {type, instanceId, data:{...}}} 两种形态。
 * 当前字段映射为基于 CSMM 通用结构的<b>推测实现</b>,待核对 CSMM modlet 源码后校准
 * (TODO: 校准 playerId/message 等确切字段名与枚举值)。
 * </p>
 *
 * <p>事件类型: {@code CHAT} / {@code JOIN} / {@code LEAVE} / {@code KILL} / {@code DEATH}</p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/events")
@RequiredArgsConstructor
public class SdtdEventIngestController {

    private final SdtdEventRepository eventRepository;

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
            case "CHAT":
                eventRepository.saveChat(toChatSpec(instanceId, data));
                break;
            case "JOIN":
                eventRepository.saveJoinLeave(toJoinLeaveSpec(instanceId, data, "JOIN"));
                break;
            case "LEAVE":
                eventRepository.saveJoinLeave(toJoinLeaveSpec(instanceId, data, "LEAVE"));
                break;
            case "KILL":
                eventRepository.saveKillDeath(toKillDeathSpec(instanceId, data, false));
                break;
            case "DEATH":
                eventRepository.saveKillDeath(toKillDeathSpec(instanceId, data, true));
                break;
            default:
                throw new IllegalArgumentException("unknown event type: " + type);
        }
        return Result.success();
    }

    // ============ 映射 (推测字段, 待 CSMM modlet 校准) ============

    private SdtdChatLogSpec toChatSpec(Long instanceId, Map<String, Object> d) {
        return SdtdChatLogSpec.builder()
                .instanceId(instanceId)
                .playerId(str(d.get("playerId")))
                .playerName(str(d.get("playerName")))
                .message(str(d.get("message")))
                .channel(str(d.get("channel")))
                .gameTimestamp(num(d.get("gameTimestamp")))
                .build();
    }

    private SdtdJoinLeaveLogSpec toJoinLeaveSpec(Long instanceId, Map<String, Object> d, String eventType) {
        return SdtdJoinLeaveLogSpec.builder()
                .instanceId(instanceId)
                .playerId(str(d.get("playerId")))
                .playerName(str(d.get("playerName")))
                .eventType(eventType)
                .reason(str(d.get("reason")))
                .gameTimestamp(num(d.get("gameTimestamp")))
                .build();
    }

    private SdtdKillDeathLogSpec toKillDeathSpec(Long instanceId, Map<String, Object> d, boolean suicide) {
        return SdtdKillDeathLogSpec.builder()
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

    // ============ 安全取值 ============

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static Long num(Object v) {
        if (v == null) return null;
        if (v instanceof Long) return (Long) v;
        if (v instanceof Integer) return ((Integer) v).longValue();
        if (v instanceof Double) return ((Double) v).longValue();
        if (v instanceof String) {
            try {
                return Long.parseLong(((String) v).trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
