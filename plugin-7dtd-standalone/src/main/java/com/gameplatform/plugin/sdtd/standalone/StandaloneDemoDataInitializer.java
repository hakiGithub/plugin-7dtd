package com.gameplatform.plugin.sdtd.standalone;

import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.service.InstanceFileService;
import com.gameplatform.plugin.sdtd.extension.SdtdBanRecord;
import com.gameplatform.plugin.sdtd.extension.SdtdBanRecordSpec;
import com.gameplatform.plugin.sdtd.extension.SdtdPlayerWallet;
import com.gameplatform.plugin.sdtd.extension.SdtdPlayerWalletSpec;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTask;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTaskSpec;
import com.gameplatform.plugin.sdtd.extension.event.SdtdChatLog;
import com.gameplatform.plugin.sdtd.extension.event.SdtdChatLogSpec;
import com.gameplatform.plugin.sdtd.standalone.service.StandaloneInstanceStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * standalone 演示数据初始化 - 让 E2E / 本地调试开箱即有内容。
 * <p>
 * 仅写入内存态 / 本机文件(standalone 专用占位实现),不触碰主应用数据。
 * 注入: 默认实例(instanceId=1)、一个已装 modlet(BadCompanySM)、
 * 一个计划任务(daily-restart)、一条封禁记录(cheater_01)。
 * 这些都对应 mock-server 的Fixture,使真实 standalone 与 mock 的契约测试尽量对齐。
 * </p>
 */
@Component
public class StandaloneDemoDataInitializer {

    private static final Logger log = LoggerFactory.getLogger(StandaloneDemoDataInitializer.class);

    private final StandaloneInstanceStore store;
    private final InstanceFileService fileService;
    private final ExtensionClient client;

    @Autowired
    public StandaloneDemoDataInitializer(StandaloneInstanceStore store,
                                         InstanceFileService fileService,
                                         ExtensionClient client) {
        this.store = store;
        this.fileService = fileService;
        this.client = client;
    }

    @PostConstruct
    public void init() {
        store.seedDefaultInstance();
        seedModlet();
        seedScheduledTask();
        seedBan();
        seedWallet();
        seedChatEvent();
        log.info("standalone 演示数据初始化完成");
    }

    /**
     * 写入一个已装 modlet(BadCompanySM)的 ModInfo.xml,使 /mods 有内容且 enable/disable 可走通。
     * 启动前先清理可能残留的启用/禁用目录,避免重复条目导致 UI 测试 strict mode 失败。
     */
    private void seedModlet() {
        long instanceId = 1L;
        String xml = "<?xml version=\"1.0\"?>\n" +
                "<ModInfo>\n" +
                "  <Name>BadCompanySM</Name>\n" +
                "  <Version>1.2.1</Version>\n" +
                "  <Author>BadCompany</Author>\n" +
                "  <Description>Bad Company 服务器管理 modlet,提供管理指令与权限系统示例。</Description>\n" +
                "</ModInfo>\n";
        try {
            fileService.deleteDirectory(instanceId, "Mods/BadCompanySM.disabled", true);
            fileService.deleteDirectory(instanceId, "Mods/BadCompanySM", true);
            fileService.writeTextFile(instanceId, "Mods/BadCompanySM/ModInfo.xml", xml);
        } catch (Exception e) {
            log.warn("seed modlet 失败: {}", e.getMessage());
        }
    }

    /** 写入一个 daily-restart 计划任务,使 /scheduled-tasks 与 trigger 可走通 */
    private void seedScheduledTask() {
        SdtdScheduledTaskSpec spec = SdtdScheduledTaskSpec.builder()
                .displayName("daily-restart")
                .instanceId(1L)
                .cron("0 0 4 * * ?")
                .taskType("RESTART")
                .commandContent("restart")
                .enabled(true)
                .build();
        SdtdScheduledTask task = SdtdScheduledTask.builder()
                .name("daily-restart")
                .status("ACTIVE")
                .spec(spec)
                .build();
        try {
            client.create(task);
        } catch (Exception e) {
            log.warn("seed scheduled-task 失败: {}", e.getMessage());
        }
    }

    /** 写入一条 cheater_01 封禁记录,使 /players/bans 删除用例可走通 */
    private void seedBan() {
        SdtdBanRecordSpec spec = SdtdBanRecordSpec.builder()
                .targetType("PLAYER_NAME")
                .targetValue("76561198000000099")
                .playerName("Cheater")
                .reason("speed hack")
                .bannedAt(System.currentTimeMillis())
                .build();
        SdtdBanRecord record = SdtdBanRecord.builder()
                .name("cheater_01")
                .status("ACTIVE")
                .spec(spec)
                .build();
        try {
            client.create(record);
        } catch (Exception e) {
            log.warn("seed ban 失败: {}", e.getMessage());
        }
    }

    /** 写入 Steve 的钱包(余额 1000),与 mock-server fixture 对齐,供玩家统计钱包 tab 断言 */
    private void seedWallet() {
        SdtdPlayerWalletSpec spec = SdtdPlayerWalletSpec.builder()
                .steamId("76561198000000001")
                .playerName("Steve")
                .balance(1000L)
                .totalDeposited(1000L)
                .totalSpent(0L)
                .updatedAt(System.currentTimeMillis())
                .build();
        SdtdPlayerWallet wallet = SdtdPlayerWallet.builder()
                .name("76561198000000001")
                .status("ACTIVE")
                .spec(spec)
                .build();
        try {
            client.create(wallet);
        } catch (Exception e) {
            log.warn("seed wallet 失败: {}", e.getMessage());
        }
    }

    /** 写入一条 Steve 的聊天事件(message=hi),与 mock-server fixture 对齐,供玩家统计事件日志 tab 断言 */
    private void seedChatEvent() {
        SdtdChatLogSpec spec = SdtdChatLogSpec.builder()
                .instanceId(1L)
                .playerId("76561198000000001")
                .playerName("Steve")
                .message("hi")
                .channel("GLOBAL")
                .gameTimestamp(System.currentTimeMillis())
                .build();
        SdtdChatLog logEntry = SdtdChatLog.builder()
                .name("seed-chat-" + System.currentTimeMillis())
                .status("ACTIVE")
                .spec(spec)
                .build();
        try {
            client.create(logEntry);
        } catch (Exception e) {
            log.warn("seed chat event 失败: {}", e.getMessage());
        }
    }
}
