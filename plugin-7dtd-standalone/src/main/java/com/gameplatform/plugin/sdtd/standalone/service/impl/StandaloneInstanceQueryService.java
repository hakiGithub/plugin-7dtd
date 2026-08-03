package com.gameplatform.plugin.sdtd.standalone.service.impl;

import com.gameplatform.plugin.service.InstanceQueryService;
import com.gameplatform.vo.InstanceVO;
import com.gameplatform.plugin.sdtd.standalone.service.StandaloneInstanceStore;
import com.gameplatform.plugin.sdtd.standalone.service.StandaloneInstanceStore.StandaloneInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * standalone 模式 InstanceQueryService 占位实现 - 基于 {@link StandaloneInstanceStore}。
 * <p>
 * 所有实例操作仅更新内存状态,不真实启停进程。
 * 如需对接真实进程,可在 startInstance/stopInstance 内调用 ProcessBuilder 或 SSH。
 * </p>
 */
@Service
public class StandaloneInstanceQueryService implements InstanceQueryService {

    private final StandaloneInstanceStore store;

    @Autowired
    public StandaloneInstanceQueryService(StandaloneInstanceStore store) {
        this.store = store;
    }

    private InstanceVO toVO(StandaloneInstance inst) {
        InstanceVO vo = new InstanceVO();
        vo.setId(inst.getId());
        vo.setInstanceName(inst.getName());
        vo.setGameCode(inst.getGameCode() != null ? inst.getGameCode() : "sdtd");
        vo.setHostId(inst.getHostId());
        vo.setInstallPath(inst.getInstallPath());
        vo.setStatus(inst.getStatus());
        vo.setRuntimeMetadata(inst.getRuntimeMetadata() != null ? inst.getRuntimeMetadata() : Collections.emptyMap());
        return vo;
    }

    @Override
    public InstanceVO getInstanceById(Long id) {
        return store.get(id).map(this::toVO).orElse(null);
    }

    @Override
    public List<InstanceVO> getInstancesByHostId(Long hostId) {
        return store.list().stream()
                .filter(i -> hostId.equals(i.getHostId()))
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<InstanceVO> getInstancesByGameId(Long gameId) {
        // standalone 模式无 gameId 概念,直接返回全部
        return store.list().stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public List<InstanceVO> listByGameCode(String gameCode) {
        return store.list().stream()
                .filter(i -> gameCode.equalsIgnoreCase(i.getGameCode()))
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public InstanceVO getInstanceStatus(Long id) {
        return getInstanceById(id);
    }

    @Override
    public boolean startInstance(Long id) {
        Optional<StandaloneInstance> opt = store.get(id);
        if (opt.isEmpty()) return false;
        store.updateStatus(id, "RUNNING");
        return true;
    }

    @Override
    public boolean stopInstance(Long id) {
        Optional<StandaloneInstance> opt = store.get(id);
        if (opt.isEmpty()) return false;
        store.updateStatus(id, "STOPPED");
        return true;
    }

    @Override
    public boolean restartInstance(Long id) {
        stopInstance(id);
        return startInstance(id);
    }

    @Override
    public String getInstanceLogs(Long id, int lines) {
        return "[standalone] no real logs available for instance " + id;
    }

    @Override
    public String executeCommand(Long id, String command) {
        // standalone 无真实游戏进程,对少数被插件解析的查询命令返回可解析的占位输出,
        // 使 status/players/blood-moon 等解析型端点产生有意义的数据(而非空/解析失败)。
        if (command != null) {
            String c = command.trim().toLowerCase();
            if (c.equals("gettime")) {
                // 模拟 7dtd gettime 输出: "Day 45, 08:30"。
                // 同时保留 'gettime' 子串(供 RCON 透传执行用例断言)与 "Day 45"(供血月解析)。
                return "[standalone] command 'gettime' executed -> Day 45, 08:30 (standalone mock time)";
            }
            if (c.equals("listplayers")) {
                // 模拟 listplayers 输出,供玩家列表解析
                return "EntityID: 100, PlayerID: 76561198000000001, PlayerName: Steve, Level: 42";
            }
        }
        return "[standalone] command '" + command + "' executed on instance " + id + " (no-op)";
    }
}
