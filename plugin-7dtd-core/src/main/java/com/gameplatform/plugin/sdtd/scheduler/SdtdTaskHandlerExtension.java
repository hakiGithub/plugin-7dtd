package com.gameplatform.plugin.sdtd.scheduler;

import com.gameplatform.plugin.api.TaskHandler;
import com.gameplatform.plugin.api.TaskHandlerExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * M5 任务处理器注册扩展点 - 将 SdtdScheduledCommandHandler 注册到宿主任务中心。
 * <p>
 * 宿主自动从 {@link TaskHandler#getType()} 关联提交的任务。
 * </p>
 */
@Component
public class SdtdTaskHandlerExtension implements TaskHandlerExtension {

    private final Map<String, TaskHandler> handlers;

    @Autowired
    public SdtdTaskHandlerExtension(SdtdScheduledCommandHandler scheduledCommandHandler) {
        this.handlers = Map.of("sdtd-scheduled-command", scheduledCommandHandler);
    }

    @Override
    public Map<String, TaskHandler> getTaskHandlers() {
        return handlers;
    }
}
