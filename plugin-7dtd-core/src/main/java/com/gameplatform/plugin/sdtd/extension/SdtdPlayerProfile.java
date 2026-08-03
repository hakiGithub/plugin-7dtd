package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import lombok.Getter;
import lombok.Setter;

/**
 * 七日杀玩家档案资源 - 持久化到 {@code extensions} 表(SHARED 策略)。
 * <p>
 * name 字段建议用 SteamID(同名玩家档案唯一),便于按 SteamID 查询。
 * </p>
 */
@Getter
@Setter
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdPlayerProfile extends AbstractExtension<SdtdPlayerProfileSpec> {

    private String name;
    private String status;
    private Integer version;

    @Override
    public String getName() { return name; }

    @Override
    public String getStatus() { return status; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final SdtdPlayerProfile obj = new SdtdPlayerProfile();

        public Builder id(String id) { obj.setId(id); return this; }
        public Builder name(String name) { obj.name = name; return this; }
        public Builder status(String status) { obj.status = status; return this; }
        public Builder version(Integer version) { obj.version = version; return this; }
        public Builder spec(SdtdPlayerProfileSpec spec) { obj.setSpec(spec); return this; }
        public SdtdPlayerProfile build() { return obj; }
    }
}
