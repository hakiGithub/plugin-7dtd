package com.gameplatform.plugin.sdtd.extension.event;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import lombok.Getter;
import lombok.Setter;

/**
 * 玩家击杀/死亡事件资源 - 持久化到 {@code ext_plugin-sdtd_KillDeathLog} 表 (MODEL_ISOLATED)。
 *
 * @see SdtdKillDeathLogSpec
 */
@Getter
@Setter
@ExtensionModel(strategy = Strategy.MODEL_ISOLATED)
public class SdtdKillDeathLog extends AbstractExtension<SdtdKillDeathLogSpec> {

    private String name;
    private String status;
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
        private final SdtdKillDeathLog obj = new SdtdKillDeathLog();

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

        public Builder spec(SdtdKillDeathLogSpec spec) {
            obj.setSpec(spec);
            return this;
        }

        public SdtdKillDeathLog build() {
            return obj;
        }
    }
}
