package com.gameplatform.plugin.sdtd.service;

import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import com.gameplatform.plugin.sdtd.extension.SdtdConnectionConfig;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;
import com.gameplatform.plugin.service.InstanceQueryService;
import com.gameplatform.plugin.service.SshTunnelService;
import com.gameplatform.vo.InstanceVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 游戏 Web API 客户端（ADR-0002 混合通信基线的结构化数据面）
 * <p>
 * 经 {@link SshTunnelService} 建立主机回环隧道到游戏 WebDashboard 端口
 * （平台端口声明 rcon: 8081），以 HTTP Basic（authName/authToken）调用
 * Alloc's Server Fixes 提供的 Web API。
 * <p>
 * 隧道句柄按 (hostId, port) 缓存复用（去重键含 pluginId，同插件重复 open 会叠加引用计数，
 * 因此句柄必须缓存而非反复 open）；实例更新/删除时失效。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SdtdWebApiService implements DisposableBean {

    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(10);

    private final InstanceQueryService instanceQueryService;
    private final SshTunnelService sshTunnelService;
    private final ExtensionClient extensionClient;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(HTTP_TIMEOUT)
            .build();

    /** 缓存的隧道句柄：key = hostId:port */
    private final Map<String, SshTunnelService.TunnelHandle> tunnels = new ConcurrentHashMap<>();

    /**
     * 在游戏控制台执行命令（经 Web API），返回原始输出
     */
    public String executeConsoleCommand(Long instanceId, String command) {
        String query = "command=" + URLEncoder.encode(command, StandardCharsets.UTF_8);
        return call(instanceId, "/api/executeconsolecommand", query);
    }

    /** 服务器信息（版本/在线数等） */
    public String getServersInfo(Long instanceId) {
        return call(instanceId, "/api/getserversinfo", null);
    }

    /** 在线玩家位置 */
    public String getPlayersLocation(Long instanceId) {
        return call(instanceId, "/api/getplayerslocation", null);
    }

    /** 服务器性能数据（FPS 等） */
    public String getStats(Long instanceId) {
        return call(instanceId, "/api/getstats", null);
    }

    /** 游戏日志分页 */
    public String getLog(Long instanceId, String filter, int page) {
        StringBuilder query = new StringBuilder();
        if (filter != null && !filter.isBlank()) {
            query.append("filter=").append(URLEncoder.encode(filter, StandardCharsets.UTF_8)).append('&');
        }
        query.append("pagenr=").append(page);
        return call(instanceId, "/api/getlog", query.toString());
    }

    /** 实例更新后失效隧道缓存（配置变更后下次调用重建） */
    public void invalidate(Long instanceId) {
        tunnels.values().forEach(sshTunnelService::close);
        tunnels.clear();
    }

    /**
     * 组装连接参数：优先取已保存的 SdtdConnectionConfig，缺省从实例 portConfig.rcon 推导端口
     */
    public ConnectionParams resolveParams(Long instanceId) {
        InstanceVO vo = instanceQueryService.getInstanceById(instanceId);
        if (vo == null) {
            throw new IllegalArgumentException("实例不存在: " + instanceId);
        }
        if (vo.getHostId() == null) {
            throw new IllegalArgumentException("实例缺少主机信息，无法建立隧道");
        }
        Optional<SdtdConnectionConfig> saved =
                extensionClient.get(SdtdConnectionConfig.class, connectionConfigName(instanceId));
        int webPort = saved.map(SdtdConnectionConfig::getSpec)
                .map(SdtdSpecs.ConnectionConfig::getWebPort)
                .filter(p -> p != null && p > 0)
                .orElseGet(() -> defaultPort(vo));
        String authName = saved.map(SdtdConnectionConfig::getSpec)
                .map(SdtdSpecs.ConnectionConfig::getAuthName).orElse(null);
        String authToken = saved.map(SdtdConnectionConfig::getSpec)
                .map(SdtdSpecs.ConnectionConfig::getAuthToken).orElse(null);
        return new ConnectionParams(vo.getHostId(), webPort, authName, authToken);
    }

    /** 连接配置资源 name 约定 */
    public static String connectionConfigName(Long instanceId) {
        return "instance-" + instanceId;
    }

    private int defaultPort(InstanceVO vo) {
        Object port = vo.getPortConfig() == null ? null : vo.getPortConfig().get("rcon");
        if (port instanceof Number n) {
            return n.intValue();
        }
        if (port instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return SdtdConstants.DEFAULT_WEB_PORT;
    }

    private String call(Long instanceId, String path, String query) {
        ConnectionParams params = resolveParams(instanceId);
        SshTunnelService.TunnelHandle handle = tunnelFor(params);
        String url = "http://127.0.0.1:" + handle.localPort() + path
                + (query == null || query.isBlank() ? "" : "?" + query);
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(HTTP_TIMEOUT)
                    .GET();
            if (params.authToken() != null && !params.authToken().isBlank()) {
                String name = params.authName() == null || params.authName().isBlank()
                        ? "admin" : params.authName();
                String basic = Base64.getEncoder().encodeToString(
                        (name + ":" + params.authToken()).getBytes(StandardCharsets.UTF_8));
                builder.header("Authorization", "Basic " + basic);
            }
            HttpResponse<String> response =
                    httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException(
                        "游戏 Web API 调用失败: HTTP " + response.statusCode() + " (" + path + ")");
            }
            return response.body();
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("游戏 Web API 调用异常 (" + path + "): " + e.getMessage(), e);
        }
    }

    private SshTunnelService.TunnelHandle tunnelFor(ConnectionParams params) {
        String key = params.hostId() + ":" + params.webPort();
        return tunnels.computeIfAbsent(key, k -> {
            log.info("建立游戏 Web API 隧道: hostId={}, remotePort={}", params.hostId(), params.webPort());
            return sshTunnelService.openByHost(params.hostId(),
                    SdtdConstants.TUNNEL_REMOTE_HOST, params.webPort());
        });
    }

    @Override
    public void destroy() {
        tunnels.values().forEach(sshTunnelService::close);
        tunnels.clear();
    }

    /** 连接参数 */
    public record ConnectionParams(Long hostId, int webPort, String authName, String authToken) {
    }
}
