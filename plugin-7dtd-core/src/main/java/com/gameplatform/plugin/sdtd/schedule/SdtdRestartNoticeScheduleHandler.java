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
 * 定时重启广播提示（P1，ADR-0005）
 * <p>
 * 只做「通知」不执行重启：7DTD 的进程重启属于宿主实例生命周期能力，
 * 插件不越过平台边界去 kill 进程（ADR-0002 范围隔离）。运维在收到提示后
 * 走主应用的实例重启流程，或配置一条 {@link SdtdCommandScheduleHandler} 的 {@code shutdown} 计划衔接。
 *
 * <p>payload 形态：
 * <pre>
 * { "instanceId": 1, "noticeMinutes": [15, 10, 5, 1], "message": "服务器将在 {minutes} 分钟后重启" }
 * </pre>
 *
 * <p>命令使用 7DTD 的 {@code say} 广播。每个倒计时节点之间会等待相应间隔
 * （例如先播 15 分钟，睡 5 分钟，再播 10 分钟……），因此本 Handler 超时设为 1 小时。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
@Component
public class SdtdRestartNoticeScheduleHandler implements ScheduledTaskHandler {

    /** 默认倒计时节点（分钟） */
    private static final List<Integer> DEFAULT_MINUTES = List.of(15, 10, 5, 1);

    /** 默认广播文案 */
    private static final String DEFAULT_MESSAGE = "服务器将在 {minutes} 分钟后重启，请注意保存进度";

    private final SdtdCommandService commandService;

    public SdtdRestartNoticeScheduleHandler(SdtdCommandService commandService) {
        this.commandService = commandService;
    }

    @Override
    public String getKey() {
        return SdtdScheduleConstants.HANDLER_RESTART_NOTICE;
    }

    @Override
    public String getDisplayName() {
        return "重启倒计时广播";
    }

    @Override
    public long getDefaultTimeoutMs() {
        // 最长要跨过整个倒计时窗口
        return 60 * 60 * 1000L;
    }

    @Override
    public TaskResult execute(TaskContext context, TaskPayload payload) throws Exception {
        Long instanceId = resolveInstanceId(payload);
        if (instanceId == null) {
            return TaskResult.failure("payload 缺少 " + SdtdScheduleConstants.FIELD_INSTANCE_ID);
        }

        List<Integer> minutes = resolveMinutes(payload);
        String template = payload == null ? null : payload.getString(SdtdScheduleConstants.FIELD_MESSAGE);
        if (template == null || template.isBlank()) {
            template = DEFAULT_MESSAGE;
        }

        context.log("开始重启倒计时广播：实例=" + instanceId + "，节点=" + minutes + " 分钟");

        int lastMinute = minutes.get(0);
        List<Map<String, Object>> sent = new ArrayList<>();

        for (int i = 0; i < minutes.size(); i++) {
            int m = minutes.get(i);

            if (context.isCancelled()) {
                context.log("收到取消信号，停止广播");
                return TaskResult.failure("任务被取消");
            }
            if (context.isTimeout()) {
                context.log("任务超时，停止广播");
                return TaskResult.failure("任务超时");
            }

            String message = template.replace("{minutes}", String.valueOf(m));
            String command = "say \"" + message.replace("\"", "'") + "\"";

            context.log("[" + (i + 1) + "/" + minutes.size() + "] 广播：" + message);
            try {
                commandService.execute(instanceId, command);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("minutes", m);
                item.put("message", message);
                sent.add(item);
            } catch (Exception e) {
                context.log("广播失败（" + m + " 分钟）：" + e.getMessage());
            }

            context.reportProgress((i + 1) * 100 / minutes.size(), "已广播 " + (i + 1) + "/" + minutes.size());

            // 与下一个节点之间的等待：睡到下一节点的时刻
            if (i < minutes.size() - 1) {
                int nextMinute = minutes.get(i + 1);
                long sleepMs = (long) (m - nextMinute) * 60_000L;
                if (sleepMs > 0) {
                    // 分段睡眠，便于及时响应取消
                    if (!sleepWithCancellation(context, sleepMs)) {
                        context.log("等待期间收到取消信号，停止广播");
                        return TaskResult.failure("任务被取消");
                    }
                }
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("instanceId", instanceId);
        data.put("notices", sent);
        context.log("重启倒计时广播完成，共 " + sent.size() + " 条");
        return TaskResult.success(data, "广播完成，共 " + sent.size() + " 条");
    }

    /**
     * 分段睡眠，每 5 秒检查一次取消；被取消返回 false
     */
    private boolean sleepWithCancellation(TaskContext context, long totalMs) throws InterruptedException {
        long remaining = totalMs;
        while (remaining > 0) {
            if (context.isCancelled() || context.isTimeout()) {
                return false;
            }
            long slice = Math.min(remaining, 5_000L);
            Thread.sleep(slice);
            remaining -= slice;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private List<Integer> resolveMinutes(TaskPayload payload) {
        if (payload == null) {
            return DEFAULT_MINUTES;
        }
        Object raw = payload.get(SdtdScheduleConstants.FIELD_NOTICE_MINUTES);
        if (raw instanceof List<?> list && !list.isEmpty()) {
            List<Integer> minutes = new ArrayList<>();
            for (Object o : list) {
                if (o instanceof Number n) {
                    int v = n.intValue();
                    if (v > 0) {
                        minutes.add(v);
                    }
                }
            }
            if (!minutes.isEmpty()) {
                // 从大到小，保证倒计时语义
                minutes.sort((a, b) -> Integer.compare(b, a));
                return minutes;
            }
        }
        Integer single = payload.getInteger(SdtdScheduleConstants.FIELD_NOTICE_MINUTES);
        if (single != null && single > 0) {
            return List.of(single);
        }
        return DEFAULT_MINUTES;
    }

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
}
