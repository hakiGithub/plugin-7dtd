package com.gameplatform.plugin.sdtd.schedule;

import com.gameplatform.plugin.schedule.ScheduleDeclaration;
import com.gameplatform.plugin.schedule.ScheduledTaskDeclarationExtension;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * SDTD 定时计划声明（P1，ADR-0011 D5 / ADR-0005）
 * <p>
 * 随插件分发的默认计划，按 {@code pluginId:key} upsert（用户改过的跳过、删过的不会复活），
 * 加载后在主应用「定时任务」页可见可管理。
 *
 * <p>为什么只声明「与实例无关」的计划：
 * 声明式计划在插件加载时注册，此时并不知道用户要管理哪些实例。
 * 需要绑定具体实例的玩法（自动存档、重启提示）由用户在定时任务页基于
 * {@link SdtdCommandScheduleHandler} / {@link SdtdRestartNoticeScheduleHandler}
 * 通过编程式 API 创建，payload 里带 instanceId。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Slf4j
@Component
public class SdtdScheduleDeclarationExtension implements ScheduledTaskDeclarationExtension {

    @Override
    public List<ScheduleDeclaration> getScheduleDeclarations() {
        return List.of(
                // 每天凌晨 4 点保存世界（7DTD 自带周期存档，这里作为兜底）；
                // instanceId 由用户在计划详情页补齐，未补齐时 Handler 会明确报错
                ScheduleDeclaration.builder()
                        .key(SdtdScheduleConstants.SCHEDULE_DAILY_SAVE)
                        .name("每日自动保存世界")
                        .handlerKey(SdtdScheduleConstants.HANDLER_COMMAND)
                        .cron("0 0 4 * * ?")
                        .payload(Map.of(
                                SdtdScheduleConstants.FIELD_COMMAND, "saveworld"))
                        .enabled(false)
                        .build(),

                // 每晚 23:50 广播重启提示，给玩家 15 分钟存档窗口
                ScheduleDeclaration.builder()
                        .key(SdtdScheduleConstants.SCHEDULE_NIGHTLY_RESTART_NOTICE)
                        .name("每晚重启倒计时广播")
                        .handlerKey(SdtdScheduleConstants.HANDLER_RESTART_NOTICE)
                        .cron("0 50 23 * * ?")
                        .payload(Map.of(
                                SdtdScheduleConstants.FIELD_NOTICE_MINUTES, List.of(15, 10, 5, 1),
                                SdtdScheduleConstants.FIELD_MESSAGE,
                                "服务器将在 {minutes} 分钟后重启，请注意保存进度"))
                        .enabled(false)
                        .build()
        );
    }
}
