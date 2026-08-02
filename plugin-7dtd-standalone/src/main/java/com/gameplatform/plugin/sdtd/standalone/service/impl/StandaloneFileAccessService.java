package com.gameplatform.plugin.sdtd.standalone.service.impl;

import com.gameplatform.plugin.api.FileAccessService;
import com.gameplatform.plugin.api.FileInfo;
import com.gameplatform.plugin.api.CommandResult;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * standalone 模式 FileAccessService 实现 - 直接读写本机文件系统。
 * <p>
 * 仅用于本地调试,不要在生产环境使用 - 无权限隔离、无审计。
 * </p>
 */
@Service
public class StandaloneFileAccessService implements FileAccessService {

    private Path resolve(Long hostId, String remotePath) {
        // standalone 模式 hostId 不参与路径解析,直接使用 remotePath
        // 出于安全考虑,限制在 standalone.workdir 系统属性或 java.io.tmpdir 下
        String base = System.getProperty("standalone.workdir",
                System.getProperty("java.io.tmpdir") + "/sdtd-standalone");
        Path baseDir = Paths.get(base).toAbsolutePath().normalize();
        Path resolved = baseDir.resolve(remotePath).normalize();
        if (!resolved.startsWith(baseDir)) {
            throw new IllegalArgumentException("Path traversal detected: " + remotePath);
        }
        return resolved;
    }

    @Override
    public String readTextFile(Long hostId, String remotePath) {
        try {
            return Files.readString(resolve(hostId, remotePath));
        } catch (IOException e) {
            throw new RuntimeException("readTextFile failed: " + remotePath, e);
        }
    }

    @Override
    public String readTextFile(Long hostId, String remotePath, Charset charset) {
        try {
            return Files.readString(resolve(hostId, remotePath), charset);
        } catch (IOException e) {
            throw new RuntimeException("readTextFile failed: " + remotePath, e);
        }
    }

    @Override
    public void writeTextFile(Long hostId, String remotePath, String content) {
        try {
            Path p = resolve(hostId, remotePath);
            Files.createDirectories(p.getParent());
            Files.writeString(p, content);
        } catch (IOException e) {
            throw new RuntimeException("writeTextFile failed: " + remotePath, e);
        }
    }

    @Override
    public byte[] downloadFileToMemory(Long hostId, String remotePath) {
        try {
            return Files.readAllBytes(resolve(hostId, remotePath));
        } catch (IOException e) {
            throw new RuntimeException("downloadFileToMemory failed: " + remotePath, e);
        }
    }

    @Override
    public byte[] getFileBytes(Long hostId, String remotePath, long offset, long length) {
        byte[] all = downloadFileToMemory(hostId, remotePath);
        int from = (int) Math.max(0, offset);
        int to = (int) Math.min(all.length, offset + length);
        if (from >= to) return new byte[0];
        byte[] out = new byte[to - from];
        System.arraycopy(all, from, out, 0, out.length);
        return out;
    }

    @Override
    public void uploadFile(Long hostId, String remotePath, MultipartFile file) {
        try {
            Path p = resolve(hostId, remotePath);
            Files.createDirectories(p.getParent());
            file.transferTo(p);
        } catch (IOException e) {
            throw new RuntimeException("uploadFile failed: " + remotePath, e);
        }
    }

    @Override
    public void uploadLocalFile(Long hostId, String remotePath, String localPath) {
        try {
            Path src = Paths.get(localPath);
            Path dst = resolve(hostId, remotePath);
            Files.createDirectories(dst.getParent());
            Files.copy(src, dst);
        } catch (IOException e) {
            throw new RuntimeException("uploadLocalFile failed: " + remotePath, e);
        }
    }

    @Override
    public void downloadFile(Long hostId, String remotePath, String localPath) {
        try {
            Path src = resolve(hostId, remotePath);
            Path dst = Paths.get(localPath);
            Files.createDirectories(dst.getParent());
            Files.copy(src, dst);
        } catch (IOException e) {
            throw new RuntimeException("downloadFile failed: " + remotePath, e);
        }
    }

    @Override
    public void deleteFile(Long hostId, String remotePath) {
        try {
            Files.deleteIfExists(resolve(hostId, remotePath));
        } catch (IOException e) {
            throw new RuntimeException("deleteFile failed: " + remotePath, e);
        }
    }

    @Override
    public void moveFile(Long hostId, String oldPath, String newPath) {
        try {
            Files.move(resolve(hostId, oldPath), resolve(hostId, newPath));
        } catch (IOException e) {
            throw new RuntimeException("moveFile failed: " + oldPath + " -> " + newPath, e);
        }
    }

    @Override
    public List<FileInfo> listFiles(Long hostId, String remotePath) {
        try {
            Path dir = resolve(hostId, remotePath);
            if (!Files.exists(dir)) return Collections.emptyList();
            return Files.list(dir).map(p -> {
                FileInfo info = new FileInfo();
                info.setName(p.getFileName().toString());
                info.setPath(p.toString());
                info.setDirectory(Files.isDirectory(p));
                try {
                    info.setSize(Files.size(p));
                    info.setLastModified(Files.getLastModifiedTime(p).toMillis());
                } catch (IOException ignored) { }
                return info;
            }).collect(java.util.stream.Collectors.toList());
        } catch (IOException e) {
            throw new RuntimeException("listFiles failed: " + remotePath, e);
        }
    }

    @Override
    public void createDirectory(Long hostId, String remotePath) {
        try {
            Files.createDirectories(resolve(hostId, remotePath));
        } catch (IOException e) {
            throw new RuntimeException("createDirectory failed: " + remotePath, e);
        }
    }

    @Override
    public void deleteDirectory(Long hostId, String remotePath, boolean recursive) {
        try {
            Path dir = resolve(hostId, remotePath);
            if (recursive) {
                Files.walk(dir)
                        .sorted(java.util.Comparator.reverseOrder())
                        .forEach(p -> {
                            try { Files.deleteIfExists(p); } catch (IOException ignored) { }
                        });
            } else {
                Files.deleteIfExists(dir);
            }
        } catch (IOException e) {
            throw new RuntimeException("deleteDirectory failed: " + remotePath, e);
        }
    }

    @Override
    public boolean exists(Long hostId, String remotePath) {
        return Files.exists(resolve(hostId, remotePath));
    }

    @Override
    public FileInfo getFileInfo(Long hostId, String remotePath) {
        Path p = resolve(hostId, remotePath);
        FileInfo info = new FileInfo();
        info.setName(p.getFileName().toString());
        info.setPath(p.toString());
        info.setDirectory(Files.isDirectory(p));
        try {
            info.setSize(Files.size(p));
            info.setLastModified(Files.getLastModifiedTime(p).toMillis());
        } catch (IOException ignored) { }
        return info;
    }

    @Override
    public long tailFile(Long hostId, String remotePath, long offset, Charset charset, Consumer<String> lineConsumer) {
        // 简化实现: 一次性读全部并按行回调,真实场景应用 RandomAccessFile + 轮询
        try {
            List<String> lines = Files.readAllLines(resolve(hostId, remotePath), charset);
            for (int i = (int) Math.max(0, offset); i < lines.size(); i++) {
                lineConsumer.accept(lines.get(i));
            }
            return lines.size();
        } catch (IOException e) {
            throw new RuntimeException("tailFile failed: " + remotePath, e);
        }
    }

    @Override
    public CommandResult executeCommand(Long hostId, String command, long timeoutMs) {
        // 简化实现: 不真正执行,返回占位结果
        CommandResult result = new CommandResult();
        result.setSuccess(true);
        result.setExitCode(0);
        result.setOutput("[standalone] command not actually executed: " + command);
        result.setError("");
        return result;
    }

    @Override
    public CommandResult executeCommand(Long hostId, String command) {
        return executeCommand(hostId, command, 30000L);
    }
}
