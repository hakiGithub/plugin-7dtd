package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import lombok.Getter;
import lombok.Setter;

/**
 * 七日杀 WebDashboard 配置资源 - M1 地图中心。
 * <p>
 * name = 实例 ID 字符串(每实例一份配置)。
 * </p>
 */
@Getter
@Setter
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdWebDashboardConfig extends AbstractExtension<SdtdWebDashboardConfigSpec> {

    private String name;
    private String status;
    private Integer version;

    @Override
    public String getName() { return name; }

    @Override
    public String getStatus() { return status; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final SdtdWebDashboardConfig obj = new SdtdWebDashboardConfig();

        public Builder id(String id) { obj.setId(id); return this; }
        public Builder name(String name) { obj.name = name; return this; }
        public Builder status(String status) { obj.status = status; return this; }
        public Builder version(Integer version) { obj.version = version; return this; }
        public Builder spec(SdtdWebDashboardConfigSpec spec) { obj.setSpec(spec); return this; }
        public SdtdWebDashboardConfig build() { return obj; }
    }
}
