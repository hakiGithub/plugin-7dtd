package com.gameplatform.plugin.sdtd.extension.event;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import lombok.Getter;
import lombok.Setter;

/**
 * 玩家聊天事件资源 - 持久化到 {@code ext_plugin-sdtd_ChatLog} 表 (MODEL_ISOLATED)。
 * <p>
 * 与业务实体 (SdtdServerConfig 等 SHARED 表) 物理隔离,符合 ADR-0003 事件分层意图。
 * 高频写入,通过 {@code ExtensionClient} 追加; name 由 store 层生成 UUID 保证唯一。
 * </p>
 *
 * @see SdtdChatLogSpec
 */
@Getter
@Setter
@ExtensionModel(strategy = Strategy.MODEL_ISOLATED)
public class SdtdChatLog extends AbstractExtension<SdtdChatLogSpec> {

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
        private final SdtdChatLog obj = new SdtdChatLog();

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

        public Builder spec(SdtdChatLogSpec spec) {
            obj.setSpec(spec);
            return this;
        }

        public SdtdChatLog build() {
            return obj;
        }
    }
}
