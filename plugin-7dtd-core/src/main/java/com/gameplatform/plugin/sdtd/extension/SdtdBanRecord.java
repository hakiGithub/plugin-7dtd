package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import lombok.Getter;
import lombok.Setter;

/**
 * 七日杀封禁记录资源。
 * <p>
 * name = targetValue(SteamID/IP/玩家名)。
 * </p>
 */
@Getter
@Setter
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdBanRecord extends AbstractExtension<SdtdBanRecordSpec> {

    private String name;
    private String status;
    private Integer version;

    @Override
    public String getName() { return name; }

    @Override
    public String getStatus() { return status; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final SdtdBanRecord obj = new SdtdBanRecord();

        public Builder id(String id) { obj.setId(id); return this; }
        public Builder name(String name) { obj.name = name; return this; }
        public Builder status(String status) { obj.status = status; return this; }
        public Builder version(Integer version) { obj.version = version; return this; }
        public Builder spec(SdtdBanRecordSpec spec) { obj.setSpec(spec); return this; }
        public SdtdBanRecord build() { return obj; }
    }
}
