package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.exception.OptimisticLockException;
import com.gameplatform.plugin.sdtd.extension.SdtdPlayerWallet;
import com.gameplatform.plugin.sdtd.extension.SdtdPlayerWalletSpec;
import com.gameplatform.plugin.sdtd.service.SdtdWalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * M4 玩家钱包控制器。
 * <p>
 * name = SteamID。路径前缀 {@code /api/plugin/sdtd/wallets}。
 * 充值/扣费走 {@link SdtdWalletService}(乐观锁重试)。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/wallets")
public class SdtdPlayerWalletController {

    private final ExtensionClient client;
    private final SdtdWalletService walletService;

    @Autowired
    public SdtdPlayerWalletController(ExtensionClient client, SdtdWalletService walletService) {
        this.client = client;
        this.walletService = walletService;
    }

    @GetMapping
    public java.util.List<SdtdPlayerWallet> list() {
        return client.listAll(SdtdPlayerWallet.class);
    }

    @GetMapping("/{steamId}")
    public ResponseEntity<SdtdPlayerWallet> get(@PathVariable String steamId) {
        return client.get(SdtdPlayerWallet.class, steamId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{steamId}/balance")
    public Map<String, Object> balance(@PathVariable String steamId) {
        Map<String, Object> r = new HashMap<>();
        r.put("steamId", steamId);
        r.put("balance", walletService.balanceOf(steamId));
        return r;
    }

    /** 充值 */
    @PostMapping("/{steamId}/deposit")
    public ResponseEntity<?> deposit(@PathVariable String steamId,
                                     @RequestParam(required = false) String playerName,
                                     @RequestBody Map<String, Object> body) {
        Object amountObj = body.get("amount");
        if (amountObj == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "amount 必填"));
        }
        long amount = ((Number) amountObj).longValue();
        try {
            SdtdPlayerWallet wallet = walletService.deposit(steamId, playerName, amount);
            return ResponseEntity.ok(wallet);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** 扣费(主动,如后台扣款) */
    @PostMapping("/{steamId}/deduct")
    public ResponseEntity<?> deduct(@PathVariable String steamId,
                                    @RequestParam(required = false) String playerName,
                                    @RequestBody Map<String, Object> body) {
        Object amountObj = body.get("amount");
        if (amountObj == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "amount 必填"));
        }
        long amount = ((Number) amountObj).longValue();
        try {
            SdtdPlayerWallet wallet = walletService.deduct(steamId, playerName, amount);
            return ResponseEntity.ok(wallet);
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** 设置玩家名冗余字段 */
    @PutMapping("/{steamId}")
    public ResponseEntity<?> updateName(@PathVariable String steamId,
                                        @RequestBody Map<String, Object> body) {
        return client.get(SdtdPlayerWallet.class, steamId).map(w -> {
            SdtdPlayerWalletSpec spec = w.getSpec();
            if (body.get("playerName") != null) {
                spec.setPlayerName(String.valueOf(body.get("playerName")));
            }
            if (body.get("balance") != null) {
                spec.setBalance(((Number) body.get("balance")).longValue());
            }
            try {
                return ResponseEntity.ok(client.update(w));
            } catch (OptimisticLockException e) {
                return ResponseEntity.status(org.springframework.http.HttpStatus.CONFLICT)
                        .body(Map.of("error", "并发冲突"));
            }
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
