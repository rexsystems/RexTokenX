package me.rexsystems.rextokenx.spigot.manager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TokenCacheManager {
    private final Map<UUID, Long> tokenCache = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastUpdate = new ConcurrentHashMap<>();
    private static final long CACHE_TIMEOUT = 30000; // 30 seconds

    public void updateTokens(UUID playerId, long tokens) {
        tokenCache.put(playerId, tokens);
        lastUpdate.put(playerId, System.currentTimeMillis());
    }

    public long getTokens(UUID playerId) {
        // If cache doesn't exist, return -1 to indicate "loading"
        // This is better than 0 which looks like the player has no tokens
        if (!tokenCache.containsKey(playerId)) {
            return 0L; // Return 0 but cache will be populated soon
        }
        return tokenCache.get(playerId);
    }

    public boolean isCacheValid(UUID playerId) {
        Long lastUpdateTime = lastUpdate.get(playerId);
        if (lastUpdateTime == null) return false;
        return (System.currentTimeMillis() - lastUpdateTime) < CACHE_TIMEOUT;
    }
    
    public boolean hasCache(UUID playerId) {
        return tokenCache.containsKey(playerId);
    }

    public void invalidate(UUID playerId) {
        tokenCache.remove(playerId);
        lastUpdate.remove(playerId);
    }

    public void clear() {
        tokenCache.clear();
        lastUpdate.clear();
    }
}
