package com.gameplatform.plugin.sdtd;

import org.pf4j.Plugin;
import org.pf4j.PluginWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 七日杀 (7 Days to Die) 插件 PF4J 入口。
 * <p>
 * 仅承载生命周期日志,业务逻辑全部由 {@link SdtdExtension} 与子包内的控制器/服务提供。
 * PluginContext 在 v3.0+ 仅持元数据,持久化一律走子容器注入的 {@code ExtensionClient}。
 * </p>
 */
public class SdtdPlugin extends Plugin {

    private static final Logger log = LoggerFactory.getLogger(SdtdPlugin.class);

    public SdtdPlugin(PluginWrapper wrapper) {
        super(wrapper);
    }

    @Override
    public void start() {
        log.info("[plugin-sdtd] starting, version={}", wrapper.getPlugin().getDescriptor().getVersion());
    }

    @Override
    public void stop() {
        log.info("[plugin-sdtd] stopping");
    }

    @Override
    public void delete() {
        log.info("[plugin-sdtd] deleted");
    }
}
