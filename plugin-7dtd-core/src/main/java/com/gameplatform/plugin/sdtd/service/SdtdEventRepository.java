package com.gameplatform.plugin.sdtd.service;

import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.extension.ListOptions;
import com.gameplatform.plugin.sdtd.extension.SdtdChatLog;
import com.gameplatform.plugin.sdtd.extension.SdtdJoinLeaveLog;
import com.gameplatform.plugin.sdtd.extension.SdtdKillDeathLog;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 事件仓储：modlet 上报事件的入库与查询（ADR-0003）
 * <p>
 * 事件资源 name 无业务含义（雪花 id 已唯一），用 UUID 保证同表 name 唯一约束；
 * 查询固定 newest-first（ListOptions 仅支持升序，用 count+offset 取尾部窗口后反转）。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class SdtdEventRepository {

    private static final String EQ = "=";
    private static final int MAX_LIMIT = 500;

    private final ExtensionClient extensionClient;

    public void saveChat(SdtdSpecs.ChatLog spec) {
        SdtdChatLog log = new SdtdChatLog();
        log.setName("chat-" + UUID.randomUUID());
        log.setSpec(spec);
        extensionClient.create(log);
    }

    public void saveJoinLeave(SdtdSpecs.JoinLeaveLog spec) {
        SdtdJoinLeaveLog log = new SdtdJoinLeaveLog();
        log.setName("joinleave-" + UUID.randomUUID());
        log.setSpec(spec);
        extensionClient.create(log);
    }

    public void saveKillDeath(SdtdSpecs.KillDeathLog spec) {
        SdtdKillDeathLog log = new SdtdKillDeathLog();
        log.setName("killdeath-" + UUID.randomUUID());
        log.setSpec(spec);
        extensionClient.create(log);
    }

    /** 查询聊天事件（指定实例，最新在前） */
    public List<SdtdChatLog> listChat(Long instanceId, long limit) {
        int cap = cap(limit);
        long total = extensionClient.count(SdtdChatLog.class, chatOpts(instanceId, cap, 0));
        List<SdtdChatLog> rows = extensionClient.list(SdtdChatLog.class,
                chatOpts(instanceId, cap, offset(total, cap)));
        Collections.reverse(rows);
        return rows;
    }

    /** 查询进出事件（可按事件类型 JOIN/LEAVE 过滤，最新在前） */
    public List<SdtdJoinLeaveLog> listJoinLeave(Long instanceId, String eventType, long limit) {
        int cap = cap(limit);
        long total = extensionClient.count(SdtdJoinLeaveLog.class, joinLeaveOpts(instanceId, eventType, cap, 0));
        List<SdtdJoinLeaveLog> rows = extensionClient.list(SdtdJoinLeaveLog.class,
                joinLeaveOpts(instanceId, eventType, cap, offset(total, cap)));
        Collections.reverse(rows);
        return rows;
    }

    /** 查询击杀/死亡事件（最新在前） */
    public List<SdtdKillDeathLog> listKillDeath(Long instanceId, long limit) {
        int cap = cap(limit);
        long total = extensionClient.count(SdtdKillDeathLog.class, killDeathOpts(instanceId, cap, 0));
        List<SdtdKillDeathLog> rows = extensionClient.list(SdtdKillDeathLog.class,
                killDeathOpts(instanceId, cap, offset(total, cap)));
        Collections.reverse(rows);
        return rows;
    }

    private int cap(long limit) {
        return (int) Math.min(Math.max(limit, 1), MAX_LIMIT);
    }

    private int offset(long total, int cap) {
        return (int) Math.max(0, total - cap);
    }

    private ListOptions chatOpts(Long instanceId, int limit, int offset) {
        return ListOptions.builder()
                .specFilter("$.instanceId", EQ, instanceId)
                .limit(limit)
                .offset(offset)
                .build();
    }

    private ListOptions joinLeaveOpts(Long instanceId, String eventType, int limit, int offset) {
        ListOptions.Builder builder = ListOptions.builder()
                .specFilter("$.instanceId", EQ, instanceId)
                .limit(limit)
                .offset(offset);
        if (eventType != null && !eventType.isBlank()) {
            builder.specFilter("$.eventType", EQ, eventType);
        }
        return builder.build();
    }

    private ListOptions killDeathOpts(Long instanceId, int limit, int offset) {
        return ListOptions.builder()
                .specFilter("$.instanceId", EQ, instanceId)
                .limit(limit)
                .offset(offset)
                .build();
    }
}
