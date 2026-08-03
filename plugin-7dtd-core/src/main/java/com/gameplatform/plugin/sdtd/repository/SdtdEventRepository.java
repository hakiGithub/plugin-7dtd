package com.gameplatform.plugin.sdtd.repository;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.extension.ListOptions;
import com.gameplatform.plugin.sdtd.extension.event.SdtdChatLog;
import com.gameplatform.plugin.sdtd.extension.event.SdtdChatLogSpec;
import com.gameplatform.plugin.sdtd.extension.event.SdtdJoinLeaveLog;
import com.gameplatform.plugin.sdtd.extension.event.SdtdJoinLeaveLogSpec;
import com.gameplatform.plugin.sdtd.extension.event.SdtdKillDeathLog;
import com.gameplatform.plugin.sdtd.extension.event.SdtdKillDeathLogSpec;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 七日杀事件存储 - 基于 {@code ExtensionClient} 的时序事件读写层。
 * <p>
 * 对应 ADR-0003 (事件存储分层)。本框架插件子容器<b>不暴露 JdbcTemplate/DataSource</b>,
 * 事件无法走自定义表,故采用 {@code @ExtensionModel(MODEL_ISOLATED)} 资源类,
 * 每个事件类型各占一张物理表 ({@code ext_plugin-sdtd_ChatLog} 等),
 * 与业务实体 (SHARED 表) 物理隔离。
 * </p>
 * <p>
 * 查询约定: {@code ListOptions.orderBy} 文档仅示升序,故"最近 N 条"用
 * {@code count + offset} 取窗口后内存反转,保证 newest-first。
 * </p>
 */
@Repository
public class SdtdEventRepository {

    private final ExtensionClient extensionClient;

    public SdtdEventRepository(ExtensionClient extensionClient) {
        this.extensionClient = extensionClient;
    }

    // ============ 写入 (追加) ============

    public void saveChat(SdtdChatLogSpec spec) {
        extensionClient.create(
                SdtdChatLog.builder().name(uuid()).status("ACTIVE").spec(spec).build());
    }

    public void saveJoinLeave(SdtdJoinLeaveLogSpec spec) {
        extensionClient.create(
                SdtdJoinLeaveLog.builder().name(uuid()).status("ACTIVE").spec(spec).build());
    }

    public void saveKillDeath(SdtdKillDeathLogSpec spec) {
        extensionClient.create(
                SdtdKillDeathLog.builder().name(uuid()).status("ACTIVE").spec(spec).build());
    }

    // ============ 最近 N 条 (newest-first) ============

    public List<SdtdChatLog> recentChat(Long instanceId, int limit) {
        return reverse(window(SdtdChatLog.class, instanceId, limit));
    }

    public List<SdtdJoinLeaveLog> recentJoinLeave(Long instanceId, int limit) {
        return reverse(window(SdtdJoinLeaveLog.class, instanceId, limit));
    }

    public List<SdtdKillDeathLog> recentKillDeath(Long instanceId, int limit) {
        return reverse(window(SdtdKillDeathLog.class, instanceId, limit));
    }

    // ============ 按玩家过滤 ============

    public List<SdtdChatLog> chatByPlayer(Long instanceId, String playerId, int limit) {
        return reverse(extensionClient.list(SdtdChatLog.class, ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .specFilter("$.playerId", "=", playerId)
                .orderBy("creation_timestamp").limit(limit).build()));
    }

    public List<SdtdJoinLeaveLog> joinLeaveByPlayer(Long instanceId, String playerId, int limit) {
        return reverse(extensionClient.list(SdtdJoinLeaveLog.class, ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .specFilter("$.playerId", "=", playerId)
                .orderBy("creation_timestamp").limit(limit).build()));
    }

    public List<SdtdKillDeathLog> killDeathByPlayer(Long instanceId, String playerId, int limit) {
        // v1: 按受害者过滤 (ListOptions 不支持 OR,杀手视角查询后续可扩展)
        return reverse(extensionClient.list(SdtdKillDeathLog.class, ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .specFilter("$.victimId", "=", playerId)
                .orderBy("creation_timestamp").limit(limit).build()));
    }

    // ============ 按时间窗 (since) ============

    public List<SdtdChatLog> chatSince(Long instanceId, long sinceTs, int limit) {
        return reverse(extensionClient.list(SdtdChatLog.class, ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .createdAfter(sinceTs)
                .orderBy("creation_timestamp").limit(limit).build()));
    }

    public List<SdtdJoinLeaveLog> joinLeaveSince(Long instanceId, long sinceTs, int limit) {
        return reverse(extensionClient.list(SdtdJoinLeaveLog.class, ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .createdAfter(sinceTs)
                .orderBy("creation_timestamp").limit(limit).build()));
    }

    public List<SdtdKillDeathLog> killDeathSince(Long instanceId, long sinceTs, int limit) {
        return reverse(extensionClient.list(SdtdKillDeathLog.class, ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .createdAfter(sinceTs)
                .orderBy("creation_timestamp").limit(limit).build()));
    }

    // ============ 内部工具 ============

    /** 取某实例的最近 limit 条 (升序窗口 + 内存反转 → newest-first) */
    private <T extends AbstractExtension<?>> List<T> window(Class<T> cls, Long instanceId, int limit) {
        long total = extensionClient.count(cls,
                ListOptions.builder().specFilter("$.instanceId", "=", instanceId).build());
        long offset = Math.max(0, total - limit);
        return extensionClient.list(cls, ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .orderBy("creation_timestamp").offset((int) offset).limit(limit).build());
    }

    private <T> List<T> reverse(List<T> list) {
        Collections.reverse(list);
        return list;
    }

    private String uuid() {
        return UUID.randomUUID().toString();
    }
}
