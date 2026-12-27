package com.gameplatform.plugin.sdtd.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SdtdServerDataParser 单元测试
 * <p>
 * 该解析器处理随游戏版本漂移的控制台文本，核心要求是「解析不了就返回空，绝不抛异常」。
 *
 * @author GamePlatform
 */
@DisplayName("游戏控制台输出解析器")
class SdtdServerDataParserTest {

    private final SdtdServerDataParser parser = new SdtdServerDataParser();

    @Nested
    @DisplayName("parseGettime 游戏内时间")
    class ParseGettime {

        @Test
        @DisplayName("解析标准 gettime 输出")
        void parsesStandardOutput() {
            SdtdServerDataParser.GameTime time = parser.parseGettime("Day 12, 13:45");
            assertThat(time).isNotNull();
            assertThat(time.day()).isEqualTo(12);
            assertThat(time.hour()).isEqualTo(13);
            assertThat(time.minute()).isEqualTo(45);
        }

        @Test
        @DisplayName("时间夹在其他日志行中也能提取")
        void extractsFromSurroundingLogLines() {
            String output = """
                    2024-09-01T10:00:00 INFO Executing command 'gettime'
                    Day 3, 08:05
                    2024-09-01T10:00:01 INFO Command finished
                    """;
            SdtdServerDataParser.GameTime time = parser.parseGettime(output);
            assertThat(time).isNotNull();
            assertThat(time).isEqualTo(new SdtdServerDataParser.GameTime(3, 8, 5));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"no time here", "Day X, YY:ZZ", "时间未知"})
        @DisplayName("无法识别时返回 null 而不抛异常")
        void returnsNullOnUnparseable(String output) {
            assertThat(parser.parseGettime(output)).isNull();
        }
    }

    @Nested
    @DisplayName("bloodMoon 血月判定")
    class BloodMoon {

        @Test
        @DisplayName("第 7 天 22 点后为血月激活")
        void activeOnDay7After22() {
            SdtdServerDataParser.BloodMoon bm = parser.bloodMoon(new SdtdServerDataParser.GameTime(7, 22, 0));
            assertThat(bm.active()).isTrue();
            assertThat(bm.daysUntil()).isZero();
        }

        @Test
        @DisplayName("第 7 天 22 点前未激活，仍显示 0 天后")
        void notActiveOnDay7Before22() {
            SdtdServerDataParser.BloodMoon bm = parser.bloodMoon(new SdtdServerDataParser.GameTime(7, 21, 59));
            assertThat(bm.active()).isFalse();
            assertThat(bm.daysUntil()).isZero();
        }

        @Test
        @DisplayName("非血月日计算剩余天数")
        void computesDaysUntil() {
            // 第 12 天 → 距下一个 7 的倍数（14）还有 2 天
            assertThat(parser.bloodMoon(new SdtdServerDataParser.GameTime(12, 10, 0)).daysUntil()).isEqualTo(2);
            // 第 13 天 → 1 天
            assertThat(parser.bloodMoon(new SdtdServerDataParser.GameTime(13, 10, 0)).daysUntil()).isEqualTo(1);
            // 第 8 天 → 6 天
            assertThat(parser.bloodMoon(new SdtdServerDataParser.GameTime(8, 10, 0)).daysUntil()).isEqualTo(6);
        }

        @Test
        @DisplayName("第 14 天 23 点也是血月")
        void activeOnMultiplesOf7() {
            assertThat(parser.bloodMoon(new SdtdServerDataParser.GameTime(14, 23, 0)).active()).isTrue();
        }

        @Test
        @DisplayName("入参 null 时返回 null")
        void nullSafe() {
            assertThat(parser.bloodMoon(null)).isNull();
        }
    }

    @Nested
    @DisplayName("parseListPlayers 玩家解析")
    class ParseListPlayers {

        @Test
        @DisplayName("解析多行 key=value 玩家记录")
        void parsesKeyValueLines() {
            String output = """
                    0. id=171, PLAYER_001, pos=(512.0, 64.0, -1024.0), rot=(0.0, 0.0, 0.0)
                    1. id=172, PLAYER_002, pos=(-128.0, 60.0, 256.0), rot=(0.0, 0.0, 0.0)
                    """;
            List<Map<String, String>> players = parser.parseListPlayers(output);

            assertThat(players).hasSize(2);
            assertThat(players.get(0)).containsEntry("id", "171");
            assertThat(players.get(1)).containsEntry("id", "172");
        }

        @Test
        @DisplayName("跳过不含等号的行（如 Total of N players）")
        void skipsNonKeyValueLines() {
            String output = """
                    0. id=1, Player A, pos=(0.0, 0.0, 0.0)
                    Total of 1 players in the game
                    """;
            List<Map<String, String>> players = parser.parseListPlayers(output);
            assertThat(players).hasSize(1);
            assertThat(players.get(0)).containsEntry("id", "1");
        }

        @ParameterizedTest
        @NullAndEmptySource
        @DisplayName("空输入返回空列表而非 null")
        void returnsEmptyListOnBlank(String output) {
            assertThat(parser.parseListPlayers(output)).isNotNull().isEmpty();
        }
    }

    @Nested
    @DisplayName("parseOnlineCount 在线人数")
    class ParseOnlineCount {

        @Test
        @DisplayName("解析 'X of Y players' 格式")
        void parsesOfFormat() {
            assertThat(parser.parseOnlineCount("3 of 8 players online")).isEqualTo(3);
        }

        @Test
        @DisplayName("无法识别时返回 -1")
        void returnsMinusOneOnUnknown() {
            assertThat(parser.parseOnlineCount("no numbers")).isEqualTo(-1);
        }

        @Test
        @DisplayName("null 返回 -1")
        void nullSafe() {
            assertThat(parser.parseOnlineCount(null)).isEqualTo(-1);
        }
    }
}
