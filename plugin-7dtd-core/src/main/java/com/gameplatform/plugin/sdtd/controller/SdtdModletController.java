package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.sdtd.SdtdConstants;
import com.gameplatform.plugin.sdtd.service.SdtdModletService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Modlet 管理接口：Mods/ 目录列表、目录安装、上传安装、启停、删除、详情
 * <p>
 * modlet 是事件系统的前置条件（ADR-0003），游戏端需关闭 EAC 后安装 CSMM-Patrons 等 modlet。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@RestController
@RequestMapping(SdtdConstants.API_PREFIX)
@RequiredArgsConstructor
public class SdtdModletController {

    private final SdtdModletService modletService;

    @GetMapping("/instances/{instanceId}/mods")
    public Result<List<SdtdModletService.InstalledModlet>> list(@PathVariable long instanceId) {
        return Result.success(modletService.listInstalled(instanceId));
    }

    @GetMapping("/mods/catalog")
    public Result<List<SdtdModletService.CatalogEntry>> catalog() {
        return Result.success(modletService.catalog());
    }

    @PostMapping("/instances/{instanceId}/mods/install-catalog")
    public Result<SdtdModletService.InstalledModlet> installFromCatalog(
            @PathVariable long instanceId, @RequestBody CatalogInstallRequest request) {
        return Result.success(modletService.installFromCatalog(instanceId, request.getName()));
    }

    @PostMapping(value = "/instances/{instanceId}/mods/install-upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<SdtdModletService.InstalledModlet> installFromUpload(
            @PathVariable long instanceId, @RequestParam("file") MultipartFile file) {
        return Result.success(modletService.installFromUpload(instanceId, file));
    }

    @PostMapping("/instances/{instanceId}/mods/{dirName}/enable")
    public Result<Void> enable(@PathVariable long instanceId, @PathVariable String dirName) {
        modletService.setEnabled(instanceId, dirName, true);
        return Result.success();
    }

    @PostMapping("/instances/{instanceId}/mods/{dirName}/disable")
    public Result<Void> disable(@PathVariable long instanceId, @PathVariable String dirName) {
        modletService.setEnabled(instanceId, dirName, false);
        return Result.success();
    }

    @DeleteMapping("/instances/{instanceId}/mods/{dirName}")
    public Result<Void> delete(@PathVariable long instanceId, @PathVariable String dirName) {
        modletService.delete(instanceId, dirName);
        return Result.success();
    }

    @GetMapping("/instances/{instanceId}/mods/{dirName}/info")
    public Result<SdtdModletService.ModInfo> info(@PathVariable long instanceId,
                                                  @PathVariable String dirName) {
        SdtdModletService.ModInfo modInfo = modletService.modInfo(instanceId, dirName);
        if (modInfo == null) {
            return Result.fail("无法读取 ModInfo.xml: " + dirName);
        }
        return Result.success(modInfo);
    }

    /** 目录安装请求体 */
    @Data
    public static class CatalogInstallRequest {
        private String name;
    }
}
