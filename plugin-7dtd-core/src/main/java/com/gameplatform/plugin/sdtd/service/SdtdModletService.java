package com.gameplatform.plugin.sdtd.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gameplatform.plugin.service.FileAccessService.FileInfo;
import com.gameplatform.plugin.service.InstanceFileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * M7 modlet 文件管理 - 操作游戏服务器 Mods/ 目录。
 * <p>
 * 部署策略: Java 解压 zip 到本地临时目录,再逐文件 uploadLocalFile 到 Mods/{modletName}/。
 * 选择 Java 解压(而非 ADR-0005 原定的"远程 unzip 优先")的原因: InstanceFileService SPI 仅暴露
 * relativePath(相对游戏数据根),不暴露远程绝对路径,远程 unzip 命令无法可靠定位目标目录。
 * Java 解压跨 deployType 稳定,待 SPI 暴露绝对路径后可补远程 unzip 快速路径。
 * </p>
 */
@Service
public class SdtdModletService {

    private static final Logger log = LoggerFactory.getLogger(SdtdModletService.class);
    private static final String MODS_DIR = "Mods";
    private static final String DISABLED_SUFFIX = ".disabled";

    private final InstanceFileService fileService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Autowired
    public SdtdModletService(InstanceFileService fileService) {
        this.fileService = fileService;
    }

    /** 已装 modlet 列表(含启用状态 + 已装版本 + 仓库版本对比,仅展示不对比) */
    public List<Map<String, Object>> listInstalled(long instanceId) {
        List<Map<String, Object>> result = new ArrayList<>();
        List<FileInfo> entries = fileService.listFiles(instanceId, MODS_DIR);
        Map<String, CatalogItem> catalog = loadCatalogMap();
        for (FileInfo fi : entries) {
            if (!fi.isDirectory()) {
                continue; // Mods/ 下只有 modlet 目录; 忽略文件
            }
            String raw = fi.getName();
            boolean enabled = !raw.endsWith(DISABLED_SUFFIX);
            String name = enabled ? raw : raw.substring(0, raw.length() - DISABLED_SUFFIX.length());

            Map<String, Object> item = new java.util.HashMap<>();
            item.put("name", name);
            item.put("enabled", enabled);
            item.put("path", fi.getPath());
            item.put("lastModified", fi.getLastModified());

            ModInfo info = parseModInfo(instanceId, name, enabled);
            item.put("installedVersion", info == null ? null : info.version);
            item.put("author", info == null ? null : info.author);
            item.put("description", info == null ? null : info.description);

            CatalogItem cat = catalog.get(name);
            item.put("catalogVersion", cat == null ? null : cat.version);
            item.put("inCatalog", cat != null);
            result.add(item);
        }
        return result;
    }

    /** 自维护仓库清单 */
    public List<CatalogItem> listCatalog() {
        return new ArrayList<>(loadCatalogMap().values());
    }

    /** 上传 zip 并部署到 Mods/{modletName}/ */
    public String deployZip(long instanceId, MultipartFile file, String modletName) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("上传文件为空");
        }
        String name = (modletName == null || modletName.isBlank())
                ? stripZipName(file.getOriginalFilename()) : modletName;
        Path tmp = Files.createTempDirectory("sdtd-modlet-");
        try {
            Path zipPath = tmp.resolve(name + ".zip");
            file.transferTo(zipPath);
            unzipAndUpload(instanceId, zipPath, name);
            return name;
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** 从仓库清单下载并部署 */
    public String installFromCatalog(long instanceId, String catalogId) throws IOException, InterruptedException {
        CatalogItem item = loadCatalogMap().get(catalogId);
        if (item == null) {
            throw new IllegalArgumentException("仓库中无此 modlet: " + catalogId);
        }
        if (item.downloadUrl == null || item.downloadUrl.isBlank()) {
            throw new IllegalArgumentException("modlet 缺少 downloadUrl: " + catalogId);
        }
        Path tmp = Files.createTempDirectory("sdtd-modlet-dl-");
        try {
            Path zipPath = tmp.resolve(item.name + ".zip");
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(item.downloadUrl))
                    .timeout(java.time.Duration.ofMinutes(5))
                    .GET().build();
            HttpResponse<Path> resp = httpClient.send(req,
                    HttpResponse.BodyHandlers.ofFile(zipPath));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IOException("下载失败, HTTP " + resp.statusCode() + ": " + item.downloadUrl);
            }
            unzipAndUpload(instanceId, zipPath, item.name);
            return item.name;
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** 删除 modlet 目录(启用或禁用态均可) */
    public void deleteModlet(long instanceId, String modletName) {
        String dir = resolveModletDir(instanceId, modletName);
        fileService.deleteDirectory(instanceId, dir, true);
    }

    /** 启用(若存在 .disabled 同名目录则重命名回去) */
    public void enableModlet(long instanceId, String modletName) {
        String disabledDir = MODS_DIR + "/" + modletName + DISABLED_SUFFIX;
        if (fileService.exists(instanceId, disabledDir)) {
            fileService.moveFile(instanceId, disabledDir, MODS_DIR + "/" + modletName);
        }
    }

    /** 禁用(重命名为 .disabled 后缀) */
    public void disableModlet(long instanceId, String modletName) {
        String enabledDir = MODS_DIR + "/" + modletName;
        if (fileService.exists(instanceId, enabledDir)) {
            fileService.moveFile(instanceId, enabledDir, MODS_DIR + "/" + modletName + DISABLED_SUFFIX);
        }
    }

    /** 解析 ModInfo.xml(兼容启用/禁用目录) */
    public ModInfo parseModInfo(long instanceId, String modletName, boolean enabled) {
        String dir = MODS_DIR + "/" + (enabled ? modletName : modletName + DISABLED_SUFFIX);
        String rel = dir + "/ModInfo.xml";
        if (!fileService.exists(instanceId, rel)) {
            return null;
        }
        try {
            String xml = fileService.readTextFile(instanceId, rel);
            return parseModInfoXml(xml);
        } catch (Exception e) {
            log.warn("解析 ModInfo.xml 失败: instance={}, modlet={}", instanceId, modletName, e);
            return null;
        }
    }

    // ============= 内部工具 =============

    /** Java 解压 + 逐文件上传 */
    private void unzipAndUpload(long instanceId, Path zipPath, String modletName) throws IOException {
        String baseDir = MODS_DIR + "/" + modletName;
        fileService.createDirectory(instanceId, baseDir);
        try (InputStream fis = Files.newInputStream(zipPath);
             BufferedInputStream bis = new BufferedInputStream(fis);
             ZipInputStream zis = new ZipInputStream(bis)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                // 防 zip slip
                String entryName = entry.getName().replace('\\', '/');
                if (entryName.contains("..")) {
                    throw new IOException("非法的 zip 条目(含 ..): " + entryName);
                }
                String targetRel = baseDir + "/" + entryName;
                if (entry.isDirectory()) {
                    fileService.createDirectory(instanceId, targetRel);
                } else {
                    Path tmpFile = Files.createTempFile("sdtd-entry-", ".bin");
                    try {
                        Files.copy(zis, tmpFile, StandardCopyOption.REPLACE_EXISTING);
                        fileService.uploadLocalFile(instanceId, targetRel, tmpFile.toString());
                    } finally {
                        Files.deleteIfExists(tmpFile);
                    }
                }
                zis.closeEntry();
            }
        }
    }

    private String resolveModletDir(long instanceId, String modletName) {
        if (fileService.exists(instanceId, MODS_DIR + "/" + modletName)) {
            return MODS_DIR + "/" + modletName;
        }
        return MODS_DIR + "/" + modletName + DISABLED_SUFFIX;
    }

    private ModInfo parseModInfoXml(String xml) {
        ModInfo info = new ModInfo();
        // 简单标签提取(7dtd ModInfo.xml 用 <Name>/<Version>/<Description>/<Author>)
        info.name = textBetween(xml, "<Name>", "</Name>");
        info.version = textBetween(xml, "<Version>", "</Version>");
        info.description = textBetween(xml, "<Description>", "</Description>");
        info.author = textBetween(xml, "<Author>", "</Author>");
        return info;
    }

    private String textBetween(String xml, String start, String end) {
        int s = xml.indexOf(start);
        if (s < 0) return null;
        int e = xml.indexOf(end, s + start.length());
        if (e < 0) return null;
        return xml.substring(s + start.length(), e).trim();
    }

    private String stripZipName(String filename) {
        if (filename == null) return "modlet-" + System.currentTimeMillis();
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private void deleteRecursively(Path path) {
        try {
            if (Files.exists(path)) {
                Files.walk(path)
                        .sorted(java.util.Comparator.reverseOrder())
                        .forEach(p -> {
                            try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                        });
            }
        } catch (IOException e) {
            log.warn("清理临时目录失败: {}", path, e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, CatalogItem> loadCatalogMap() {
        Map<String, CatalogItem> map = new java.util.HashMap<>();
        try (InputStream is = getClass().getResourceAsStream("/modlet-catalog.json")) {
            if (is == null) {
                return map;
            }
            List<CatalogItem> list = objectMapper.readValue(is,
                    new TypeReference<List<CatalogItem>>() {});
            for (CatalogItem item : list) {
                map.put(item.name, item);
            }
        } catch (IOException e) {
            log.warn("加载 modlet-catalog.json 失败", e);
        }
        return map;
    }

    // ============= 数据类 =============

    public static class ModInfo {
        public String name;
        public String version;
        public String description;
        public String author;
    }

    public static class CatalogItem {
        public String name;
        public String version;
        public String description;
        public String author;
        public String downloadUrl;
    }
}
