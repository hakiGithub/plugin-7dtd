package com.gameplatform.plugin.sdtd.schedule;

import com.gameplatform.plugin.schedule.ScheduledTaskHandler;
import com.gameplatform.plugin.sdtd.service.SdtdCommandService;
import com.gameplatform.plugin.task.TaskContext;
import com.gameplatform.plugin.task.TaskPayload;
import com.gameplatform.plugin.task.TaskResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 定时执行游戏控制台命令（P1，ADR-0005）
 * <p>
 * 最通用的定时能力：计划定义用 payload 描述「对哪个实例、执行哪些命令」，
 * 覆盖自动存档、定时广播、周期清理等绝大多数运维场景，无需为每个场景写一个 Handler。
 *
 * <p>payload 形态：
 * <pre>
 * 单条：{ "instanceId": 1, "command": "saveworld" }
 * 批量：{ "instanceId": 1, "commands": ["saveworld", "time 8"] }
 * </pre>
 *
 * <p>实现约束（ADR-0011）：Handler 无状态、需并发安全（同一 Handler 可被多个计划引用），
 * 循环中检查取消与超时，异常记录到 run 日志。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
@Component
public class SdtdCommandScheduleHandler implements ScheduledTaskHandler {

    private final SdtdCommandService commandService;

    public SdtdCommandScheduleHandler(SdtdCommandService commandService) {
        this.commandService = commandService;
    }

    @Override
    public String getKey() {
        return SdtdScheduleConstants.HANDLER_COMMAND;
    }

    @Override
    public String getDisplayName() {
        return "执行游戏命令";
    }

    @Override
    public long getDefaultTimeoutMs() {
        // 命令执行是短作业，5 分钟足够；避免网络卡死时长时间占用调度线程
        return 5 * 60 * 1000L;
    }

    @Override
    public TaskResult execute(TaskContext context, TaskPayload payload) throws Exception {
        Long instanceId = resolveInstanceId(payload);
        if (instanceId == null) {
            return TaskResult.failure("payload 缺少 " + SdtdScheduleConstants.FIELD_INSTANCE_ID);
        }

        List<String> commands = resolveCommands(payload);
        if (commands.isEmpty()) {
            return TaskResult.failure("payload 缺少 "
                    + SdtdScheduleConstants.FIELD_COMMAND + " 或 "
                    + SdtdScheduleConstants.FIELD_COMMANDS);
        }

        context.log("开始执行定时命令：实例=" + instanceId + "，共 " + commands.size() + " 条");

        List<Map<String, Object>> outputs = new ArrayList<>();
        int index = 0;
        for (String command : commands) {
            // 协作式退出：超时/取消时不再发起新的命令
            if (context.isCancelled()) {
                context.log("收到取消信号，已执行 " + index + "/" + commands.size() + " 条后退出");
                return TaskResult.failure("任务被取消");
            }
            if (context.isTimeout()) {
                context.log("任务已超时，已执行 " + index + "/" + commands.size() + " 条后退出");
                return TaskResult.failure("任务超时");
            }

            index++;
            context.log("[" + index + "/" + commands.size() + "] 执行：" + command);
            try {
                String output = commandService.execute(instanceId, command);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("command", command);
                item.put("success", true);
                item.put("output", output == null ? "" : output.trim());
                outputs.add(item);
            } catch (Exception e) {
                context.log("命令执行失败：" + command + " → " + e.getMessage());
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("command", command);
                item.put("success", false);
                item.put("error", e.getMessage());
                outputs.add(item);
            }
            context.reportProgress(index * 100 / commands.size(), "已执行 " + index + "/" + commands.size());
        }

        long failed = outputs.stream().filter(o -> Boolean.FALSE.equals(o.get("success"))).count();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("instanceId", instanceId);
        data.put("executed", outputs.size());
        data.put("failed", failed);
        data.put("results", outputs);

        context.log("定时命令执行完成：成功 " + (outputs.size() - failed) + " 条，失败 " + failed + " 条");

        // 部分失败不算整体失败——逐条结果已记录，便于人工排查
        return failed == 0
                ? TaskResult.success(data, "全部命令执行成功")
                : TaskResult.success(data, "存在 " + failed + " 条命令执行失败");
    }

    /** instanceId 兼容数字与字符串两种 payload 写法 */
    private Long resolveInstanceId(TaskPayload payload) {
        if (payload == null) {
            return null;
        }
        Integer asInt = payload.getInteger(SdtdScheduleConstants.FIELD_INSTANCE_ID);
        if (asInt != null) {
            return asInt.longValue();
        }
        Long asLong = payload.getLong(SdtdScheduleConstants.FIELD_INSTANCE_ID);
        if (asLong != null) {
            return asLong;
        }
        String asString = payload.getString(SdtdScheduleConstants.FIELD_INSTANCE_ID);
        if (asString != null && !asString.isBlank()) {
            try {
                return Long.parseLong(asString.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    /** commands 优先；没有则回落单条 command */
    @SuppressWarnings("unchecked")
    private List<String> resolveCommands(TaskPayload payload) {
        List<String> commands = new ArrayList<>();
        if (payload == null) {
            return commands;
        }
        Object raw = payload.get(SdtdScheduleConstants.FIELD_COMMANDS);
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    commands.add(String.valueOf(o).trim());
                }
            }
        }
        if (commands.isEmpty()) {
            String single = payload.getString(SdtdScheduleConstants.FIELD_COMMAND);
            if (single != null && !single.isBlank()) {
                commands.add(single.trim());
            }
        }
        return commands;
    }
}
