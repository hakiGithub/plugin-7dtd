package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;

/**
 * 封禁记录资源（SHARED）
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdBanRecord extends AbstractExtension<SdtdSpecs.BanRecord> {
}
