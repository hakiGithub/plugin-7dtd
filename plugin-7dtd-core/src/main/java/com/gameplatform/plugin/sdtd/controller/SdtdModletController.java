package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.sdtd.service.SdtdModletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * M7 modlet 文件管理控制器。
 * <p>
 * 操作游戏服务器 Mods/ 目录。路径前缀 {@code /api/plugin/sdtd/mods}。
 * 部署走 Java 解压 + 逐文件上传(ADR-0005 实施修正: SPI 不暴露远程绝对路径,远程 unzip 暂缓)。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/mods")
public class SdtdModletController {

    private final SdtdModletService modletService;

    @Autowired
    public SdtdModletController(SdtdModletService modletService) {
        this.modletService = modletService;
    }

    @GetMapping
    public List<Map<String, Object>> list(@RequestParam long instanceId) {
        return modletService.listInstalled(instanceId);
    }

    @GetMapping("/catalog")
    public List<SdtdModletService.CatalogItem> catalog() {
        return modletService.listCatalog();
    }

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam long instanceId,
                                    @RequestParam(required = false) String modletName,
                                    @RequestParam("file") MultipartFile file) {
        try {
            String name = modletService.deployZip(instanceId, file, modletName);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("deployed", true, "name", name));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/install")
    public ResponseEntity<?> installFromCatalog(@RequestParam long instanceId,
                                                @RequestParam String catalogId) {
        try {
            String name = modletService.installFromCatalog(instanceId, catalogId);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("installed", true, "name", name));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{name}")
    public ResponseEntity<?> delete(@RequestParam long instanceId,
                                    @PathVariable String name) {
        try {
            modletService.deleteModlet(instanceId, name);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{name}/enable")
    public ResponseEntity<?> enable(@RequestParam long instanceId,
                                    @PathVariable String name) {
        try {
            modletService.enableModlet(instanceId, name);
            return ResponseEntity.ok(Map.of("enabled", true, "name", name));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{name}/disable")
    public ResponseEntity<?> disable(@RequestParam long instanceId,
                                     @PathVariable String name) {
        try {
            modletService.disableModlet(instanceId, name);
            return ResponseEntity.ok(Map.of("disabled", true, "name", name));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{name}/info")
    public ResponseEntity<?> info(@RequestParam long instanceId,
                                  @PathVariable String name) {
        SdtdModletService.ModInfo info = modletService.parseModInfo(instanceId, name, true);
        if (info == null) {
            // 可能是禁用态
            info = modletService.parseModInfo(instanceId, name, false);
        }
        if (info == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "未找到 ModInfo.xml"));
        }
        return ResponseEntity.ok(info);
    }
}
