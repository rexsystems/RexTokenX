package me.rexsystems.rextokenx.velocity.messaging;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import net.kyori.adventure.text.minimessage.MiniMessage;
import me.rexsystems.rextokenx.common.Constants;
import me.rexsystems.rextokenx.common.ShopData;
import me.rexsystems.rextokenx.velocity.RexTokenX;

import java.io.*;
import java.util.UUID;

public class PluginMessageHandler {
    private final RexTokenX plugin;
    private final MinecraftChannelIdentifier identifier;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public PluginMessageHandler(RexTokenX plugin) {
        this.plugin = plugin;
        this.identifier = MinecraftChannelIdentifier.from(Constants.CHANNEL);
        
        plugin.getServer().getChannelRegistrar().register(identifier);
        plugin.getServer().getEventManager().register(plugin, this);
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!event.getIdentifier().equals(identifier)) {
            return;
        }

        // Only accept messages from backend servers, never from players
        if (!(event.getSource() instanceof ServerConnection)) {
            return;
        }

        event.setResult(PluginMessageEvent.ForwardResult.handled());

        ByteArrayDataInput in = ByteStreams.newDataInput(event.getData());
        
        String action;
        try {
            action = in.readUTF();
        } catch (Exception e) {
            plugin.getLogger().warn("[RexTokenX] Received malformed plugin message (no action)");
            return;
        }

        switch (action) {
            case Constants.ACTION_GET_TOKENS -> handleGetTokens(in, (ServerConnection) event.getSource());
            case Constants.ACTION_SYNC -> handleSync(in);
            case "RequestShopData" -> handleShopDataRequest(in, (ServerConnection) event.getSource());
            case "PurchaseItem" -> handlePurchaseItem(in, (ServerConnection) event.getSource());
        }
    }

    private boolean validateToken(ByteArrayDataInput in) {
        String receivedToken;
        try {
            receivedToken = in.readUTF();
        } catch (Exception e) {
            plugin.getLogger().warn("[RexTokenX] SECURITY: Received message without security token!");
            return false;
        }

        String expectedToken = getSecurityToken();
        if (!receivedToken.equals(expectedToken)) {
            String recMsg = receivedToken.length() > 4 ? receivedToken.substring(0, 4) + "..." : receivedToken;
            String expMsg = expectedToken.length() > 4 ? expectedToken.substring(0, 4) + "..." : expectedToken;
            plugin.getLogger().warn("[RexTokenX] SECURITY: Received message with INVALID security token from backend! (Rec: " + recMsg + ", Exp: " + expMsg + ")");
            return false;
        }
        return true;
    }

    private void handleGetTokens(ByteArrayDataInput in, ServerConnection connection) {
        if (!validateToken(in)) return;
        
        UUID playerId;
        try {
            playerId = UUID.fromString(in.readUTF());
        } catch (Exception e) {
            plugin.getLogger().warn("[RexTokenX] Received malformed GetTokens message");
            return;
        }
        
        plugin.getTokenManager().getTokens(playerId).thenAccept(tokens -> {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF(Constants.ACTION_GET_TOKENS);
            out.writeUTF(getSecurityToken());
            out.writeUTF(playerId.toString());
            out.writeLong(tokens);
            
            connection.sendPluginMessage(identifier, out.toByteArray());
        });
    }

    private void handleSync(ByteArrayDataInput in) {
        if (!validateToken(in)) return;
        
        UUID playerId;
        long tokens;
        try {
            playerId = UUID.fromString(in.readUTF());
            tokens = in.readLong();
        } catch (Exception e) {
            plugin.getLogger().warn("[RexTokenX] Received malformed Sync message");
            return;
        }
        
        plugin.getServer().getPlayer(playerId).ifPresent(player -> {
            plugin.getTokenManager().setTokens(playerId, player.getUsername(), tokens);
        });
    }

    private void handleShopDataRequest(ByteArrayDataInput in, ServerConnection connection) {
        if (!validateToken(in)) return;
        
        try {
            ShopData shopData = plugin.getShopDataManager().getShopData();
            if (shopData == null) {
                plugin.getLogger().warn("[RexTokenX] Shop data is null, cannot send to backend");
                return;
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream dos = new DataOutputStream(baos);
            shopData.write(dos);
            dos.flush();
            
            byte[] data = baos.toByteArray();
            
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF("ShopData");
            out.writeUTF(getSecurityToken());
            out.writeInt(data.length);
            out.write(data);
            
            connection.sendPluginMessage(identifier, out.toByteArray());
        } catch (IOException e) {
            plugin.getLogger().error("Failed to send shop data", e);
        }
    }

    private void handlePurchaseItem(ByteArrayDataInput in, ServerConnection connection) {
        if (!validateToken(in)) return;
        
        UUID playerId;
        String itemId;
        long cost;
        try {
            playerId = UUID.fromString(in.readUTF());
            itemId = in.readUTF();
            cost = in.readLong();
        } catch (Exception e) {
            plugin.getLogger().warn("[RexTokenX] Received malformed PurchaseItem message");
            return;
        }

        if (cost <= 0) {
            plugin.getLogger().warn("[RexTokenX] Rejected purchase with invalid cost: " + cost);
            return;
        }
        
        plugin.getServer().getPlayer(playerId).ifPresent(player -> {
            plugin.getTokenManager().removeTokens(playerId, player.getUsername(), cost)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Purchase approved for " + player.getUsername() + " - Item: " + itemId + ", Cost: " + cost);
                        
                        // Send signed confirmation to execute commands
                        ByteArrayDataOutput out = ByteStreams.newDataOutput();
                        out.writeUTF("ExecutePurchase");
                        out.writeUTF(getSecurityToken());
                        out.writeUTF(playerId.toString());
                        out.writeUTF(itemId);
                        
                        connection.sendPluginMessage(identifier, out.toByteArray());
                        
                        // Update token cache on backend
                        plugin.getTokenManager().getTokens(playerId).thenAccept(newBalance -> {
                            ByteArrayDataOutput tokenUpdate = ByteStreams.newDataOutput();
                            tokenUpdate.writeUTF(Constants.ACTION_SET_TOKENS);
                            tokenUpdate.writeUTF(getSecurityToken());
                            tokenUpdate.writeUTF(playerId.toString());
                            tokenUpdate.writeLong(newBalance);
                            
                            connection.sendPluginMessage(identifier, tokenUpdate.toByteArray());
                        });
                    } else {
                        plugin.getLogger().warn("[RexTokenX] Purchase denied for " + player.getUsername() + " - Insufficient tokens");
                        player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("insufficient-tokens")));
                    }
                });
        });
    }

    public void sendShopOpen(Player player) {
        player.getCurrentServer().ifPresent(server -> {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF("OpenShop");
            out.writeUTF(getSecurityToken());
            out.writeUTF(player.getUniqueId().toString());
            
            server.sendPluginMessage(identifier, out.toByteArray());
        });
    }

    public void sendTokenUpdate(Player player, long tokens) {
        player.getCurrentServer().ifPresent(server -> {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF(Constants.ACTION_SET_TOKENS);
            out.writeUTF(getSecurityToken());
            out.writeUTF(player.getUniqueId().toString());
            out.writeLong(tokens);
            
            server.sendPluginMessage(identifier, out.toByteArray());
        });
    }
    
    public void broadcastShopDataUpdate() {
        plugin.getLogger().info("[RexTokenX] Broadcasting shop data update to all connected servers...");
        
        try {
            ShopData shopData = plugin.getShopDataManager().getShopData();
            if (shopData == null) return;

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream dos = new DataOutputStream(baos);
            shopData.write(dos);
            dos.flush();
            
            byte[] data = baos.toByteArray();
            
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF("ShopData");
            out.writeUTF(getSecurityToken());
            out.writeInt(data.length);
            out.write(data);
            
            byte[] message = out.toByteArray();
            
            int serverCount = 0;
            for (Player player : plugin.getServer().getAllPlayers()) {
                player.getCurrentServer().ifPresent(server -> {
                    server.sendPluginMessage(identifier, message);
                });
                serverCount++;
            }
            
            plugin.getLogger().info("[RexTokenX] Shop data update sent to " + serverCount + " connected players");
        } catch (IOException e) {
            plugin.getLogger().error("[RexTokenX] Failed to broadcast shop data update", e);
        }
    }

    private String getSecurityToken() {
        return plugin.getConfigManager().getSecurityToken();
    }
}
