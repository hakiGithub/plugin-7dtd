package com.gameplatform.plugin.sdtd.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import com.gameplatform.plugin.sdtd.extension.SdtdBanRecord;
import com.gameplatform.plugin.sdtd.extension.SdtdConnectionConfig;
import com.gameplatform.plugin.sdtd.extension.SdtdWhitelistEntry;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;
import com.gameplatform.plugin.sdtd.service.SdtdCommandService;
import com.gameplatform.plugin.sdtd.service.SdtdPlayerAdminService;
import com.gameplatform.plugin.sdtd.service.SdtdServerDataParser;
import com.gameplatform.plugin.sdtd.service.SdtdWebApiService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 玩家管理接口：在线玩家、连接配置、踢出/封禁/解封、封禁与白名单记录
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@RestController
@RequestMapping(SdtdConstants.API_PREFIX)
@RequiredArgsConstructor
public class SdtdPlayerController {

    private final SdtdWebApiService webApiService;
    private final SdtdCommandService commandService;
    private final SdtdServerDataParser parser;
    private final SdtdPlayerAdminService adminService;
    private final ExtensionClient extensionClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ============ 在线玩家 ============

    /**
     * 在线玩家列表：优先游戏 Web API（getplayerslocation，结构化含坐标），
     * 失败回退控制台 listplayers 文本解析
     */
    @GetMapping("/instances/{instanceId}/players")
    public Result<Map<String, Object>> players(@PathVariable long instanceId) {
        try {
            String body = webApiService.getPlayersLocation(instanceId);
            return Result.success(Map.of(
                    "source", "webapi",
                    "players", objectMapper.readValue(body, List.class)
            ));
        } catch (Exception e) {
            List<Map<String, String>> players =
                    parser.parseListPlayers(commandService.executeSilent(instanceId, "listplayers"));
            return Result.success(Map.of(
                    "source", "rcon",
                    "players", players
            ));
        }
    }

    // ============ 连接配置（游戏 Web API 端口与凭据，ADR-0002） ============

    @GetMapping("/instances/{instanceId}/connection-config")
    public Result<Map<String, Object>> connectionConfig(@PathVariable long instanceId) {
        SdtdWebApiService.ConnectionParams params = webApiService.resolveParams(instanceId);
        SdtdSpecs.ConnectionConfig saved = extensionClient
                .get(SdtdConnectionConfig.class, SdtdWebApiService.connectionConfigName(instanceId))
                .map(SdtdConnectionConfig::getSpec)
                .orElse(null);
        return Result.success(Map.of(
                "hostId", params.hostId(),
                "webPort", saved != null && saved.getWebPort() != null ? saved.getWebPort() : params.webPort(),
                "authName", saved != null && saved.getAuthName() != null ? saved.getAuthName() : "",
                "hasAuthToken", saved != null && saved.getAuthToken() != null && !saved.getAuthToken().isBlank(),
                "webDashboardUrl", saved != null && saved.getWebDashboardUrl() != null ? saved.getWebDashboardUrl() : ""
        ));
    }

    @PutMapping("/instances/{instanceId}/connection-config")
    public Result<Void> saveConnectionConfig(@PathVariable long instanceId,
                                             @RequestBody ConnectionConfigRequest request) {
        String name = SdtdWebApiService.connectionConfigName(instanceId);
        SdtdSpecs.ConnectionConfig spec = SdtdSpecs.ConnectionConfig.builder()
                .instanceId(instanceId)
                .webPort(request.getWebPort())
                .authName(request.getAuthName())
                .authToken(request.getAuthToken())
                .webDashboardUrl(request.getWebDashboardUrl())
                .build();
        SdtdConnectionConfig existing = extensionClient
                .get(SdtdConnectionConfig.class, name).orElse(null);
        if (existing != null) {
            existing.setSpec(spec);
            extensionClient.update(existing);
        } else {
            SdtdConnectionConfig config = new SdtdConnectionConfig();
            config.setName(name);
            config.setStatus("ACTIVE");
            config.setSpec(spec);
            extensionClient.create(config);
        }
        webApiService.invalidate(instanceId);
        return Result.success();
    }

    // ============ 管理操作 ============

    @PostMapping("/instances/{instanceId}/players/{playerName}/kick")
    public Result<String> kick(@PathVariable long instanceId, @PathVariable String playerName,
                               @RequestParam(required = false) String reason) {
        return Result.success(adminService.kick(instanceId, playerName, reason));
    }

    @PostMapping("/instances/{instanceId}/bans")
    public Result<SdtdBanRecord> ban(@PathVariable long instanceId, @RequestBody BanRequest request) {
        if (request.getSteamId() == null || request.getSteamId().isBlank()) {
            throw new IllegalArgumentException("steamId 不能为空");
        }
        return Result.success(adminService.ban(instanceId, request.getSteamId(),
                request.getPlayerName(),
                request.getMinutes() == null ? 0 : request.getMinutes(),
                request.getReason(), request.getBannedBy()));
    }

    @PostMapping("/bans/{recordId}/revoke")
    public Result<String> revokeBan(@PathVariable String recordId) {
        return Result.success(adminService.unban(recordId));
    }

    @GetMapping("/bans")
    public Result<List<SdtdBanRecord>> bans(@RequestParam(required = false) Long instanceId) {
        return Result.success(adminService.listBans(instanceId));
    }

    @GetMapping("/whitelist")
    public Result<List<SdtdWhitelistEntry>> whitelist(@RequestParam(required = false) Long instanceId) {
        return Result.success(adminService.listWhitelist(instanceId));
    }

    @PostMapping("/whitelist")
    public Result<SdtdWhitelistEntry> addWhitelist(@RequestBody WhitelistRequest request) {
        if (request.getInstanceId() == null || request.getSteamId() == null
                || request.getSteamId().isBlank()) {
            throw new IllegalArgumentException("instanceId 与 steamId 不能为空");
        }
        return Result.success(adminService.addWhitelist(request.getInstanceId(), request.getSteamId(),
                request.getPlayerName(), request.getNote(), request.getAddedBy()));
    }

    @DeleteMapping("/whitelist")
    public Result<Void> removeWhitelist(@RequestParam Long instanceId, @RequestParam String steamId) {
        adminService.removeWhitelist(instanceId, steamId);
        return Result.success();
    }

    // ============ 请求体 ============

    @Data
    public static class ConnectionConfigRequest {
        private Integer webPort;
        private String authName;
        private String authToken;
        private String webDashboardUrl;
    }

    @Data
    public static class BanRequest {
        private String steamId;
        private String playerName;
        private Long minutes;
        private String reason;
        private String bannedBy;
    }

    @Data
    public static class WhitelistRequest {
        private Long instanceId;
        private String steamId;
        private String playerName;
        private String note;
        private String addedBy;
    }
}
