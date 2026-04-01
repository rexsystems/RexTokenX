package me.rexsystems.rextokenx.spigot.listener;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteStreams;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import me.rexsystems.rextokenx.common.Constants;
import me.rexsystems.rextokenx.common.ShopData;
import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RexPluginMessageListener implements PluginMessageListener {
    private final RexTokenXSpigot plugin;

    // Maximum allowed size for shop data payload (1MB)
    private static final int MAX_SHOP_DATA_SIZE = 1024 * 1024;

    // Pending purchase requests: playerUUID -> timestamp (for transaction verification)
    private final Map<UUID, Long> pendingPurchases = new ConcurrentHashMap<>();
    
    // Transaction verification window (5 seconds)
    private static final long PURCHASE_TIMEOUT_MS = 5000;

    public RexPluginMessageListener(RexTokenXSpigot plugin) {
        this.plugin = plugin;
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!channel.equals(Constants.CHANNEL)) return;

        ByteArrayDataInput in = ByteStreams.newDataInput(message);

        String action;
        try {
            action = in.readUTF();
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] Received malformed plugin message (no action)");
            return;
        }

        switch (action) {
            case "OpenShop" -> handleOpenShop(in);
            case "ShopData" -> handleShopData(in);
            case Constants.ACTION_GET_TOKENS -> handleTokenUpdate(in);
            case Constants.ACTION_SET_TOKENS -> handleTokenUpdate(in);
            case "ExecutePurchase" -> handleExecutePurchase(in);
        }
    }

    /**
     * Validates the security token from an incoming message.
     * Returns true if the token matches, false otherwise.
     */
    private boolean validateToken(ByteArrayDataInput in) {
        String receivedToken;
        try {
            receivedToken = in.readUTF();
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] SECURITY: Received message without security token!");
            return false;
        }

        String expectedToken = plugin.getSpigotConfigManager().getSecurityToken();
        
        if (!receivedToken.equals(expectedToken)) {
            plugin.getLogger().warning("[RexTokenX] SECURITY: Received message with INVALID security token! " +
                "Expected: [HIDDEN], Received: [HIDDEN]. Possible attack or misconfiguration.");
            return false;
        }

        return true;
    }

    private void handleOpenShop(ByteArrayDataInput in) {
        if (!validateToken(in)) return;

        UUID playerId;
        try {
            playerId = UUID.fromString(in.readUTF());
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] Received malformed OpenShop message");
            return;
        }

        Player target = plugin.getServer().getPlayer(playerId);
        if (target != null && target.isOnline()) {
            plugin.getShopManager().requestShopData(target);
        }
    }

    private void handleShopData(ByteArrayDataInput in) {
        if (!validateToken(in)) return;

        try {
            int length = in.readInt();

            // DoS protection: reject oversized payloads
            if (length <= 0 || length > MAX_SHOP_DATA_SIZE) {
                plugin.getLogger().warning("[RexTokenX] SECURITY: Rejected shop data with invalid size: " + length + 
                    " (max: " + MAX_SHOP_DATA_SIZE + "). Possible DoS attack.");
                return;
            }

            byte[] data = new byte[length];
            in.readFully(data);
            
            // Safe deserialization using manual DataInput instead of ObjectInputStream
            ByteArrayInputStream bais = new ByteArrayInputStream(data);
            DataInputStream dis = new DataInputStream(bais);
            ShopData shopData = ShopData.read(dis);
            
            plugin.getShopManager().setShopData(shopData);
        } catch (Exception e) {
            plugin.getLogger().severe("[RexTokenX] Failed to receive shop data: " + e.getMessage());
        }
    }

    private void handleTokenUpdate(ByteArrayDataInput in) {
        if (!validateToken(in)) return;

        UUID playerId;
        long tokens;
        try {
            playerId = UUID.fromString(in.readUTF());
            tokens = in.readLong();
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] Received malformed token update message");
            return;
        }

        if (tokens < 0) {
            plugin.getLogger().warning("[RexTokenX] SECURITY: Rejected negative token update: " + tokens);
            return;
        }
        
        plugin.getTokenCacheManager().updateTokens(playerId, tokens);
    }

    private void handleExecutePurchase(ByteArrayDataInput in) {
        if (!validateToken(in)) return;

        UUID playerId;
        String itemId;
        try {
            playerId = UUID.fromString(in.readUTF());
            itemId = in.readUTF();
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] Received malformed ExecutePurchase message");
            return;
        }

        // Transaction verification: only execute if a matching purchase was initiated recently
        Long purchaseTimestamp = pendingPurchases.remove(playerId);
        if (purchaseTimestamp == null) {
            plugin.getLogger().warning("[RexTokenX] SECURITY: Received ExecutePurchase for " + playerId + 
                " but no pending purchase found. Rejecting. (Possible spoofed message)");
            return;
        }

        long elapsed = System.currentTimeMillis() - purchaseTimestamp;
        if (elapsed > PURCHASE_TIMEOUT_MS) {
            plugin.getLogger().warning("[RexTokenX] SECURITY: Purchase for " + playerId + 
                " expired (" + elapsed + "ms > " + PURCHASE_TIMEOUT_MS + "ms). Rejecting.");
            return;
        }

        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null && player.isOnline()) {
            plugin.getShopManager().executePurchaseCommands(player, itemId);
        }
    }

    /**
     * Records a pending purchase for transaction verification.
     * Called by ShopManager when a player initiates a purchase in proxy mode.
     */
    public void registerPendingPurchase(UUID playerId) {
        pendingPurchases.put(playerId, System.currentTimeMillis());
    }

    /**
     * Cleans up pending purchase records for a player (e.g., on disconnect).
     */
    public void cleanupPlayer(UUID playerId) {
        pendingPurchases.remove(playerId);
    }
}
