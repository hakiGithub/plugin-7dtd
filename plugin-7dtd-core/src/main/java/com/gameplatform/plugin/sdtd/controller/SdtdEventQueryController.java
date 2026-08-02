package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.sdtd.extension.event.SdtdChatLog;
import com.gameplatform.plugin.sdtd.extension.event.SdtdJoinLeaveLog;
import com.gameplatform.plugin.sdtd.extension.event.SdtdKillDeathLog;
import com.gameplatform.plugin.sdtd.repository.SdtdEventRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * M3 玩家行为追踪 - 事件查询接口(ADR-0001 / ADR-0003)。
 * <p>
 * 数据来自 CSMM modlet HTTP 上报({@code SdtdEventIngestController}),
 * 经 {@link SdtdEventRepository} 读取。支持按玩家/按时间窗/最近 N 三种查询。
 * 字段映射仍为推测实现,需核对 CSMM modlet 源码校准(ADR-0002)。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/events")
public class SdtdEventQueryController {

    private static final int MAX_LIMIT = 1000;

    private final SdtdEventRepository repo;

    @Autowired
    public SdtdEventQueryController(SdtdEventRepository repo) {
        this.repo = repo;
    }

    /** 聊天日志: ?instanceId=&playerId=&since=&limit= */
    @GetMapping("/chat")
    public ResponseEntity<List<SdtdChatLog>> chat(@RequestParam Long instanceId,
                                                  @RequestParam(required = false) String playerId,
                                                  @RequestParam(required = false) Long since,
                                                  @RequestParam(defaultValue = "100") int limit) {
        int lim = clamp(limit);
        if (playerId != null) return ResponseEntity.ok(repo.chatByPlayer(instanceId, playerId, lim));
        if (since != null) return ResponseEntity.ok(repo.chatSince(instanceId, since, lim));
        return ResponseEntity.ok(repo.recentChat(instanceId, lim));
    }

    /** 进出日志: ?instanceId=&playerId=&since=&limit= */
    @GetMapping("/join-leave")
    public ResponseEntity<List<SdtdJoinLeaveLog>> joinLeave(@RequestParam Long instanceId,
                                                            @RequestParam(required = false) String playerId,
                                                            @RequestParam(required = false) Long since,
                                                            @RequestParam(defaultValue = "100") int limit) {
        int lim = clamp(limit);
        if (playerId != null) return ResponseEntity.ok(repo.joinLeaveByPlayer(instanceId, playerId, lim));
        if (since != null) return ResponseEntity.ok(repo.joinLeaveSince(instanceId, since, lim));
        return ResponseEntity.ok(repo.recentJoinLeave(instanceId, lim));
    }

    /** 击杀/死亡日志: ?instanceId=&playerId=&since=&limit= */
    @GetMapping("/kill-death")
    public ResponseEntity<List<SdtdKillDeathLog>> killDeath(@RequestParam Long instanceId,
                                                             @RequestParam(required = false) String playerId,
                                                             @RequestParam(required = false) Long since,
                                                             @RequestParam(defaultValue = "100") int limit) {
        int lim = clamp(limit);
        if (playerId != null) return ResponseEntity.ok(repo.killDeathByPlayer(instanceId, playerId, lim));
        if (since != null) return ResponseEntity.ok(repo.killDeathSince(instanceId, since, lim));
        return ResponseEntity.ok(repo.recentKillDeath(instanceId, lim));
    }

    private int clamp(int limit) {
        return Math.max(1, Math.min(MAX_LIMIT, limit));
    }
}
