package com.gameplatform.plugin.sdtd.standalone.service.impl;

import com.gameplatform.plugin.service.FileAccessService.FileInfo;
import com.gameplatform.plugin.service.InstanceFileService;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * standalone 模式 InstanceFileService 实现 - 直接读写本机文件系统。
 * <p>
 * 仅用于本地调试,不要在生产环境使用 - 无权限隔离、无审计。
 * 文件路径命名空间: {@code ${standalone.workdir}/<instanceId>/<remotePath>},
 * 通过 {@link #resolve} 的 startsWith 校验阻止路径穿越。
 * </p>
 */
@Service
public class StandaloneInstanceFileService implements InstanceFileService {

    private Path resolve(long instanceId, String remotePath) {
        String base = System.getProperty("standalone.workdir",
                System.getProperty("java.io.tmpdir") + "/sdtd-standalone");
        Path baseDir = Paths.get(base).toAbsolutePath().normalize();
        Path instanceDir = baseDir.resolve(String.valueOf(instanceId)).normalize();
        Path resolved = instanceDir.resolve(remotePath).normalize();
        if (!resolved.startsWith(instanceDir)) {
            throw new IllegalArgumentException("Path traversal detected: " + remotePath);
        }
        return resolved;
    }

    @Override
    public String readTextFile(long instanceId, String remotePath) {
        try {
            return Files.readString(resolve(instanceId, remotePath));
        } catch (IOException e) {
            throw new RuntimeException("readTextFile failed: " + remotePath, e);
        }
    }

    @Override
    public String readTextFile(long instanceId, String remotePath, Charset charset) {
        try {
            return Files.readString(resolve(instanceId, remotePath), charset);
        } catch (IOException e) {
            throw new RuntimeException("readTextFile failed: " + remotePath, e);
        }
    }

    @Override
    public void writeTextFile(long instanceId, String remotePath, String content) {
        try {
            Path p = resolve(instanceId, remotePath);
            Files.createDirectories(p.getParent());
            Files.writeString(p, content);
        } catch (IOException e) {
            throw new RuntimeException("writeTextFile failed: " + remotePath, e);
        }
    }

    @Override
    public void writeTextFile(long instanceId, String remotePath, String content, Charset charset) {
        try {
            Path p = resolve(instanceId, remotePath);
            Files.createDirectories(p.getParent());
            Files.writeString(p, content, charset);
        } catch (IOException e) {
            throw new RuntimeException("writeTextFile failed: " + remotePath, e);
        }
    }

    @Override
    public byte[] downloadFileToMemory(long instanceId, String remotePath) {
        try {
            return Files.readAllBytes(resolve(instanceId, remotePath));
        } catch (IOException e) {
            throw new RuntimeException("downloadFileToMemory failed: " + remotePath, e);
        }
    }

    @Override
    public byte[] getFileBytes(long instanceId, String remotePath, long offset, long length) {
        byte[] all = downloadFileToMemory(instanceId, remotePath);
        int from = (int) Math.max(0, offset);
        int to = (int) Math.min(all.length, offset + length);
        if (from >= to) return new byte[0];
        byte[] out = new byte[to - from];
        System.arraycopy(all, from, out, 0, out.length);
        return out;
    }

    @Override
    public void uploadLocalFile(long instanceId, String remotePath, String localPath) {
        try {
            Path src = Paths.get(localPath);
            Path dst = resolve(instanceId, remotePath);
            Files.createDirectories(dst.getParent());
            Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("uploadLocalFile failed: " + remotePath, e);
        }
    }

    @Override
    public void downloadFile(long instanceId, String remotePath, String localPath) {
        try {
            Path src = resolve(instanceId, remotePath);
            Path dst = Paths.get(localPath);
            Files.createDirectories(dst.getParent());
            Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("downloadFile failed: " + remotePath, e);
        }
    }

    @Override
    public void deleteFile(long instanceId, String remotePath) {
        try {
            Files.deleteIfExists(resolve(instanceId, remotePath));
        } catch (IOException e) {
            throw new RuntimeException("deleteFile failed: " + remotePath, e);
        }
    }

    @Override
    public void moveFile(long instanceId, String oldPath, String newPath) {
        try {
            Files.move(resolve(instanceId, oldPath), resolve(instanceId, newPath),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("moveFile failed: " + oldPath + " -> " + newPath, e);
        }
    }

    @Override
    public void copyFile(long instanceId, String srcPath, String dstPath) {
        try {
            Path src = resolve(instanceId, srcPath);
            Path dst = resolve(instanceId, dstPath);
            Files.createDirectories(dst.getParent());
            Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("copyFile failed: " + srcPath + " -> " + dstPath, e);
        }
    }

    @Override
    public boolean exists(long instanceId, String remotePath) {
        return Files.exists(resolve(instanceId, remotePath));
    }

    @Override
    public FileInfo getFileInfo(long instanceId, String remotePath) {
        Path p = resolve(instanceId, remotePath);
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
    public List<FileInfo> listFiles(long instanceId, String remotePath) {
        try {
            Path dir = resolve(instanceId, remotePath);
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
            }).collect(Collectors.toList());
        } catch (IOException e) {
            throw new RuntimeException("listFiles failed: " + remotePath, e);
        }
    }

    @Override
    public void createDirectory(long instanceId, String remotePath) {
        try {
            Files.createDirectories(resolve(instanceId, remotePath));
        } catch (IOException e) {
            throw new RuntimeException("createDirectory failed: " + remotePath, e);
        }
    }

    @Override
    public void deleteDirectory(long instanceId, String remotePath, boolean recursive) {
        try {
            Path dir = resolve(instanceId, remotePath);
            if (recursive) {
                if (Files.exists(dir)) {
                    Files.walk(dir)
                            .sorted(java.util.Comparator.reverseOrder())
                            .forEach(p -> {
                                try { Files.deleteIfExists(p); } catch (IOException ignored) { }
                            });
                }
            } else {
                Files.deleteIfExists(dir);
            }
        } catch (IOException e) {
            throw new RuntimeException("deleteDirectory failed: " + remotePath, e);
        }
    }

    @Override
    public void copyDirectory(long instanceId, String srcPath, String dstPath) {
        try {
            Path src = resolve(instanceId, srcPath);
            Path dst = resolve(instanceId, dstPath);
            if (!Files.exists(src)) return;
            Files.walk(src).forEach(p -> {
                try {
                    Path target = dst.resolve(src.relativize(p).toString());
                    if (Files.isDirectory(p)) {
                        Files.createDirectories(target);
                    } else {
                        Files.createDirectories(target.getParent());
                        Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException e) {
                    throw new RuntimeException("copyDirectory failed: " + srcPath + " -> " + dstPath, e);
                }
            });
        } catch (IOException e) {
            throw new RuntimeException("copyDirectory failed: " + srcPath + " -> " + dstPath, e);
        }
    }

    @Override
    public long tailFile(long instanceId, String remotePath, long offset, Charset charset,
                         Consumer<String> lineConsumer) {
        // 简化实现: 一次性读全部并按行回调,真实场景应用 RandomAccessFile + 轮询
        try {
            List<String> lines = Files.readAllLines(resolve(instanceId, remotePath), charset);
            for (int i = (int) Math.max(0, offset); i < lines.size(); i++) {
                lineConsumer.accept(lines.get(i));
            }
            return lines.size();
        } catch (IOException e) {
            throw new RuntimeException("tailFile failed: " + remotePath, e);
        }
    }

    @Override
    public String computeDigest(long instanceId, String remotePath, String algorithm) {
        try {
            byte[] data = Files.readAllBytes(resolve(instanceId, remotePath));
            MessageDigest md = MessageDigest.getInstance(algorithm);
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (IOException | java.security.NoSuchAlgorithmException e) {
            throw new RuntimeException("computeDigest failed: " + remotePath, e);
        }
    }
}
