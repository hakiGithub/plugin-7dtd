package com.gameplatform.plugin.sdtd.extension;

import com.gameplatform.api.extension.AbstractExtension;
import com.gameplatform.plugin.extension.ExtensionModel;
import com.gameplatform.plugin.extension.Strategy;
import com.gameplatform.plugin.sdtd.extension.spec.SdtdSpecs;

/**
 * 击杀/死亡事件资源（MODEL_ISOLATED，独立物理表）
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@ExtensionModel(strategy = Strategy.MODEL_ISOLATED)
public class SdtdKillDeathLog extends AbstractExtension<SdtdSpecs.KillDeathLog> {
}
