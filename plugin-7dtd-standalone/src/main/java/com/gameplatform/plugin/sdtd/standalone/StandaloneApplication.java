package com.gameplatform.plugin.sdtd.standalone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
        List<String> argList = new ArrayList<>(Arrays.asList(args));
        // 以命令行参数(最高优先级)固定 8081,覆盖沙箱/环境中可能存在的
        // SERVER__PORT 等会抢占 server.port 的环境变量,保证 standalone 始终 8081。
        // 若调用方显式传入 --server.port,则尊重其覆盖。
        boolean hasPort = argList.stream().anyMatch(a -> a.startsWith("--server.port"));
        if (!hasPort) {
            argList.add("--server.port=8081");
        }
        SpringApplication.run(StandaloneApplication.class, argList.toArray(new String[0]));
    }
}
