package com.gameplatform.plugin.sdtd.service;

import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.sdtd.extension.SdtdCommandConfig;
import com.gameplatform.plugin.sdtd.extension.SdtdCommandConfigSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * M4 指令执行决策服务 - CSMM modlet 在玩家发聊天指令时调用。
 * <p>
 * 决策流程(check):
 *   1. 指令存在且启用
 *   2. 玩家权限级别 >= 指令所需级别
 *   3. 冷却未命中(内存缓存,重启清零 - 简化版已知限制)
 *   4. 余额充足(若 cost>0)
 * 执行成功后调 confirm 扣费 + 刷新冷却。
 * </p>
 */
@Service
public class SdtdCommandDecisionService {

    private final ExtensionClient client;
    private final SdtdWalletService walletService;

    /** 冷却缓存: key=instanceId:commandName:playerId -> 上次执行 epoch millis */
    private final ConcurrentHashMap<String, Long> cooldownCache = new ConcurrentHashMap<>();

    @Autowired
    public SdtdCommandDecisionService(ExtensionClient client, SdtdWalletService walletService) {
        this.client = client;
        this.walletService = walletService;
    }

    /** 检查是否允许执行某指令,返回决策 */
    public Map<String, Object> check(long instanceId, String commandName, String playerId,
                                     String playerName, int playerPermissionLevel) {
        Map<String, Object> result = new HashMap<>();
        result.put("allowed", false);

        Optional<SdtdCommandConfig> cfgOpt = client.get(SdtdCommandConfig.class, commandName);
        if (cfgOpt.isEmpty()) {
            result.put("reason", "指令未配置: " + commandName);
            return result;
        }
        SdtdCommandConfigSpec spec = cfgOpt.get().getSpec();
        if (spec.getEnabled() == null || !spec.getEnabled()) {
            result.put("reason", "指令已禁用: " + commandName);
            return result;
        }

        int required = spec.getRequiredPermissionLevel() == null ? 0 : spec.getRequiredPermissionLevel();
        if (playerPermissionLevel < required) {
            result.put("reason", "权限不足: 需要 " + required + " 级, 当前 " + playerPermissionLevel);
            return result;
        }

        int cooldown = effectiveCooldown(spec);
        if (cooldown > 0) {
            Long last = cooldownCache.get(cooldownKey(instanceId, commandName, playerId));
            if (last != null) {
                long elapsed = (System.currentTimeMillis() - last) / 1000L;
                if (elapsed < cooldown) {
                    result.put("reason", "冷却中: 剩余 " + (cooldown - elapsed) + " 秒");
                    return result;
                }
            }
        }

        int cost = spec.getCost() == null ? 0 : spec.getCost();
        if (cost > 0) {
            long balance = walletService.balanceOf(playerId);
            if (balance < cost) {
                result.put("reason", "余额不足: 当前 " + balance + ", 需要 " + cost);
                return result;
            }
        }

        result.put("allowed", true);
        result.put("reason", "ok");
        result.put("rconCommand", spec.getRconCommandTemplate()); // modlet 自行替换占位符
        result.put("cost", cost);
        result.put("commandType", spec.getCommandType());
        return result;
    }

    /** 执行成功后确认: 扣费 + 刷新冷却 */
    public Map<String, Object> confirm(long instanceId, String commandName, String playerId, String playerName) {
        Map<String, Object> result = new HashMap<>();
        Optional<SdtdCommandConfig> cfgOpt = client.get(SdtdCommandConfig.class, commandName);
        if (cfgOpt.isEmpty()) {
            result.put("success", false);
            result.put("reason", "指令未配置: " + commandName);
            return result;
        }
        SdtdCommandConfigSpec spec = cfgOpt.get().getSpec();
        int cost = spec.getCost() == null ? 0 : spec.getCost();

        long newBalance = walletService.balanceOf(playerId);
        if (cost > 0) {
            try {
                newBalance = walletService.deduct(playerId, playerName, cost).getSpec().getBalance();
            } catch (IllegalStateException e) {
                result.put("success", false);
                result.put("reason", e.getMessage());
                return result;
            }
        }

        int cooldown = effectiveCooldown(spec);
        if (cooldown > 0) {
            cooldownCache.put(cooldownKey(instanceId, commandName, playerId), System.currentTimeMillis());
        }

        result.put("success", true);
        result.put("deducted", cost);
        result.put("balance", newBalance);
        return result;
    }

    private int effectiveCooldown(SdtdCommandConfigSpec spec) {
        if (spec.getPerPlayerCooldownSeconds() != null && spec.getPerPlayerCooldownSeconds() > 0) {
            return spec.getPerPlayerCooldownSeconds();
        }
        return spec.getCooldownSeconds() == null ? 0 : spec.getCooldownSeconds();
    }

    private String cooldownKey(long instanceId, String commandName, String playerId) {
        return instanceId + ":" + commandName + ":" + playerId;
    }
}
