package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import lombok.Getter;
import lombok.Setter;

/**
 * 七日杀服务器配置资源 - 持久化到 {@code extensions} 表(SHARED 策略)。
 * <p>
 * 由 {@code ExtensionClient} 绑定 pluginId 自动注入 {@code group_name=sdtd} 过滤,
 * 插件间数据隔离无例外。{@code kind} 默认取类 simpleName={@code SdtdServerConfig}。
 * </p>
 * <p>
 * 使用方式:
 * <pre>
 *   ExtensionClient client; // 子容器注入,绑定本插件 pluginId
 *   SdtdServerConfig cfg = SdtdServerConfig.builder()
 *       .name("default")
 *       .spec(SdtdServerConfigSpec.builder().serverName("My Server").build())
 *       .build();
 *   client.create(cfg);   // → 重复 name 抛 DuplicateExtensionException
 *   client.update(cfg);   // → 必须带读到的 version, 否则 OptimisticLockException
 * </pre>
 * </p>
 */
@Getter
@Setter
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdServerConfig extends AbstractExtension<SdtdServerConfigSpec> {

    /** 逻辑名(同一 pluginId+kind 下唯一);由调用方设 */
    private String name;

    /** 业务状态: ACTIVE / DISABLED / ARCHIVED */
    private String status;

    /** 乐观锁版本号,由存储层在 get 时填入,update 时回写 */
    private Integer version;

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getStatus() {
        return status;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final SdtdServerConfig obj = new SdtdServerConfig();

        public Builder id(String id) {
            obj.setId(id);
            return this;
        }

        public Builder name(String name) {
            obj.name = name;
            return this;
        }

        public Builder status(String status) {
            obj.status = status;
            return this;
        }

        public Builder version(Integer version) {
            obj.version = version;
            return this;
        }

        public Builder spec(SdtdServerConfigSpec spec) {
            obj.setSpec(spec);
            return this;
        }

        public SdtdServerConfig build() {
            return obj;
        }
    }
}
