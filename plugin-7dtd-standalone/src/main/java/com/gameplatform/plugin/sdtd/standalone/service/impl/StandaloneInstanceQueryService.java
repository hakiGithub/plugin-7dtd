package com.gameplatform.plugin.sdtd.standalone.service.impl;

import com.gameplatform.plugin.api.InstanceQueryService;
import com.gameplatform.plugin.api.InstanceVO;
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
        vo.setName(inst.getName());
        vo.setGameCode(inst.getGameCode() != null ? inst.getGameCode() : "sdtd");
        vo.setHostId(inst.getHostId());
        vo.setInstallPath(inst.getInstallPath());
        vo.setRuntimeType(inst.getRuntimeType());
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
        return "[standalone] command '" + command + "' executed on instance " + id + " (no-op)";
    }
}
