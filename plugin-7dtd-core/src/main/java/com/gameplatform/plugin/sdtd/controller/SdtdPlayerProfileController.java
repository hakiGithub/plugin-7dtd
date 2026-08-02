package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.sdtd.extension.SdtdPlayerProfile;
import com.gameplatform.plugin.sdtd.extension.SdtdPlayerProfileSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * M3 玩家管理 - 玩家档案 CRUD(ADR-0001)。
 * <p>
 * name = SteamID(全局唯一),便于按 SteamID 查询、与 modlet 事件关联、与经济账户对齐。
 * 在线时长由 modlet 上报的进出事件触发累加(见 {@code SdtdEventIngestController}),
 * 此处额外提供 {@code POST /players/{steamId}/playtime} 手动补偿接口。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/players")
public class SdtdPlayerProfileController {

    private final ExtensionClient client;

    @Autowired
    public SdtdPlayerProfileController(ExtensionClient client) {
        this.client = client;
    }

    /** 列出全部玩家档案 */
    @GetMapping
    public ResponseEntity<List<SdtdPlayerProfile>> list() {
        return ResponseEntity.ok(client.list(SdtdPlayerProfile.class, ListOptions.builder().build()));
    }

    /** 按 SteamID 查询单个档案 */
    @GetMapping("/{steamId}")
    public ResponseEntity<SdtdPlayerProfile> get(@PathVariable String steamId) {
        return client.get(SdtdPlayerProfile.class, steamId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** 创建玩家档案(name = steamId) */
    @PostMapping
    public ResponseEntity<SdtdPlayerProfile> create(@RequestBody SdtdPlayerProfileSpec spec) {
        if (spec.getSteamId() == null || spec.getSteamId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        SdtdPlayerProfile profile = SdtdPlayerProfile.builder()
                .name(spec.getSteamId())
                .status("ACTIVE")
                .spec(spec)
                .build();
        client.create(profile);
        return ResponseEntity.ok(
                client.get(SdtdPlayerProfile.class, spec.getSteamId()).orElse(profile));
    }

    /** 更新档案(需带 version 乐观锁) */
    @PutMapping("/{steamId}")
    public ResponseEntity<SdtdPlayerProfile> update(@PathVariable String steamId,
                                                    @RequestBody UpdateRequest req) {
        Optional<SdtdPlayerProfile> opt = client.get(SdtdPlayerProfile.class, steamId);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        SdtdPlayerProfile existing = opt.get();
        SdtdPlayerProfile toUpdate = SdtdPlayerProfile.builder()
                .id(existing.getId())
                .name(steamId)
                .status(existing.getStatus())
                .version(req.getVersion() != null ? req.getVersion() : existing.getVersion())
                .spec(req.getSpec())
                .build();
        client.update(toUpdate);
        return ResponseEntity.ok(
                client.get(SdtdPlayerProfile.class, steamId).orElse(toUpdate));
    }

    /** 删除档案 */
    @DeleteMapping("/{steamId}")
    public ResponseEntity<Void> delete(@PathVariable String steamId) {
        try {
            client.delete(SdtdPlayerProfile.class, steamId);
            return ResponseEntity.noContent().build();
        } catch (ExtensionNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** 累计在线时长(秒),用于 modlet 进出事件补偿或手动修正 */
    @PostMapping("/{steamId}/playtime")
    public ResponseEntity<SdtdPlayerProfile> addPlaytime(@PathVariable String steamId,
                                                         @RequestBody PlaytimeRequest req) {
        Optional<SdtdPlayerProfile> opt = client.get(SdtdPlayerProfile.class, steamId);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        SdtdPlayerProfile existing = opt.get();
        SdtdPlayerProfileSpec spec = existing.getSpec();
        long current = spec.getTotalPlaytimeSeconds() == null ? 0L : spec.getTotalPlaytimeSeconds();
        long add = req.getSeconds() == null ? 0L : req.getSeconds();
        spec.setTotalPlaytimeSeconds(current + add);
        SdtdPlayerProfile toUpdate = SdtdPlayerProfile.builder()
                .id(existing.getId())
                .name(steamId)
                .status(existing.getStatus())
                .version(existing.getVersion())
                .spec(spec)
                .build();
        client.update(toUpdate);
        return ResponseEntity.ok(
                client.get(SdtdPlayerProfile.class, steamId).orElse(toUpdate));
    }

    // ============= 请求体 =============

    public static class UpdateRequest {
        private Long version;
        private SdtdPlayerProfileSpec spec;

        public Long getVersion() { return version; }
        public void setVersion(Long version) { this.version = version; }
        public SdtdPlayerProfileSpec getSpec() { return spec; }
        public void setSpec(SdtdPlayerProfileSpec spec) { this.spec = spec; }
    }

    public static class PlaytimeRequest {
        private Long seconds;

        public Long getSeconds() { return seconds; }
        public void setSeconds(Long seconds) { this.seconds = seconds; }
    }
}
