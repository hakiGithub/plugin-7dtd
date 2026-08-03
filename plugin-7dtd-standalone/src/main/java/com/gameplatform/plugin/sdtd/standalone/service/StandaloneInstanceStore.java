package com.gameplatform.plugin.sdtd.standalone.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * standalone 模式实例存储 - 纯内存,进程重启即丢。
 * <p>
 * 设计取舍: standalone 模式仅用于本地调试 / 独立部署的轻量场景,
 * 实例信息不需要持久化(生产环境走主应用 + 数据库)。
 * 如需持久化,可改为 SQLite / JSON 文件,接口签名不变。
 * </p>
 */
@Component
public class StandaloneInstanceStore {

    private final Map<Long, StandaloneInstance> db = new ConcurrentHashMap<>();
    private final AtomicLong idSeq = new AtomicLong(1L);

    public List<StandaloneInstance> list() {
        return new ArrayList<>(db.values());
    }

    public Optional<StandaloneInstance> get(Long id) {
        return Optional.ofNullable(db.get(id));
    }

    public StandaloneInstance create(StandaloneInstance body) {
        long id = idSeq.getAndIncrement();
        body.setId(id);
        if (body.getStatus() == null) body.setStatus("STOPPED");
        db.put(id, body);
        return body;
    }

    public Optional<StandaloneInstance> update(StandaloneInstance body) {
        if (body.getId() == null || !db.containsKey(body.getId())) {
            return Optional.empty();
        }
        db.put(body.getId(), body);
        return Optional.of(body);
    }

    public void delete(Long id) {
        db.remove(id);
    }

    public void updateStatus(Long id, String status) {
        StandaloneInstance inst = db.get(id);
        if (inst != null) inst.setStatus(status);
    }

    /**
     * 注入一个默认演示实例(供 E2E / 本地调试直接命中 instanceId=1)。
     * 同时把 id 序列推进到 2,避免与后续手动创建的实例 id 冲突。
     */
    public void seedDefaultInstance() {
        StandaloneInstance inst = new StandaloneInstance();
        inst.setId(1L);
        inst.setName("本地测试实例");
        inst.setGameCode("sdtd");
        inst.setHostId(1L);
        inst.setInstallPath(System.getProperty("standalone.workdir",
                System.getProperty("java.io.tmpdir") + "/sdtd-standalone") + "/1");
        inst.setRuntimeType("NATIVE");
        inst.setStatus("RUNNING");
        db.put(1L, inst);
        idSeq.set(2L);
    }

    /**
     * standalone 实例 POJO - 字段对齐主应用 InstanceVO 的最小子集。
     */
    public static class StandaloneInstance {
        private Long id;
        private String name;
        private String gameCode;
        private Long hostId;
        private String installPath;
        private String runtimeType;   // NATIVE / LINUXGSM / DOCKER
        private String status;        // RUNNING / STOPPED / STARTING / ERROR
        private Map<String, Object> runtimeMetadata;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getGameCode() { return gameCode; }
        public void setGameCode(String gameCode) { this.gameCode = gameCode; }
        public Long getHostId() { return hostId; }
        public void setHostId(Long hostId) { this.hostId = hostId; }
        public String getInstallPath() { return installPath; }
        public void setInstallPath(String installPath) { this.installPath = installPath; }
        public String getRuntimeType() { return runtimeType; }
        public void setRuntimeType(String runtimeType) { this.runtimeType = runtimeType; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Map<String, Object> getRuntimeMetadata() { return runtimeMetadata; }
        public void setRuntimeMetadata(Map<String, Object> runtimeMetadata) { this.runtimeMetadata = runtimeMetadata; }
    }
}
