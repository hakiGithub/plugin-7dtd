package com.gameplatform.plugin.sdtd.standalone.controller;

import com.gameplatform.plugin.sdtd.standalone.service.StandaloneInstanceStore;
import com.gameplatform.plugin.sdtd.standalone.service.StandaloneInstanceStore.StandaloneInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * standalone 模式实例管理接口 - 实例信息存内存,前端经 localStorage 镜像。
 * <p>
 * 路径前缀 {@code /api/standalone/instances}。
 * 这是 plugin-7dtd-standalone 自己的接口,不与主应用路径冲突。
 * </p>
 */
@RestController
@RequestMapping("/api/standalone/instances")
public class StandaloneInstanceController {

    private final StandaloneInstanceStore store;

    @Autowired
    public StandaloneInstanceController(StandaloneInstanceStore store) {
        this.store = store;
    }

    @GetMapping
    public List<StandaloneInstance> list() {
        return store.list();
    }

    @GetMapping("/{id}")
    public ResponseEntity<StandaloneInstance> get(@PathVariable Long id) {
        return store.get(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<StandaloneInstance> create(@RequestBody StandaloneInstance body) {
        StandaloneInstance saved = store.create(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<StandaloneInstance> update(@PathVariable Long id,
                                                      @RequestBody StandaloneInstance body) {
        body.setId(id);
        return store.update(body)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        store.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/start")
    public Map<String, Object> start(@PathVariable Long id) {
        store.updateStatus(id, "RUNNING");
        return Map.of("id", id, "status", "RUNNING");
    }

    @PostMapping("/{id}/stop")
    public Map<String, Object> stop(@PathVariable Long id) {
        store.updateStatus(id, "STOPPED");
        return Map.of("id", id, "status", "STOPPED");
    }
}
