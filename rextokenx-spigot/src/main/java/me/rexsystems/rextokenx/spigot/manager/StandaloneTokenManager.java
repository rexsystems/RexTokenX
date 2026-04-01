package me.rexsystems.rextokenx.spigot.manager;

import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class StandaloneTokenManager {
    private final RexTokenXSpigot plugin;

    public StandaloneTokenManager(RexTokenXSpigot plugin) {
        this.plugin = plugin;
    }

    public CompletableFuture<Long> getTokens(UUID uuid) {
        return plugin.getSpigotDatabaseManager().getTokens(uuid);
    }

    public CompletableFuture<Void> setTokens(UUID uuid, String username, long tokens) {
        return plugin.getSpigotDatabaseManager().setTokens(uuid, username, tokens).thenRun(() -> {
            // Update local cache
            plugin.getTokenCacheManager().updateTokens(uuid, tokens);
        });
    }

    public CompletableFuture<Boolean> addTokens(UUID uuid, String username, long amount) {
        if (amount <= 0) {
            return CompletableFuture.completedFuture(false);
        }
        return plugin.getSpigotDatabaseManager().addTokens(uuid, username, amount).thenApply(success -> {
            if (success) {
                // Refresh cache
                getTokens(uuid).thenAccept(newBal -> plugin.getTokenCacheManager().updateTokens(uuid, newBal));
            }
            return success;
        });
    }

    public CompletableFuture<Boolean> removeTokens(UUID uuid, String username, long amount) {
        if (amount <= 0) {
            return CompletableFuture.completedFuture(false);
        }
        return plugin.getSpigotDatabaseManager().removeTokens(uuid, username, amount).thenApply(success -> {
            if (success) {
                // Refresh cache
                getTokens(uuid).thenAccept(newBal -> plugin.getTokenCacheManager().updateTokens(uuid, newBal));
            }
            return success;
        });
    }

    public CompletableFuture<Boolean> hasTokens(UUID uuid, long amount) {
        return getTokens(uuid).thenApply(tokens -> tokens >= amount);
    }
}
