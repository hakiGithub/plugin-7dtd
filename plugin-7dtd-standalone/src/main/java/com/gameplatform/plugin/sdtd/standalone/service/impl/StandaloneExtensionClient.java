package com.gameplatform.plugin.sdtd.standalone.service.impl;

import com.gameplatform.plugin.api.AbstractExtension;
import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.DuplicateExtensionException;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.api.exception.OptimisticLockException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * standalone 模式 ExtensionClient 占位实现 - 内存存储,无 pluginId 隔离。
 * <p>
 * 仅用于本地调试。生产环境务必走主应用的 ExtensionClient(绑定 pluginId,自动 group_name 过滤)。
 * </p>
 * <p>
 * 数据结构: Map(pluginId, Map(kind+name, AbstractExtension))
 * </p>
 */
@Component
public class StandaloneExtensionClient implements ExtensionClient {

    private static final String STANDALONE_PLUGIN_ID = "sdtd";

    private final Map<String, Map<String, AbstractExtension<?>>> store = new ConcurrentHashMap<>();
    private final Map<String, Long> versionStore = new ConcurrentHashMap<>();
    private final AtomicLong idSeq = new AtomicLong(1L);

    private String key(Class<?> cls, String name) {
        return cls.getSimpleName() + "#" + name;
    }

    private Map<String, AbstractExtension<?>> bucket() {
        return store.computeIfAbsent(STANDALONE_PLUGIN_ID, k -> new HashMap<>());
    }

    @Override
    public <T extends AbstractExtension<?>> void create(T ext) {
        String k = key(ext.getClass(), ext.getName());
        if (bucket().containsKey(k)) {
            throw new DuplicateExtensionException(STANDALONE_PLUGIN_ID, ext.getName());
        }
        if (ext.getId() == null) {
            ext.setId(String.valueOf(idSeq.getAndIncrement()));
        }
        ext.setVersion(0L);
        bucket().put(k, ext);
        versionStore.put(k, 0L);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends AbstractExtension<?>> void update(T ext) {
        String k = key(ext.getClass(), ext.getName());
        AbstractExtension<?> existing = bucket().get(k);
        if (existing == null) {
            throw new ExtensionNotFoundException(STANDALONE_PLUGIN_ID, ext.getName());
        }
        Long current = versionStore.get(k);
        if (ext.getVersion() == null || !ext.getVersion().equals(current)) {
            throw new OptimisticLockException(STANDALONE_PLUGIN_ID, ext.getName(),
                    ext.getVersion(), current);
        }
        ext.setVersion(current + 1);
        bucket().put(k, ext);
        versionStore.put(k, current + 1);
    }

    @Override
    public <T extends AbstractExtension<?>> void delete(Class<T> cls, String name) {
        if (bucket().remove(key(cls, name)) == null) {
            throw new ExtensionNotFoundException(STANDALONE_PLUGIN_ID, name);
        }
        versionStore.remove(key(cls, name));
    }

    @Override
    public <T extends AbstractExtension<?>> void deleteById(Class<T> cls, String id) {
        for (Map.Entry<String, AbstractExtension<?>> e : bucket().entrySet()) {
            if (id.equals(e.getValue().getId()) && cls.isInstance(e.getValue())) {
                bucket().remove(e.getKey());
                versionStore.remove(e.getKey());
                return;
            }
        }
        throw new ExtensionNotFoundException(STANDALONE_PLUGIN_ID, id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends AbstractExtension<?>> Optional<T> get(Class<T> cls, String name) {
        AbstractExtension<?> ext = bucket().get(key(cls, name));
        return ext == null ? Optional.empty() : Optional.of((T) ext);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends AbstractExtension<?>> Optional<T> getById(Class<T> cls, String id) {
        return bucket().values().stream()
                .filter(e -> id.equals(e.getId()) && cls.isInstance(e))
                .map(e -> (T) e)
                .findFirst();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends AbstractExtension<?>> List<T> list(Class<T> cls, ListOptions opts) {
        // 简化实现: 忽略分页/过滤,返回全部
        return listAll(cls);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends AbstractExtension<?>> List<T> listAll(Class<T> cls) {
        List<T> out = new ArrayList<>();
        for (AbstractExtension<?> e : bucket().values()) {
            if (cls.isInstance(e)) out.add((T) e);
        }
        return out;
    }

    @Override
    public long count(Class<? extends AbstractExtension<?>> cls, ListOptions opts) {
        return listAll(cls).size();
    }

    @Override
    public <T extends AbstractExtension<?>> T updateStatus(Class<T> cls, String name, String status) {
        Optional<T> opt = get(cls, name);
        if (opt.isEmpty()) {
            throw new ExtensionNotFoundException(STANDALONE_PLUGIN_ID, name);
        }
        T ext = opt.get();
        ext.setStatus(status);
        update(ext);
        return ext;
    }

    @Override
    public <T extends AbstractExtension<?>> T updateStatusById(Class<T> cls, String id, String status) {
        Optional<T> opt = getById(cls, id);
        if (opt.isEmpty()) {
            throw new ExtensionNotFoundException(STANDALONE_PLUGIN_ID, id);
        }
        T ext = opt.get();
        ext.setStatus(status);
        update(ext);
        return ext;
    }

    @Override
    public Set<String> getManagedTables() {
        // standalone 模式无真实表
        return new HashSet<>();
    }
}
