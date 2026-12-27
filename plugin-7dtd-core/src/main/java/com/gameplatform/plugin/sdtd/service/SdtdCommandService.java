package com.gameplatform.plugin.sdtd.service;

import com.gameplatform.plugin.service.InstanceQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 游戏命令执行服务：封装宿主 executeCommand，并维护每实例的内存命令历史（环形缓冲）
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SdtdCommandService {

    /** 每实例保留的命令历史上限 */
    private static final int HISTORY_LIMIT = 200;

    private final InstanceQueryService instanceQueryService;

    private final Map<Long, Deque<ConsoleEntry>> histories = new ConcurrentHashMap<>();

    /**
     * 执行游戏控制台命令并记录历史
     *
     * @return 命令输出
     */
    public String execute(Long instanceId, String command) {
        String output;
        try {
            output = instanceQueryService.executeCommand(instanceId, command);
        } catch (Exception e) {
            record(instanceId, new ConsoleEntry(System.currentTimeMillis(), command,
                    "执行失败: " + e.getMessage(), true));
            throw e;
        }
        record(instanceId, new ConsoleEntry(System.currentTimeMillis(), command, output, false));
        return output;
    }

    /**
     * 内部探测用静默执行：不写入控制台历史（避免仪表盘/玩家列表的周期探测污染记录）
     */
    public String executeSilent(Long instanceId, String command) {
        return instanceQueryService.executeCommand(instanceId, command);
    }

    /** 查询命令历史（最新在前） */
    public List<ConsoleEntry> history(Long instanceId, int limit) {
        Deque<ConsoleEntry> deque = histories.get(instanceId);
        if (deque == null) {
            return List.of();
        }
        List<ConsoleEntry> all = new ArrayList<>(deque);
        List<ConsoleEntry> result = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0 && result.size() < limit; i--) {
            result.add(all.get(i));
        }
        return result;
    }

    private void record(Long instanceId, ConsoleEntry entry) {
        histories.computeIfAbsent(instanceId, k -> new ArrayDeque<>()).addLast(entry);
        Deque<ConsoleEntry> deque = histories.get(instanceId);
        synchronized (deque) {
            while (deque.size() > HISTORY_LIMIT) {
                deque.removeFirst();
            }
        }
    }

    /** 控制台历史条目 */
    public record ConsoleEntry(long timestamp, String command, String output, boolean error) {
    }
}
