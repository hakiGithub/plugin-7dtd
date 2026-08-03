package com.gameplatform.plugin.sdtd.service;

import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.extension.exception.OptimisticLockException;
import com.gameplatform.plugin.sdtd.extension.SdtdPlayerWallet;
import com.gameplatform.plugin.sdtd.extension.SdtdPlayerWalletSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * M4 简化版经济服务 - 玩家钱包余额管理。
 * <p>
 * 不做交易历史(后续可加)。余额由充值/付费指令扣费累积。
 * 通过 {@link ExtensionClient} 持久化,乐观锁冲突自动重试。
 * </p>
 */
@Service
public class SdtdWalletService {

    private final ExtensionClient client;

    @Autowired
    public SdtdWalletService(ExtensionClient client) {
        this.client = client;
    }

    /** 取钱包,不存在返回 null(不自动创建,由调用方决定) */
    public SdtdPlayerWallet get(String steamId) {
        return client.get(SdtdPlayerWallet.class, steamId).orElse(null);
    }

    /** 取或创建钱包(余额 0) */
    public SdtdPlayerWallet getOrCreate(String steamId, String playerName) {
        Optional<SdtdPlayerWallet> existing = client.get(SdtdPlayerWallet.class, steamId);
        if (existing.isPresent()) {
            return existing.get();
        }
        SdtdPlayerWallet wallet = SdtdPlayerWallet.builder()
                .name(steamId)
                .status("ACTIVE")
                .spec(SdtdPlayerWalletSpec.builder()
                        .steamId(steamId)
                        .playerName(playerName != null ? playerName : steamId)
                        .balance(0L)
                        .totalDeposited(0L)
                        .totalSpent(0L)
                        .updatedAt(System.currentTimeMillis())
                        .build())
                .build();
        try {
            client.create(wallet);
            return wallet;
        } catch (Exception e) {
            // 并发创建,重试取已存在的
            return client.get(SdtdPlayerWallet.class, steamId).orElse(wallet);
        }
    }

    /** 充值(增加余额 + totalDeposited) */
    public SdtdPlayerWallet deposit(String steamId, String playerName, long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("充值金额必须为正");
        }
        SdtdPlayerWallet wallet = getOrCreate(steamId, playerName);
        return mutate(wallet, spec -> {
            spec.setBalance(spec.getBalance() + amount);
            spec.setTotalDeposited(spec.getTotalDeposited() + amount);
        });
    }

    /**
     * 扣费(减少余额 + totalSpent)。
     * 余额不足抛 {@link IllegalStateException}。
     */
    public SdtdPlayerWallet deduct(String steamId, String playerName, long amount) {
        if (amount <= 0) {
            return getOrCreate(steamId, playerName);
        }
        SdtdPlayerWallet wallet = getOrCreate(steamId, playerName);
        if (wallet.getSpec().getBalance() < amount) {
            throw new IllegalStateException("余额不足: 当前 " + wallet.getSpec().getBalance() + ", 需要 " + amount);
        }
        return mutate(wallet, spec -> {
            spec.setBalance(spec.getBalance() - amount);
            spec.setTotalSpent(spec.getTotalSpent() + amount);
        });
    }

    /** 查询余额,钱包不存在返回 0 */
    public long balanceOf(String steamId) {
        SdtdPlayerWallet wallet = get(steamId);
        return wallet == null ? 0L : (wallet.getSpec().getBalance() == null ? 0L : wallet.getSpec().getBalance());
    }

    /** 带乐观锁重试的余额变更 */
    private SdtdPlayerWallet mutate(SdtdPlayerWallet wallet, java.util.function.Consumer<SdtdPlayerWalletSpec> changer) {
        for (int attempt = 0; attempt < 3; attempt++) {
            SdtdPlayerWallet current = client.getById(SdtdPlayerWallet.class, wallet.getId())
                    .orElseThrow(() -> new IllegalStateException("钱包已被删除"));
            SdtdPlayerWalletSpec spec = current.getSpec();
            changer.accept(spec);
            spec.setUpdatedAt(System.currentTimeMillis());
            current.setSpec(spec);
            try {
                client.update(current);
                return current;
            } catch (OptimisticLockException e) {
                // 版本冲突,重新读取后重试
                wallet = current;
            }
        }
        throw new IllegalStateException("钱包更新乐观锁重试失败");
    }
}
