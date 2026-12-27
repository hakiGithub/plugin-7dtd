package com.gameplatform.plugin.sdtd.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;
import com.gameplatform.plugin.service.InstanceFileService;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import com.gameplatform.plugin.service.FileAccessService.FileInfo;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Modlet 管理服务：Mods/ 目录列表、ModInfo 解析、目录安装、上传安装、启停与删除（ADR-0003）
 * <p>
 * modlet 是事件上报的前置条件（游戏端需部署 CSMM-Patrons 等 modlet）。
 * zip 安装采用「下载/接收 → 本地解压 → 逐文件 uploadLocalFile」路径，
 * 兼容 zip 内带或不带顶层目录两种打包方式。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SdtdModletService {

    private static final String MOD_INFO_FILE = "ModInfo.xml";
    private static final Pattern MOD_INFO_FIELD =
            Pattern.compile("<([Nn]ame|[Vv]ersion|[Aa]uthor|[Dd]escription)\\s+value=\"([^\"]*)\"");
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofMinutes(5);

    private final InstanceFileService instanceFileService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** 列出已安装 modlet */
    public List<InstalledModlet> listInstalled(long instanceId) {
        List<InstalledModlet> result = new ArrayList<>();
        for (FileInfo info : listModsDir(instanceId)) {
            if (!info.isDirectory()) {
                continue;
            }
            String dirName = info.getName();
            boolean enabled = !dirName.endsWith(".disabled");
            InstalledModlet modlet = new InstalledModlet();
            modlet.setDirName(dirName);
            modlet.setEnabled(enabled);
            ModInfo modInfo = readModInfo(instanceId, dirName);
            if (modInfo != null) {
                modlet.setName(firstNonBlank(modInfo.getName(), dirName));
                modlet.setVersion(modInfo.getVersion());
                modlet.setAuthor(modInfo.getAuthor());
                modlet.setDescription(modInfo.getDescription());
            } else {
                modlet.setName(dirName);
            }
            result.add(modlet);
        }
        result.sort(Comparator.comparing(InstalledModlet::getDirName));
        return result;
    }

    /** modlet 目录清单（classpath: modlet-catalog.json） */
    public List<CatalogEntry> catalog() {
        try (InputStream in = new ClassPathResource("modlet-catalog.json").getInputStream()) {
            CollectionType type = objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, CatalogEntry.class);
            return objectMapper.readValue(in, type);
        } catch (Exception e) {
            log.warn("读取 modlet 目录清单失败", e);
            return List.of();
        }
    }

    /** 从目录清单安装（下载 zip → 解压 → 上传） */
    public InstalledModlet installFromCatalog(long instanceId, String catalogName) {
        CatalogEntry entry = catalog().stream()
                .filter(c -> c.getName().equals(catalogName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("目录中不存在该 modlet: " + catalogName));
        return installFromUrl(instanceId, entry.getDownloadUrl(), entry.getName());
    }

    /** 上传 zip 安装 */
    public InstalledModlet installFromUpload(long instanceId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件为空");
        }
        try (ZipInputStream zip = new ZipInputStream(file.getInputStream())) {
            String root = extractAndUpload(instanceId, zip);
            return buildInstalled(instanceId, root);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("安装上传的 modlet 失败: " + e.getMessage(), e);
        }
    }

    /** 从 URL 安装 */
    public InstalledModlet installFromUrl(long instanceId, String url, String displayName) {
        try {
            HttpResponse<byte[]> response = httpClient.send(HttpRequest.newBuilder()
                            .uri(URI.create(url))
                            .timeout(DOWNLOAD_TIMEOUT)
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("下载 modlet 失败: HTTP " + response.statusCode());
            }
            try (ZipInputStream zip = new ZipInputStream(
                    new java.io.ByteArrayInputStream(response.body()))) {
                String root = extractAndUpload(instanceId, zip);
                log.info("已安装 modlet: instanceId={}, name={}, url={}", instanceId, displayName, url);
                return buildInstalled(instanceId, root);
            }
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("安装 modlet 失败: " + e.getMessage(), e);
        }
    }

    /** 启用/停用 modlet（目录改名 .disabled） */
    public void setEnabled(long instanceId, String dirName, boolean enabled) {
        String current = enabled ? dirName : requireDisabled(dirName);
        String target = enabled ? stripDisabled(dirName) : dirName + ".disabled";
        instanceFileService.moveFile(instanceId,
                SdtdConstants.MODS_DIR + "/" + current,
                SdtdConstants.MODS_DIR + "/" + target);
    }

    /** 删除 modlet 目录 */
    public void delete(long instanceId, String dirName) {
        instanceFileService.deleteDirectory(instanceId,
                SdtdConstants.MODS_DIR + "/" + dirName, true);
    }

    /** 读取单个 modlet 信息 */
    public ModInfo modInfo(long instanceId, String dirName) {
        return readModInfo(instanceId, stripDisabled(dirName));
    }

    // ============ 内部实现 ============

    private List<FileInfo> listModsDir(long instanceId) {
        try {
            return instanceFileService.listFiles(instanceId, SdtdConstants.MODS_DIR);
        } catch (Exception e) {
            log.warn("列出 Mods 目录失败（可能尚未部署）: instanceId={}, {}", instanceId, e.getMessage());
            return List.of();
        }
    }

    /** 解压 zip 并逐文件上传，返回 modlet 根目录名 */
    private String extractAndUpload(long instanceId, ZipInputStream zip) throws Exception {
        String root = null;
        Path tempDir = Files.createTempDirectory("sdtd-modlet-");
        try {
            // 1) 先解压到本地临时目录（zip 流不可回读，必须一次性完成）
            List<Path> extracted = new ArrayList<>();
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String entryName = normalize(entry.getName());
                if (entryName.isBlank() || entryName.startsWith("/") || entryName.contains("..")) {
                    continue;
                }
                Path target = tempDir.resolve(entryName).normalize();
                if (!target.startsWith(tempDir)) {
                    continue;
                }
                Files.createDirectories(target.getParent());
                try (InputStream in = zip) {
                    Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                extracted.add(target);
                if (root == null) {
                    // 顶层目录即 modlet 名；无顶层目录时后续用第一个文件所在目录
                    root = entryName.contains("/") ? entryName.substring(0, entryName.indexOf('/')) : "";
                }
            }
            if (extracted.isEmpty()) {
                throw new IllegalArgumentException("zip 中没有可用文件");
            }
            if (root == null || root.isBlank()) {
                root = "CustomModlet-" + System.currentTimeMillis();
            }
            // 2) 逐文件上传到 Mods/<root>/...
            for (Path local : extracted) {
                String relative = tempDir.relativize(local).toString().replace('\\', '/');
                instanceFileService.uploadLocalFile(instanceId,
                        SdtdConstants.MODS_DIR + "/" + root + "/" + relative,
                        local.toAbsolutePath().toString());
            }
            return root;
        } finally {
            deleteRecursively(tempDir);
        }
    }

    private InstalledModlet buildInstalled(long instanceId, String root) {
        ModInfo info = readModInfo(instanceId, root);
        InstalledModlet modlet = new InstalledModlet();
        modlet.setDirName(root);
        modlet.setEnabled(true);
        modlet.setName(info != null ? firstNonBlank(info.getName(), root) : root);
        if (info != null) {
            modlet.setVersion(info.getVersion());
            modlet.setAuthor(info.getAuthor());
            modlet.setDescription(info.getDescription());
        }
        return modlet;
    }

    private ModInfo readModInfo(long instanceId, String dirName) {
        try {
            String xml = instanceFileService.readTextFile(instanceId,
                    SdtdConstants.MODS_DIR + "/" + dirName + "/" + MOD_INFO_FILE);
            if (xml == null || xml.isBlank()) {
                return null;
            }
            ModInfo info = new ModInfo();
            Matcher m = MOD_INFO_FIELD.matcher(xml);
            while (m.find()) {
                String field = m.group(1).toLowerCase();
                String value = m.group(2);
                switch (field) {
                    case "name" -> info.setName(value);
                    case "version" -> info.setVersion(value);
                    case "author" -> info.setAuthor(value);
                    case "description" -> info.setDescription(value);
                    default -> {
                    }
                }
            }
            return info;
        } catch (Exception e) {
            return null;
        }
    }

    private String requireDisabled(String dirName) {
        if (!dirName.endsWith(".disabled")) {
            throw new IllegalArgumentException("modlet 未处于停用状态: " + dirName);
        }
        return dirName;
    }

    private String stripDisabled(String dirName) {
        return dirName.endsWith(".disabled")
                ? dirName.substring(0, dirName.length() - ".disabled".length())
                : dirName;
    }

    private static String normalize(String entryName) {
        return entryName.replace('\\', '/');
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }

    private static void deleteRecursively(Path dir) {
        try (Stream<Path> stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (Exception ignored) {
        }
    }

    /** 已安装 modlet 视图 */
    @Data
    public static class InstalledModlet {
        private String dirName;
        private String name;
        private String version;
        private String author;
        private String description;
        private boolean enabled;
    }

    /** ModInfo.xml 解析结果 */
    @Data
    public static class ModInfo {
        private String name;
        private String version;
        private String author;
        private String description;
    }

    /** 目录清单条目 */
    @Data
    public static class CatalogEntry {
        private String name;
        private String version;
        private String description;
        private String author;
        private String downloadUrl;
    }
}
