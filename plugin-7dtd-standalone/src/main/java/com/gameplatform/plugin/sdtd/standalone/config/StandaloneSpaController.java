package com.gameplatform.plugin.sdtd.standalone.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * SPA 入口控制器。
 * <p>
 * 根路径 / 与 /ui 重定向到 /ui/index.html，让 standalone 启动后默认展示 UI。
 */
@Controller
public class StandaloneSpaController {

    @GetMapping("/")
    public String root() {
        return "redirect:/ui/index.html";
    }

    @GetMapping({"/ui", "/ui/"})
    public String ui() {
        // 精确匹配 /ui 与 /ui/（尾斜杠），避免落到默认静态资源处理器抛出
        // "No static resource" 404/400。转发到 index.html 由 /ui/** 资源处理器返回。
        return "forward:/ui/index.html";
    }
}
