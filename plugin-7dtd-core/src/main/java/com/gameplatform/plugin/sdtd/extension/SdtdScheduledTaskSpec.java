package com.gameplatform.plugin.sdtd.extension;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 七日杀计划任务配置 Spec - M5。
 * <p>
 * 由 SdtdTaskScheduler 加载并注册为 Spring CronTask,到点提交一次性 TaskHandler 到宿主 TaskService。
 * cron 用 Spring 6 字段格式: 秒 分 时 日 月 周。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdScheduledTaskSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 关联实例 ID */
    private Long instanceId;

    /** Cron 表达式(6 字段: 秒 分 时 日 月 周) */
    private String cron;

    /** 任务类型: BROADCAST / RESTART / RCON_COMMAND / BLOOD_MOON_REMINDER */
    private String taskType;

    /** 命令内容(广播文本 / RCON 命令 / 提醒消息模板) */
    private String commandContent;

    /** 任务显示名 */
    private String displayName;

    /** 启用 */
    private Boolean enabled;

    /** 上次执行时间(epoch millis) - 由调度器更新 */
    private Long lastExecutedAt;

    /** 上次执行结果(SUCCESS/FAILED/SKIPPED) - 由调度器更新 */
    private String lastExecutionStatus;

    /** 血月提醒专用:提前几天提醒(默认 1) */
    private Integer bloodMoonReminderDaysBefore;
}
