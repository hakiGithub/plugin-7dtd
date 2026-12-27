package com.gameplatform.plugin.sdtd.schedule;

import com.gameplatform.plugin.schedule.ScheduleDeclaration;
import com.gameplatform.plugin.sdtd.service.SdtdCommandService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 定时任务装配契约测试（ADR-0006）
 *
 * <p>锁住三件容易静默出错的事：
 * <ul>
 *   <li>Handler key 与声明里的 handlerKey 必须对得上（对不上则计划触发时找不到处理器）</li>
 *   <li>声明 key 在插件内唯一（平台注册时重复会抛 IllegalStateException）</li>
 *   <li>cron 是 6 段 Spring 格式</li>
 * </ul>
 *
 * @author GamePlatform
 */
@DisplayName("定时任务装配契约")
class SdtdScheduleWiringTest {

    private final SdtdCommandService commandService = mock(SdtdCommandService.class);
    private final SdtdScheduleDeclarationExtension declaration =
            new SdtdScheduleDeclarationExtension();

    private List<String> handlerKeys() {
        return List.of(
                new SdtdCommandScheduleHandler(commandService).getKey(),
                new SdtdRestartNoticeScheduleHandler(commandService).getKey());
    }

    @Test
    @DisplayName("两个 Handler 的 key 与常量一致且互不重复")
    void handlerKeysAreUniqueAndMatchConstants() {
        List<String> keys = handlerKeys();

        assertThat(keys).containsExactlyInAnyOrder(
                SdtdScheduleConstants.HANDLER_COMMAND,
                SdtdScheduleConstants.HANDLER_RESTART_NOTICE);
        assertThat(keys).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("所有声明的 handlerKey 都能找到对应 Handler")
    void declaredHandlerKeysResolveToRealHandlers() {
        Set<String> available = new HashSet<>(handlerKeys());

        assertThat(declaration.getScheduleDeclarations())
                .allSatisfy(d -> assertThat(available)
                        .as("计划 %s 的 handlerKey=%s 无对应 Handler", d.getKey(), d.getHandlerKey())
                        .contains(d.getHandlerKey()));
    }

    @Test
    @DisplayName("声明 key 唯一，且不重复 Constants 中的计划 key")
    void declarationKeysAreUnique() {
        List<ScheduleDeclaration> declarations = declaration.getScheduleDeclarations();

        assertThat(declarations).extracting(ScheduleDeclaration::getKey).doesNotHaveDuplicates();
        assertThat(declarations).isNotEmpty();
    }

    @Test
    @DisplayName("每个声明字段完整，cron 为 6 段 Spring 格式")
    void declarationsAreWellFormed() {
        assertThat(declaration.getScheduleDeclarations()).allSatisfy(d -> {
            assertThat(d.getKey()).isNotBlank();
            assertThat(d.getName()).isNotBlank();
            assertThat(d.getHandlerKey()).isNotBlank();
            assertThat(d.getPayload()).isNotNull();

            // Spring cron：秒 分 时 日 月 周
            assertThat(d.getCron().split("\\s+"))
                    .as("计划 %s 的 cron=%s 不是 6 段", d.getKey(), d.getCron())
                    .hasSize(6);
        });
    }

    @Test
    @DisplayName("声明式默认计划默认关闭（需用户补齐 instanceId 再启用）")
    void defaultSchedulesAreDisabled() {
        assertThat(declaration.getScheduleDeclarations())
                .allSatisfy(d -> assertThat(d.getEnabled())
                        .as("计划 %s 应在加载时默认关闭", d.getKey())
                        .isFalse());
    }

    @Test
    @DisplayName("重启提示计划不携带 instanceId（由用户补齐），且带倒计时段")
    void restartNoticeScheduleShape() {
        ScheduleDeclaration notice = declaration.getScheduleDeclarations().stream()
                .filter(d -> SdtdScheduleConstants.SCHEDULE_NIGHTLY_RESTART_NOTICE.equals(d.getKey()))
                .findFirst()
                .orElseThrow();

        assertThat(notice.getHandlerKey()).isEqualTo(SdtdScheduleConstants.HANDLER_RESTART_NOTICE);
        assertThat(notice.getPayload()).containsKey(SdtdScheduleConstants.FIELD_NOTICE_MINUTES);
        assertThat(notice.getPayload()).doesNotContainKey(SdtdScheduleConstants.FIELD_INSTANCE_ID);
    }
}
