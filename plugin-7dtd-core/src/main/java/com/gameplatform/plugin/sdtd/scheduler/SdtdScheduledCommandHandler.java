package com.gameplatform.plugin.sdtd.scheduler;

import com.gameplatform.plugin.api.CommandResult;
import com.gameplatform.plugin.api.InstanceQueryService;
import com.gameplatform.plugin.api.TaskContext;
import com.gameplatform.plugin.api.TaskHandler;
import com.gameplatform.plugin.api.TaskPayload;
import com.gameplatform.plugin.api.TaskResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * M5 计划任务命令执行 Handler - 由宿主 TaskService 调度执行。
 * <p>
 * 被 SdtdTaskScheduler 在 cron 触发时 submit 一次性任务,这里真正调宿主 executeCommand 发 RCON 命令。
 * source 由框架自动填充为 SDTD。
 * </p>
 */
@Component
public class SdtdScheduledCommandHandler implements TaskHandler {

    private final InstanceQueryService instanceQueryService;

    @Autowired
    public SdtdScheduledCommandHandler(InstanceQueryService instanceQueryService) {
        this.instanceQueryService = instanceQueryService;
    }

    @Override
    public String getType() { return "sdtd-scheduled-command"; }

    @Override
    public String getDisplayName() { return "7dtd 计划任务命令执行"; }

    @Override
    public boolean isRetryable() { return true; }

    @Override
    public int getMaxRetryCount() { return 2; }

    @Override
    public long getDefaultTimeoutMs() { return 2 * 60 * 1000L; }

    @Override
    public TaskResult execute(TaskContext context, TaskPayload payload) throws Exception {
        long instanceId = payload.getLong("instanceId", 0L);
        if (instanceId <= 0) {
            return TaskResult.failure("缺少有效的 instanceId");
        }
        String command = payload.getString("command", null);
        if (command == null || command.isBlank()) {
            return TaskResult.failure("缺少 command");
        }
        String taskName = payload.getString("taskName", "scheduled");

        context.reportProgress(40, "向实例 " + instanceId + " 发送命令: " + command);
        CommandResult result = instanceQueryService.executeCommand(instanceId, command);
        String output = result == null ? "ok" : String.valueOf(result);
        context.reportProgress(100, "执行完成");

        return TaskResult.success(Map.of(
                "taskName", taskName,
                "instanceId", instanceId,
                "command", command,
                "output", output));
    }

    @Override
    public String getResultSummary(TaskResult result) {
        if (!result.isSuccess()) {
            return "计划任务执行失败: " + result.getMessage();
        }
        Object cmd = result.getData() == null ? null : result.getData().get("command");
        return "计划任务执行成功: " + (cmd == null ? "" : cmd);
    }
}
