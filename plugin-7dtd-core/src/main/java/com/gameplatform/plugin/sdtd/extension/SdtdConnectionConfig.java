package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;

/**
 * 实例连接配置资源（SHARED）：游戏 Web API 端口与凭据，name 约定 instance-{instanceId}
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdConnectionConfig extends AbstractExtension<SdtdSpecs.ConnectionConfig> {
}
