package com.gameplatform.plugin.sdtd.service;

import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.service.InstanceFileService;
import com.gameplatform.plugin.service.InstanceQueryService;
import com.gameplatform.plugin.extension.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.sdtd.extension.SdtdServerConfig;
import com.gameplatform.plugin.sdtd.extension.SdtdServerConfigSpec;
import com.gameplatform.plugin.sdtd.util.SdtdServerConfigXml;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 七日杀服务器配置服务 - 真实读写实例 serverconfig.xml(M1 服务器配置做实)。
 * <p>
 * 存储策略: 解析后的 Spec 经 {@link ExtensionClient} 持久化(name=实例 ID 字符串),
 * 同时保留 serverconfig.xml 全量原始属性(rawProperties),apply 时合并回写不丢未知项。
 * </p>
 * <p>
 * serverconfig.xml 相对实例"游戏数据根目录"的路径为 {@link #SERVERCONFIG_PATH},
 * 因 deployType 不同可能变化(如 LinuxGSM 子目录),接入主应用后需按实际部署校准。
 * </p>
 */
@Service
public class SdtdServerConfigService {

    /** serverconfig.xml 相对实例游戏数据根目录的路径(正斜杠,禁 '..') */
    public static final String SERVERCONFIG_PATH = "serverconfig.xml";

    private final InstanceFileService fileService;
    private final InstanceQueryService instanceQueryService;
    private final ExtensionClient client;

    public SdtdServerConfigService(InstanceFileService fileService,
                                   InstanceQueryService instanceQueryService,
                                   ExtensionClient client) {
        this.fileService = fileService;
        this.instanceQueryService = instanceQueryService;
        this.client = client;
    }

    private static String nameOf(Long instanceId) {
        return String.valueOf(instanceId);
    }

    // ============= 读实例 -> 存 Spec =============

    /** 读取实例 serverconfig.xml,解析并持久化为 Spec(覆盖式更新) */
    public SdtdServerConfig fromInstance(Long instanceId) {
        String xml = fileService.readTextFile(instanceId, SERVERCONFIG_PATH);
        Map<String, String> raw = SdtdServerConfigXml.parseXml(xml);
        SdtdServerConfigSpec spec = SdtdServerConfigXml.toSpec(raw);
        return persist(instanceId, spec);
    }

    // ============= 存 Spec(不落盘) =============

    /** 仅持久化 Spec(用于前端编辑草稿,不写实例文件) */
    public SdtdServerConfig save(Long instanceId, SdtdServerConfigSpec spec) {
        return persist(instanceId, spec);
    }

    // ============= 存 + 落盘到 serverconfig.xml =============

    /** 将 Spec 合并回 raw,生成 XML 并写回实例文件 */
    public SdtdServerConfig apply(Long instanceId, SdtdServerConfigSpec spec) {
        Map<String, String> baseRaw = spec.getRawProperties() != null
                ? new LinkedHashMap<>(spec.getRawProperties())
                : SdtdServerConfigXml.fromSpec(spec);
        Map<String, String> merged = SdtdServerConfigXml.mergeSpecIntoRaw(baseRaw, spec);
        String xml = SdtdServerConfigXml.buildXml(merged);
        fileService.writeTextFile(instanceId, SERVERCONFIG_PATH, xml);
        // 落盘后回写 rawProperties 保证一致性
        spec.setRawProperties(merged);
        return persist(instanceId, spec);
    }

    // ============= 差异对比 =============

    /** 对比实例当前 serverconfig.xml 与已存 Spec 的 rawProperties,返回不一致项 */
    public Map<String, Object> diff(Long instanceId) {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, String> liveRaw = SdtdServerConfigXml.parseXml(
                fileService.readTextFile(instanceId, SERVERCONFIG_PATH));
        Optional<SdtdServerConfig> stored = client.get(SdtdServerConfig.class, nameOf(instanceId));
        Map<String, String> storedRaw = stored.map(s -> s.getSpec().getRawProperties())
                .orElse(Map.of());

        Map<String, String> changes = new LinkedHashMap<>();
        // 对比 stored -> live
        for (Map.Entry<String, String> e : storedRaw.entrySet()) {
            String live = liveRaw.get(e.getKey());
            if (live == null || !live.equals(e.getValue())) {
                changes.put(e.getKey(), live); // live 值(null=已删除)
            }
        }
        // live 中有但 stored 没有的 key
        for (Map.Entry<String, String> e : liveRaw.entrySet()) {
            if (!storedRaw.containsKey(e.getKey())) {
                changes.put(e.getKey(), e.getValue());
            }
        }
        result.put("instanceId", instanceId);
        result.put("changedCount", changes.size());
        result.put("changes", changes);
        return result;
    }

    // ============= 查询 =============

    public Optional<SdtdServerConfig> getStored(Long instanceId) {
        return client.get(SdtdServerConfig.class, nameOf(instanceId));
    }

    // ============= 内部持久化(乐观锁安全) =============

    private SdtdServerConfig persist(Long instanceId, SdtdServerConfigSpec spec) {
        String name = nameOf(instanceId);
        Optional<SdtdServerConfig> existing = client.get(SdtdServerConfig.class, name);
        if (existing.isPresent()) {
            SdtdServerConfig e = existing.get();
            SdtdServerConfig toUpdate = SdtdServerConfig.builder()
                    .id(e.getId())
                    .name(name)
                    .status(e.getStatus())
                    .version(e.getVersion())
                    .spec(spec)
                    .build();
            client.update(toUpdate);
            return client.get(SdtdServerConfig.class, name).orElse(toUpdate);
        } else {
            SdtdServerConfig created = SdtdServerConfig.builder()
                    .name(name)
                    .status("ACTIVE")
                    .spec(spec)
                    .build();
            client.create(created);
            return client.get(SdtdServerConfig.class, name).orElse(created);
        }
    }
}
