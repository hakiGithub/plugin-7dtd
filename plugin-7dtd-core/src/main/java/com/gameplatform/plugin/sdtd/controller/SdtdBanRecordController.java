package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.InstanceQueryService;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.sdtd.extension.SdtdBanRecord;
import com.gameplatform.plugin.sdtd.extension.SdtdBanRecordSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * M3 玩家管理 - 封禁记录 CRUD + RCON ban(ADR-0001 / ADR-0007)。
 * <p>
 * 业务数据(封禁记录)持久化到 {@link ExtensionClient}; 服务器侧封禁通过
 * RCON {@code ban} 命令执行(ADR-0007: RCON 透传宿主,不分级不审计)。
 * 两者解耦: 记录可先存,再点"应用到服务器"执行 RCON,或仅执行不存记录。
 * </p>
 * <p>
 * 命令格式依赖 7dtd 版本(TODO: 接入后校准):
 * {@code ban add <targetValue> <durationMinutes> <reason>} / {@code ban remove <targetValue>}
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/players/bans")
public class SdtdBanRecordController {

    private final ExtensionClient client;
    private final InstanceQueryService instanceQueryService;

    @Autowired
    public SdtdBanRecordController(ExtensionClient client, InstanceQueryService instanceQueryService) {
        this.client = client;
        this.instanceQueryService = instanceQueryService;
    }

    @GetMapping
    public ResponseEntity<List<SdtdBanRecord>> list() {
        return ResponseEntity.ok(client.list(SdtdBanRecord.class, ListOptions.builder().build()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SdtdBanRecord> get(@PathVariable String id) {
        return client.get(SdtdBanRecord.class, id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** 创建封禁记录; apply=true 时同步执行 RCON ban(需提供 instanceId) */
    @PostMapping
    public ResponseEntity<?> create(@RequestBody BanCreateRequest req) {
        SdtdBanRecordSpec spec = req.getSpec();
        if (spec == null || spec.getTargetValue() == null || spec.getTargetValue().isBlank()) {
            return ResponseEntity.badRequest().body("targetValue required");
        }
        if (spec.getBannedAt() == null) spec.setBannedAt(System.currentTimeMillis());
        SdtdBanRecord record = SdtdBanRecord.builder()
                .name(spec.getTargetValue())
                .status("ACTIVE")
                .spec(spec)
                .build();
        client.create(record);
        SdtdBanRecord saved = client.get(SdtdBanRecord.class, spec.getTargetValue()).orElse(record);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("record", saved);
        if (Boolean.TRUE.equals(req.getApply()) && req.getInstanceId() != null) {
            result.put("rcon", doBan(req.getInstanceId(), spec.getTargetValue(),
                    spec.getDurationSeconds(), spec.getReason()));
        }
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<SdtdBanRecord> update(@PathVariable String id,
                                                @RequestBody BanUpdateRequest req) {
        Optional<SdtdBanRecord> opt = client.get(SdtdBanRecord.class, id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        SdtdBanRecord existing = opt.get();
        SdtdBanRecord toUpdate = SdtdBanRecord.builder()
                .id(existing.getId())
                .name(existing.getName())
                .status(existing.getStatus())
                .version(req.getVersion() != null ? req.getVersion() : existing.getVersion())
                .spec(req.getSpec())
                .build();
        client.update(toUpdate);
        return ResponseEntity.ok(client.get(SdtdBanRecord.class, id).orElse(toUpdate));
    }

    /** 删除记录; unban=true 时同步执行 RCON ban remove */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id,
                                    @RequestParam(required = false) Long instanceId,
                                    @RequestParam(defaultValue = "false") boolean unban) {
        Optional<SdtdBanRecord> opt = client.get(SdtdBanRecord.class, id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        SdtdBanRecord existing = opt.get();
        Map<String, Object> result = new LinkedHashMap<>();
        if (unban && instanceId != null) {
            result.put("rcon", doUnban(instanceId, existing.getSpec().getTargetValue()));
        }
        try {
            client.delete(SdtdBanRecord.class, id);
            result.put("deleted", true);
        } catch (ExtensionNotFoundException e) {
            result.put("deleted", false);
        }
        return ResponseEntity.ok(result);
    }

    /** 主动对实例执行 RCON ban(不持久化) */
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> executeBan(@RequestBody BanExecuteRequest req) {
        if (req.getInstanceId() == null || req.getTargetValue() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(doBan(req.getInstanceId(), req.getTargetValue(),
                req.getDurationSeconds(), req.getReason()));
    }

    /** 主动对实例执行 RCON ban remove(不持久化) */
    @PostMapping("/execute-remove")
    public ResponseEntity<Map<String, Object>> executeUnban(@RequestBody BanExecuteRequest req) {
        if (req.getInstanceId() == null || req.getTargetValue() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(doUnban(req.getInstanceId(), req.getTargetValue()));
    }

    // ============= 内部 =============

    private Map<String, Object> doBan(Long instanceId, String target, Long durationSeconds, String reason) {
        long minutes = durationSeconds == null ? 0L : Math.max(0, (durationSeconds + 59) / 60);
        String cmd = String.format("ban add %s %d %s", target, minutes,
                reason == null ? "banned by admin" : reason);
        return exec(instanceId, cmd);
    }

    private Map<String, Object> doUnban(Long instanceId, String target) {
        return exec(instanceId, "ban remove " + target);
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

    public static class BanCreateRequest {
        private SdtdBanRecordSpec spec;
        private Long instanceId;
        private Boolean apply;

        public SdtdBanRecordSpec getSpec() { return spec; }
        public void setSpec(SdtdBanRecordSpec spec) { this.spec = spec; }
        public Long getInstanceId() { return instanceId; }
        public void setInstanceId(Long instanceId) { this.instanceId = instanceId; }
        public Boolean getApply() { return apply; }
        public void setApply(Boolean apply) { this.apply = apply; }
    }

    public static class BanUpdateRequest {
        private Long version;
        private SdtdBanRecordSpec spec;

        public Long getVersion() { return version; }
        public void setVersion(Long version) { this.version = version; }
        public SdtdBanRecordSpec getSpec() { return spec; }
        public void setSpec(SdtdBanRecordSpec spec) { this.spec = spec; }
    }

    public static class BanExecuteRequest {
        private Long instanceId;
        private String targetValue;
        private Long durationSeconds;
        private String reason;

        public Long getInstanceId() { return instanceId; }
        public void setInstanceId(Long instanceId) { this.instanceId = instanceId; }
        public String getTargetValue() { return targetValue; }
        public void setTargetValue(String targetValue) { this.targetValue = targetValue; }
        public Long getDurationSeconds() { return durationSeconds; }
        public void setDurationSeconds(Long durationSeconds) { this.durationSeconds = durationSeconds; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }
}
