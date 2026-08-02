package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.InstanceQueryService;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.sdtd.extension.SdtdWhitelistEntry;
import com.gameplatform.plugin.sdtd.extension.SdtdWhitelistEntrySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * M3 玩家管理 - 白名单条目 CRUD + RCON whitelist(ADR-0001 / ADR-0007)。
 * <p>
 * name = SteamID。服务器侧白名单通过 RCON {@code whitelist} 命令维护。
 * 命令格式: {@code whitelist add <steamid>} / {@code whitelist remove <steamid>}
 * (TODO: 接入后校准 7dtd 版本差异)
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/players/whitelist")
public class SdtdWhitelistEntryController {

    private final ExtensionClient client;
    private final InstanceQueryService instanceQueryService;

    @Autowired
    public SdtdWhitelistEntryController(ExtensionClient client, InstanceQueryService instanceQueryService) {
        this.client = client;
        this.instanceQueryService = instanceQueryService;
    }

    @GetMapping
    public ResponseEntity<List<SdtdWhitelistEntry>> list() {
        return ResponseEntity.ok(client.list(SdtdWhitelistEntry.class, ListOptions.builder().build()));
    }

    @GetMapping("/{steamId}")
    public ResponseEntity<SdtdWhitelistEntry> get(@PathVariable String steamId) {
        return client.get(SdtdWhitelistEntry.class, steamId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody WhitelistCreateRequest req) {
        SdtdWhitelistEntrySpec spec = req.getSpec();
        if (spec == null || spec.getSteamId() == null || spec.getSteamId().isBlank()) {
            return ResponseEntity.badRequest().body("steamId required");
        }
        if (spec.getAddedAt() == null) spec.setAddedAt(System.currentTimeMillis());
        SdtdWhitelistEntry entry = SdtdWhitelistEntry.builder()
                .name(spec.getSteamId())
                .status("ACTIVE")
                .spec(spec)
                .build();
        client.create(entry);
        SdtdWhitelistEntry saved = client.get(SdtdWhitelistEntry.class, spec.getSteamId()).orElse(entry);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("entry", saved);
        if (Boolean.TRUE.equals(req.getApply()) && req.getInstanceId() != null) {
            result.put("rcon", exec(req.getInstanceId(), "whitelist add " + spec.getSteamId()));
        }
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{steamId}")
    public ResponseEntity<SdtdWhitelistEntry> update(@PathVariable String steamId,
                                                     @RequestBody WhitelistUpdateRequest req) {
        Optional<SdtdWhitelistEntry> opt = client.get(SdtdWhitelistEntry.class, steamId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        SdtdWhitelistEntry existing = opt.get();
        SdtdWhitelistEntry toUpdate = SdtdWhitelistEntry.builder()
                .id(existing.getId())
                .name(steamId)
                .status(existing.getStatus())
                .version(req.getVersion() != null ? req.getVersion() : existing.getVersion())
                .spec(req.getSpec())
                .build();
        client.update(toUpdate);
        return ResponseEntity.ok(client.get(SdtdWhitelistEntry.class, steamId).orElse(toUpdate));
    }

    @DeleteMapping("/{steamId}")
    public ResponseEntity<?> delete(@PathVariable String steamId,
                                    @RequestParam(required = false) Long instanceId,
                                    @RequestParam(defaultValue = "false") boolean remove) {
        Optional<SdtdWhitelistEntry> opt = client.get(SdtdWhitelistEntry.class, steamId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Map<String, Object> result = new LinkedHashMap<>();
        if (remove && instanceId != null) {
            result.put("rcon", exec(instanceId, "whitelist remove " + steamId));
        }
        try {
            client.delete(SdtdWhitelistEntry.class, steamId);
            result.put("deleted", true);
        } catch (ExtensionNotFoundException e) {
            result.put("deleted", false);
        }
        return ResponseEntity.ok(result);
    }

    /** 主动对实例执行 RCON whitelist add(不持久化) */
    @PostMapping("/execute-add")
    public ResponseEntity<Map<String, Object>> executeAdd(@RequestBody WhitelistExecuteRequest req) {
        if (req.getInstanceId() == null || req.getSteamId() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(exec(req.getInstanceId(), "whitelist add " + req.getSteamId()));
    }

    /** 主动对实例执行 RCON whitelist remove(不持久化) */
    @PostMapping("/execute-remove")
    public ResponseEntity<Map<String, Object>> executeRemove(@RequestBody WhitelistExecuteRequest req) {
        if (req.getInstanceId() == null || req.getSteamId() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(exec(req.getInstanceId(), "whitelist remove " + req.getSteamId()));
    }

    private Map<String, Object> exec(Long instanceId, String command) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("command", command);
        try {
            m.put("output", instanceQueryService.executeCommand(instanceId, command));
            m.put("success", true);
        } catch (Exception e) {
            m.put("success", false);
            m.put("error", e.getMessage());
        }
        return m;
    }

    // ============= 请求体 =============

    public static class WhitelistCreateRequest {
        private SdtdWhitelistEntrySpec spec;
        private Long instanceId;
        private Boolean apply;

        public SdtdWhitelistEntrySpec getSpec() { return spec; }
        public void setSpec(SdtdWhitelistEntrySpec spec) { this.spec = spec; }
        public Long getInstanceId() { return instanceId; }
        public void setInstanceId(Long instanceId) { this.instanceId = instanceId; }
        public Boolean getApply() { return apply; }
        public void setApply(Boolean apply) { this.apply = apply; }
    }

    public static class WhitelistUpdateRequest {
        private Long version;
        private SdtdWhitelistEntrySpec spec;

        public Long getVersion() { return version; }
        public void setVersion(Long version) { this.version = version; }
        public SdtdWhitelistEntrySpec getSpec() { return spec; }
        public void setSpec(SdtdWhitelistEntrySpec spec) { this.spec = spec; }
    }

    public static class WhitelistExecuteRequest {
        private Long instanceId;
        private String steamId;

        public Long getInstanceId() { return instanceId; }
        public void setInstanceId(Long instanceId) { this.instanceId = instanceId; }
        public String getSteamId() { return steamId; }
        public void setSteamId(String steamId) { this.steamId = steamId; }
    }
}
