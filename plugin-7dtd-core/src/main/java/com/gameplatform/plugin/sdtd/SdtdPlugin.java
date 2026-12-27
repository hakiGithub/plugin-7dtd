package com.gameplatform.plugin.sdtd;

import lombok.extern.slf4j.Slf4j;
import org.pf4j.Plugin;
import org.pf4j.PluginWrapper;

/**
 * 七日杀（7 Days to Die）游戏服务器增强插件主类
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
public class SdtdPlugin extends Plugin {

    public SdtdPlugin(PluginWrapper wrapper) {
        super(wrapper);
    }

    @Override
    public void start() {
        log.info("SDTD 插件启动中... pluginId={}, version={}",
                wrapper.getPluginId(), wrapper.getDescriptor().getVersion());
    }

    @Override
    public void stop() {
        log.info("SDTD 插件已停止");
    }

    @Override
    public void delete() {
        log.info("SDTD 插件卸载中...");
        super.delete();
    }
}
