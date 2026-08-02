package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.plugin.api.AbstractExtension;
import com.gameplatform.plugin.api.ExtensionModel;
import com.gameplatform.plugin.api.ExtensionModel.Strategy;
import lombok.Getter;
import lombok.Setter;

/**
 * 七日杀计划任务配置资源 - M5。
 * <p>
 * name = 任务逻辑名(同 pluginId+kind 下唯一)。
 * </p>
 */
@Getter
@Setter
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdScheduledTask extends AbstractExtension<SdtdScheduledTaskSpec> {

    private String name;
    private String status;
    private Long version;

    @Override
    public String getName() { return name; }

    @Override
    public String getStatus() { return status; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final SdtdScheduledTask obj = new SdtdScheduledTask();

        public Builder id(String id) { obj.setId(id); return this; }
        public Builder name(String name) { obj.name = name; return this; }
        public Builder status(String status) { obj.status = status; return this; }
        public Builder version(Long version) { obj.version = version; return this; }
        public Builder spec(SdtdScheduledTaskSpec spec) { obj.setSpec(spec); return this; }
        public SdtdScheduledTask build() { return obj; }
    }
}
