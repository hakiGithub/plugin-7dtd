package com.gameplatform.plugin.sdtd.extension.event;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import lombok.Getter;
import lombok.Setter;

/**
 * 玩家进出服事件资源 - 持久化到 {@code ext_plugin-sdtd_JoinLeaveLog} 表 (MODEL_ISOLATED)。
 *
 * @see SdtdJoinLeaveLogSpec
 */
@Getter
@Setter
@ExtensionModel(strategy = Strategy.MODEL_ISOLATED)
public class SdtdJoinLeaveLog extends AbstractExtension<SdtdJoinLeaveLogSpec> {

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
        private final SdtdJoinLeaveLog obj = new SdtdJoinLeaveLog();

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

        public Builder spec(SdtdJoinLeaveLogSpec spec) {
            obj.setSpec(spec);
            return this;
        }

        public SdtdJoinLeaveLog build() {
            return obj;
        }
    }
}
