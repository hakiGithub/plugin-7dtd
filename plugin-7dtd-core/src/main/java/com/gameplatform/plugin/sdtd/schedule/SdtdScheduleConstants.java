package com.gameplatform.plugin.sdtd.schedule;

/**
 * 定时任务相关常量
 *
 * @author GamePlatform
 * @version 1.0.0
 */
public final class SdtdScheduleConstants {

    private SdtdScheduleConstants() {
    }

    // ===== Handler Key（同一 source 内唯一，计划通过此 key 引用处理器） =====

    /** 执行游戏控制台命令 */
    public static final String HANDLER_COMMAND = "commandExec";

    /** 定时保存世界 */
    public static final String HANDLER_SAVE_WORLD = "saveWorld";

    /** 定时重启提示（广播倒计时，不实际重启——重启由宿主实例能力负责） */
    public static final String HANDLER_RESTART_NOTICE = "restartNotice";

    // ===== Payload 字段 =====

    /** 目标实例 ID（定时任务必须以单实例为作用域） */
    public static final String FIELD_INSTANCE_ID = "instanceId";

    /** 要执行的游戏命令（不含前导斜杠） */
    public static final String FIELD_COMMAND = "command";

    /** 连续命令列表（按顺序执行） */
    public static final String FIELD_COMMANDS = "commands";

    /** 倒计时分钟数（重启提示） */
    public static final String FIELD_NOTICE_MINUTES = "noticeMinutes";

    /** 广播文案模板，支持 {minutes} 占位符 */
    public static final String FIELD_MESSAGE = "message";

    // ===== 计划 Key（声明式默认计划） =====

    public static final String SCHEDULE_DAILY_SAVE = "dailyAutoSave";
    public static final String SCHEDULE_NIGHTLY_RESTART_NOTICE = "nightlyRestartNotice";
    public static final String SCHEDULE_DAILY_BACKUP_HINT = "dailyBackupHint";
}
