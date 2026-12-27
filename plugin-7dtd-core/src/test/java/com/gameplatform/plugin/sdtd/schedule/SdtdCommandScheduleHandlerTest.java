package com.gameplatform.plugin.sdtd.schedule;

import com.gameplatform.plugin.sdtd.service.SdtdCommandService;
import com.gameplatform.plugin.task.TaskContext;
import com.gameplatform.plugin.task.TaskPayload;
import com.gameplatform.plugin.task.TaskResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SdtdCommandScheduleHandler 单元测试（P1，ADR-0005）
 *
 * 覆盖 payload 解析容错、逐条执行与部分失败、协作式取消/超时退出。
 *
 * @author GamePlatform
 */
@DisplayName("定时执行游戏命令处理器")
class SdtdCommandScheduleHandlerTest {

    private SdtdCommandService commandService;
    private SdtdCommandScheduleHandler handler;
    private TaskContext context;

    @BeforeEach
    void setUp() {
        commandService = mock(SdtdCommandService.class);
        handler = new SdtdCommandScheduleHandler(commandService);
        context = mock(TaskContext.class);
        when(context.isCancelled()).thenReturn(false);
        when(context.isTimeout()).thenReturn(false);
    }

    private static TaskPayload payload(Map<String, Object> map) {
        return new TaskPayload(map);
    }

    @Test
    @DisplayName("key 与显示名符合约定")
    void exposesKeyAndName() {
        assertThat(handler.getKey()).isEqualTo(SdtdScheduleConstants.HANDLER_COMMAND).isEqualTo("commandExec");
        assertThat(handler.getDisplayName()).isNotBlank();
        assertThat(handler.getDefaultTimeoutMs()).isPositive();
    }

    @Test
    @DisplayName("缺少 instanceId 时明确失败，不执行任何命令")
    void failsWithoutInstanceId() throws Exception {
        TaskResult result = handler.execute(context, payload(Map.of("command", "saveworld")));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).contains("instanceId");
        verify(commandService, never()).execute(anyLong(), anyString());
    }

    @Test
    @DisplayName("既无 command 也无 commands 时失败")
    void failsWithoutCommands() throws Exception {
        TaskResult result = handler.execute(context, payload(Map.of("instanceId", 1)));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).contains("command");
        verify(commandService, never()).execute(anyLong(), anyString());
    }

    @Test
    @DisplayName("单条 command 正常执行")
    void executesSingleCommand() throws Exception {
        when(commandService.execute(1L, "saveworld")).thenReturn("World saved");

        TaskResult result = handler.execute(context,
                payload(Map.of("instanceId", 1, "command", "saveworld")));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData())
                .containsEntry("instanceId", 1L)
                .containsEntry("executed", 1)
                .containsEntry("failed", 0L);
        verify(commandService).execute(1L, "saveworld");
    }

    @Test
    @DisplayName("批量 commands 按顺序逐条执行")
    @SuppressWarnings("unchecked")
    void executesCommandListInOrder() throws Exception {
        when(commandService.execute(anyLong(), anyString())).thenReturn("ok");

        TaskResult result = handler.execute(context, payload(Map.of(
                "instanceId", 1,
                "commands", List.of("saveworld", "time 8", "say hello"))));

        assertThat(result.isSuccess()).isTrue();
        List<Map<String, Object>> results =
                (List<Map<String, Object>>) result.getData().get("results");
        assertThat(results).extracting(r -> r.get("command"))
                .containsExactly("saveworld", "time 8", "say hello");
    }

    @Test
    @DisplayName("payload 里 commands 优先于 command")
    @SuppressWarnings("unchecked")
    void commandsTakePrecedenceOverSingleCommand() throws Exception {
        when(commandService.execute(anyLong(), anyString())).thenReturn("ok");

        TaskResult result = handler.execute(context, payload(Map.of(
                "instanceId", 1,
                "command", "ignored",
                "commands", List.of("used"))));

        List<Map<String, Object>> results =
                (List<Map<String, Object>>) result.getData().get("results");
        assertThat(results).hasSize(1);
        assertThat(results.get(0)).containsEntry("command", "used");
    }

    @Test
    @DisplayName("单条命令失败不影响后续命令，结果标记 failed 数")
    @SuppressWarnings("unchecked")
    void continuesAfterSingleCommandFailure() throws Exception {
        when(commandService.execute(1L, "bad")).thenThrow(new RuntimeException("命令不存在"));
        when(commandService.execute(1L, "good")).thenReturn("ok");

        TaskResult result = handler.execute(context, payload(Map.of(
                "instanceId", 1, "commands", List.of("bad", "good"))));

        assertThat(result.isSuccess()).isTrue(); // 部分失败仍是任务成功，逐条结果可见
        assertThat(result.getData()).containsEntry("failed", 1L);
        assertThat(result.getMessage()).contains("1");

        List<Map<String, Object>> results =
                (List<Map<String, Object>>) result.getData().get("results");
        assertThat(results.get(0)).containsEntry("success", false).containsKey("error");
        assertThat(results.get(1)).containsEntry("success", true);
    }

    @Test
    @DisplayName("instanceId 支持字符串形式")
    void acceptsStringInstanceId() throws Exception {
        when(commandService.execute(anyLong(), anyString())).thenReturn("ok");

        TaskResult result = handler.execute(context, payload(Map.of(
                "instanceId", "42", "command", "gettime")));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).containsEntry("instanceId", 42L);
        verify(commandService).execute(42L, "gettime");
    }

    @Test
    @DisplayName("取消后不再发起新命令")
    void stopsWhenCancelled() throws Exception {
        when(commandService.execute(anyLong(), anyString())).thenReturn("ok");
        when(context.isCancelled()).thenReturn(true);

        TaskResult result = handler.execute(context, payload(Map.of(
                "instanceId", 1, "commands", List.of("a", "b", "c"))));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).contains("取消");
        verify(commandService, never()).execute(anyLong(), anyString());
    }

    @Test
    @DisplayName("超时后不再发起新命令")
    void stopsWhenTimeout() throws Exception {
        when(commandService.execute(anyLong(), anyString())).thenReturn("ok");
        when(context.isTimeout()).thenReturn(true);

        TaskResult result = handler.execute(context, payload(Map.of(
                "instanceId", 1, "commands", List.of("a", "b"))));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).contains("超时");
        verify(commandService, never()).execute(anyLong(), anyString());
    }

    @Test
    @DisplayName("执行过程写入进度与日志")
    void reportsProgressAndLogs() throws Exception {
        when(commandService.execute(anyLong(), anyString())).thenReturn("ok");

        handler.execute(context, payload(Map.of(
                "instanceId", 1, "commands", List.of("a", "b"))));

        verify(context, atLeastOnce()).log(anyString());
        verify(context, atLeastOnce()).reportProgress(anyInt(), anyString());
    }
}
