package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.service.SdtdModletService;
import org.springframework.beans.factory.annotation.Autowired;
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
    public Result<List<Map<String, Object>>> list(@RequestParam long instanceId) {
        return Result.success(modletService.listInstalled(instanceId));
    }

    @GetMapping("/catalog")
    public Result<List<SdtdModletService.CatalogItem>> catalog() {
        return Result.success(modletService.listCatalog());
    }

    @PostMapping("/upload")
    public Result<?> upload(@RequestParam long instanceId,
                                    @RequestParam(required = false) String modletName,
                                    @RequestParam("file") MultipartFile file) {
        try {
            String name = modletService.deployZip(instanceId, file, modletName);
            return Result.success(Map.of("deployed", true, "name", name));
        } catch (Exception e) {
            return Result.fail(e.getMessage() != null ? e.getMessage() : "服务器内部错误");
        }
    }

    @PostMapping("/install")
    public Result<?> installFromCatalog(@RequestParam long instanceId,
                                                @RequestParam String catalogId) {
        try {
            String name = modletService.installFromCatalog(instanceId, catalogId);
            return Result.success(Map.of("installed", true, "name", name));
        } catch (Exception e) {
            return Result.fail(e.getMessage() != null ? e.getMessage() : "服务器内部错误");
        }
    }

    @DeleteMapping("/{name}")
    public Result<?> delete(@RequestParam long instanceId,
                                    @PathVariable String name) {
        try {
            modletService.deleteModlet(instanceId, name);
            return Result.success();
        } catch (Exception e) {
            return Result.fail(e.getMessage() != null ? e.getMessage() : "服务器内部错误");
        }
    }

    @PostMapping("/{name}/enable")
    public Result<?> enable(@RequestParam long instanceId,
                                    @PathVariable String name) {
        try {
            modletService.enableModlet(instanceId, name);
            return Result.success(Map.of("enabled", true, "name", name));
        } catch (Exception e) {
            return Result.fail(e.getMessage() != null ? e.getMessage() : "服务器内部错误");
        }
    }

    @PostMapping("/{name}/disable")
    public Result<?> disable(@RequestParam long instanceId,
                                     @PathVariable String name) {
        try {
            modletService.disableModlet(instanceId, name);
            return Result.success(Map.of("disabled", true, "name", name));
        } catch (Exception e) {
            return Result.fail(e.getMessage() != null ? e.getMessage() : "服务器内部错误");
        }
    }

    @GetMapping("/{name}/info")
    public Result<?> info(@RequestParam long instanceId,
                                  @PathVariable String name) {
        SdtdModletService.ModInfo info = modletService.parseModInfo(instanceId, name, true);
        if (info == null) {
            // 可能是禁用态
            info = modletService.parseModInfo(instanceId, name, false);
        }
        if (info == null) {
            return Result.fail("未找到 ModInfo.xml");
        }
        return Result.success(info);
    }
}
