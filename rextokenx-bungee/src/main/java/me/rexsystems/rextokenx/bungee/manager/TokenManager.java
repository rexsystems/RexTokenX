package me.rexsystems.rextokenx.bungee.manager;

import me.rexsystems.rextokenx.bungee.RexTokenXBungee;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class TokenManager {
    private final RexTokenXBungee plugin;

    public TokenManager(RexTokenXBungee plugin) {
        this.plugin = plugin;
    }

    public CompletableFuture<Long> getTokens(UUID uuid) {
        return plugin.getDatabaseManager().getTokens(uuid);
    }

    public CompletableFuture<Void> setTokens(UUID uuid, String username, long tokens) {
        return plugin.getDatabaseManager().setTokens(uuid, username, tokens);
    }

    public CompletableFuture<Boolean> addTokens(UUID uuid, String username, long amount) {
        if (amount <= 0) {
            return CompletableFuture.completedFuture(false);
        }
        return plugin.getDatabaseManager().addTokens(uuid, username, amount);
    }

    public CompletableFuture<Boolean> removeTokens(UUID uuid, String username, long amount) {
        if (amount <= 0) {
            return CompletableFuture.completedFuture(false);
        }
        return plugin.getDatabaseManager().removeTokens(uuid, username, amount);
    }

    public CompletableFuture<Boolean> hasTokens(UUID uuid, long amount) {
        return getTokens(uuid).thenApply(tokens -> tokens >= amount);
    }
}
