package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;

/**
 * 白名单条目资源（SHARED）
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdWhitelistEntry extends AbstractExtension<SdtdSpecs.WhitelistEntry> {
}
