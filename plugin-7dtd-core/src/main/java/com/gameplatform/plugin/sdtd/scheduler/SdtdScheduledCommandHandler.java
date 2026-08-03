package com.gameplatform.plugin.sdtd.scheduler;

import com.gameplatform.plugin.service.InstanceQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * M5 计划任务命令执行器 - 由 SdtdTaskScheduler 在 cron 触发或手动触发时直接调用。
 * <p>
 * 真正调宿主 {@code InstanceQueryService.executeCommand} 向实例发送 RCON 命令。
 * </p>
 * <p>
 * 说明: 原设计依赖宿主 TaskService / TaskHandler 异步任务模型(提交一次性任务到宿主任务中心,
 * 由 TaskHandler 异步执行并附带重试/超时/进度上报)。经核对 SDK 1.0.0 并不提供该 Task API,
 * 故改为插件内直接执行 - 周期调度本就在插件内由 Spring SchedulingConfigurer 完成,此处仅负责
 * "到点执行命令",无额外异步/重试框架依赖。若未来主应用补齐 Task API,可在此处恢复异步提交。
 * </p>
 */
@Component
public class SdtdScheduledCommandHandler {

    private final InstanceQueryService instanceQueryService;

    @Autowired
    public SdtdScheduledCommandHandler(InstanceQueryService instanceQueryService) {
        this.instanceQueryService = instanceQueryService;
    }

    /**
     * 执行一条计划任务命令。
     *
     * @param instanceId  目标实例 ID
     * @param command     要执行的命令(RCON / 广播文本)
     * @param taskName    任务显示名(用于结果摘要)
     * @return 执行结果摘要 Map(taskName / instanceId / command / output)
     */
    public Map<String, Object> execute(Long instanceId, String command, String taskName) {
        if (instanceId == null || instanceId <= 0) {
            throw new IllegalArgumentException("缺少有效的 instanceId");
        }
        if (command == null || command.isBlank()) {
            throw new IllegalArgumentException("缺少 command");
        }
        String output = instanceQueryService.executeCommand(instanceId, command);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskName", taskName == null ? "scheduled" : taskName);
        result.put("instanceId", instanceId);
        result.put("command", command);
        result.put("output", output == null ? "" : output);
        return result;
    }
}
