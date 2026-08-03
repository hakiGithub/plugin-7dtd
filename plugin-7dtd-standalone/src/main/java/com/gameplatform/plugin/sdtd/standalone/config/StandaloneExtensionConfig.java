package com.gameplatform.plugin.sdtd.standalone.config;

import com.gameplatform.plugin.sdtd.SdtdExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * standalone 模式扩展 Bean 配置。
 * <p>
 * 真实宿主由 PF4J 框架把 {@code @Extension} (SdtdExtension) 注册为 Spring Bean,
 * 供控制器注入。standalone 脱离 PF4J,这里手动以 {@link Bean} 形式提供同一实例,
 * 不影响 core 模块(core 中的 SdtdExtension 仅带 @Extension,无 @Component,
 * 不会在真实宿主侧产生重复 Bean)。
 * </p>
 */
@Configuration
public class StandaloneExtensionConfig {

    @Bean
    public SdtdExtension sdtdExtension() {
        return new SdtdExtension();
    }
}
