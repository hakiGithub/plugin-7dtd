package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;

/**
 * 玩家档案资源（SHARED）
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@ExtensionModel(strategy = Strategy.SHARED)
public class SdtdPlayerProfile extends AbstractExtension<SdtdSpecs.PlayerProfile> {
}
