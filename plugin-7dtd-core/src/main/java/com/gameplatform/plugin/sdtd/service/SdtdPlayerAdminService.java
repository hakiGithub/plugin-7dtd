package com.gameplatform.plugin.sdtd.service;

import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.extension.ListOptions;
import com.gameplatform.plugin.sdtd.extension.SdtdBanRecord;
import com.gameplatform.plugin.sdtd.extension.SdtdWhitelistEntry;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 玩家管理服务：踢出/封禁/解封（游戏命令 + 记录落库）与白名单记录维护
 * <p>
 * 游戏命令格式（A21）：kick &lt;name&gt; &lt;reason&gt;；ban add &lt;id&gt; &lt;minutes&gt; &lt;reason&gt;
 * （minutes=0 永久）；ban remove &lt;id&gt;。真实输出格式待接真实服务器校准（ADR-0003 后置项）。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SdtdPlayerAdminService {

    private final SdtdCommandService commandService;
    private final ExtensionClient extensionClient;

    /** 踢出玩家 */
    public String kick(Long instanceId, String playerName, String reason) {
        return commandService.execute(instanceId,
                "kick " + playerName + (reason == null || reason.isBlank() ? "" : " " + reason));
    }

    /** 封禁玩家并落库（minutes=0 永久） */
    public SdtdBanRecord ban(Long instanceId, String steamId, String playerName,
                             long minutes, String reason, String bannedBy) {
        String output = commandService.execute(instanceId,
                "ban add " + steamId + " " + minutes + " " + (reason == null ? "" : reason));
        log.info("封禁玩家: instanceId={}, steamId={}, output={}", instanceId, steamId, output);

        SdtdBanRecord record = new SdtdBanRecord();
        record.setName("ban-" + instanceId + "-" + steamId + "-" + System.currentTimeMillis());
        record.setStatus("ACTIVE");
        record.setSpec(SdtdSpecs.BanRecord.builder()
                .instanceId(instanceId)
                .steamId(steamId)
                .playerName(playerName)
                .reason(reason)
                .minutes(minutes)
                .bannedBy(bannedBy)
                .bannedAt(System.currentTimeMillis())
                .build());
        extensionClient.create(record);
        return record;
    }

    /** 解封：执行游戏命令并关闭落库记录 */
    public String unban(String recordId) {
        SdtdBanRecord record = extensionClient.getById(SdtdBanRecord.class, recordId)
                .orElseThrow(() -> new IllegalArgumentException("封禁记录不存在: " + recordId));
        String output = null;
        Long instanceId = record.getSpec().getInstanceId();
        String steamId = record.getSpec().getSteamId();
        if (instanceId != null && steamId != null) {
            output = commandService.execute(instanceId, "ban remove " + steamId);
        }
        record.setStatus("REVOKED");
        record.getSpec().setUnbannedAt(System.currentTimeMillis());
        extensionClient.update(record);
        return output;
    }

    /** 封禁记录列表（可按实例过滤，最新在前） */
    public List<SdtdBanRecord> listBans(Long instanceId) {
        if (instanceId == null) {
            return extensionClient.listAll(SdtdBanRecord.class);
        }
        ListOptions opts = ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .build();
        return extensionClient.list(SdtdBanRecord.class, opts);
    }

    /** 新增白名单条目 */
    public SdtdWhitelistEntry addWhitelist(Long instanceId, String steamId, String playerName,
                                           String note, String addedBy) {
        Optional<SdtdWhitelistEntry> existing = extensionClient.get(SdtdWhitelistEntry.class,
                whitelistName(instanceId, steamId));
        if (existing.isPresent()) {
            throw new IllegalArgumentException("白名单条目已存在: " + steamId);
        }
        SdtdWhitelistEntry entry = new SdtdWhitelistEntry();
        entry.setName(whitelistName(instanceId, steamId));
        entry.setStatus("ACTIVE");
        entry.setSpec(SdtdSpecs.WhitelistEntry.builder()
                .instanceId(instanceId)
                .steamId(steamId)
                .playerName(playerName)
                .note(note)
                .addedBy(addedBy)
                .addedAt(System.currentTimeMillis())
                .build());
        extensionClient.create(entry);
        return entry;
    }

    /** 删除白名单条目 */
    public void removeWhitelist(Long instanceId, String steamId) {
        extensionClient.delete(SdtdWhitelistEntry.class, whitelistName(instanceId, steamId));
    }

    /** 白名单列表（可按实例过滤） */
    public List<SdtdWhitelistEntry> listWhitelist(Long instanceId) {
        if (instanceId == null) {
            return extensionClient.listAll(SdtdWhitelistEntry.class);
        }
        ListOptions opts = ListOptions.builder()
                .specFilter("$.instanceId", "=", instanceId)
                .build();
        return extensionClient.list(SdtdWhitelistEntry.class, opts);
    }

    private String whitelistName(Long instanceId, String steamId) {
        return "wl-" + instanceId + "-" + steamId;
    }
}
