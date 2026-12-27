package com.gameplatform.plugin.sdtd.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 游戏控制台输出解析器
 * <p>
 * 解析 7DTD 控制台命令（gettime / listplayers / ban list 等）的文本输出。
 * 输出格式随游戏版本可能漂移，解析一律容错：无法识别时返回空结果，不抛异常。
 *
 * @author GamePlatform
 * @version 1.0.0
 */
@Component
public class SdtdServerDataParser {

    /** 匹配 "Day 12, 13:45" 或带秒的变体 */
    private static final Pattern TIME_PATTERN =
            Pattern.compile("Day\\s+(\\d+).*?(\\d{1,2}):(\\d{2})");

    /** 匹配 listplayers 行内 key=value 片段 */
    private static final Pattern KV_PATTERN = Pattern.compile("(\\w+)=([^,]+)");

    /**
     * 解析 gettime 输出 → 游戏内时间；无法解析返回 null
     */
    public GameTime parseGettime(String output) {
        if (output == null) {
            return null;
        }
        Matcher m = TIME_PATTERN.matcher(output);
        if (!m.find()) {
            return null;
        }
        try {
            return new GameTime(Integer.parseInt(m.group(1)),
                    Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 血月状态（默认每 7 天、22:00 开始）
     */
    public BloodMoon bloodMoon(GameTime time) {
        if (time == null) {
            return null;
        }
        int day = time.day();
        int hour = time.hour();
        boolean active = day % 7 == 0 && hour >= 22;
        int daysUntil = (7 - day % 7) % 7;
        if (daysUntil == 0 && !active) {
            // 当天但未到 22 点
            daysUntil = 0;
        }
        return new BloodMoon(active, daysUntil);
    }

    /**
     * 解析 listplayers 输出 → 按 key=value 抽取每行玩家字段
     */
    public List<Map<String, String>> parseListPlayers(String output) {
        List<Map<String, String>> players = new ArrayList<>();
        if (output == null || output.isBlank()) {
            return players;
        }
        for (String line : output.split("\\r?\\n")) {
            if (line.isBlank() || !line.contains("=")) {
                continue;
            }
            Map<String, String> player = new HashMap<>();
            Matcher m = KV_PATTERN.matcher(line);
            while (m.find()) {
                player.put(m.group(1), m.group(2).trim());
            }
            if (!player.isEmpty()) {
                players.add(player);
            }
        }
        return players;
    }

    /**
     * 从任意输出中提取在线人数（"X of Y players" 变体），失败返回 -1
     */
    public int parseOnlineCount(String output) {
        if (output == null) {
            return -1;
        }
        Matcher m = Pattern.compile("(\\d+)\\s+of\\s+(\\d+)").matcher(output);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return -1;
    }

    /** 游戏内时间 */
    public record GameTime(int day, int hour, int minute) {
    }

    /** 血月状态 */
    public record BloodMoon(boolean active, int daysUntil) {
    }
}
