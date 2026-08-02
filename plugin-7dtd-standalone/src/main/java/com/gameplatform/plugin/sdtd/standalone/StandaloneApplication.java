package com.gameplatform.plugin.sdtd.standalone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * 七日杀插件独立运行入口 - 脱离主应用,用于本地调试 / 独立部署。
 * <p>
 * 经 {@code -jar plugin-7dtd-standalone-1.0.0-SNAPSHOT.jar} 启动,
 * 默认端口 8081,前端访问入口 {@code http://localhost:8081/ui/}。
 * </p>
 * <p>
 * 实例信息存 localStorage,由前端管理并经 /api/standalone/instances 接口读取。
 * </p>
 */
@SpringBootApplication
@ComponentScan(basePackages = {
        "com.gameplatform.plugin.sdtd",         // 复用 core 的 Extension / 控制器
        "com.gameplatform.plugin.sdtd.standalone" // 本模块的占位实现
})
public class StandaloneApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(StandaloneApplication.class);
        // 独立运行默认端口 8081,避免与主应用 8080 冲突
        app.setDefaultProperties(java.util.Map.of("server.port", "8081"));
        app.run(args);
    }
}
