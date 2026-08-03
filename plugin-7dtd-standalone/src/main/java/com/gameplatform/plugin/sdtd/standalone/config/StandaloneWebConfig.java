package com.gameplatform.plugin.sdtd.standalone.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;
import org.springframework.web.servlet.resource.ResourceResolverChain;

import java.util.List;

/**
 * 独立运行静态资源配置。
 * <p>
 * 把 classpath:/ui/（来自 plugin-7dtd-core JAR）映射到 /ui/**，
 * 并实现 SPA fallback：非静态文件路径返回 index.html。
 * 参考 backend/plugin-l4d2 的 StandaloneWebConfig。
 */
@Configuration
public class StandaloneWebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/ui/**")
                .addResourceLocations("classpath:/ui/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource resolveResourceInternal(HttpServletRequest request,
                            @NonNull String requestPath,
                            @NonNull List<? extends Resource> locations,
                            @NonNull ResourceResolverChain chain) {
                        // 先尝试解析为静态文件
                        Resource resource = super.resolveResourceInternal(
                                request, requestPath, locations, chain);
                        if (resource != null) {
                            return resource;
                        }
                        // SPA fallback：路径不含 "." 视为前端路由，返回 index.html。
                        // 注意 /ui/ 根目录请求时 requestPath 为 "." 或空串，需一并兜底。
                        if (requestPath.isEmpty() || ".".equals(requestPath)
                                || !requestPath.contains(".")) {
                            return new ClassPathResource("ui/index.html");
                        }
                        return null;
                    }
                });
    }
}
