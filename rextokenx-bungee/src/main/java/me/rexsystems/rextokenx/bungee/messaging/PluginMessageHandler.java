package me.rexsystems.rextokenx.bungee.messaging;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.Server;
import net.md_5.bungee.api.event.PluginMessageEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.event.EventHandler;
import me.rexsystems.rextokenx.common.Constants;
import me.rexsystems.rextokenx.common.ShopData;
import me.rexsystems.rextokenx.bungee.RexTokenXBungee;

import java.io.*;
import java.util.UUID;

public class PluginMessageHandler implements Listener {
    private final RexTokenXBungee plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public PluginMessageHandler(RexTokenXBungee plugin) {
        this.plugin = plugin;
        
        ProxyServer.getInstance().registerChannel(Constants.CHANNEL);
        ProxyServer.getInstance().getPluginManager().registerListener(plugin, this);
    }

    @EventHandler
    public void onPluginMessage(PluginMessageEvent event) {
        if (!event.getTag().equals(Constants.CHANNEL)) {
            return;
        }

        // Only accept messages from backend servers, never from players
        if (!(event.getSender() instanceof Server)) {
            return;
        }

        event.setCancelled(true);

        ByteArrayDataInput in = ByteStreams.newDataInput(event.getData());
        
        String action;
        try {
            action = in.readUTF();
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] Received malformed plugin message (no action)");
            return;
        }

        switch (action) {
            case Constants.ACTION_GET_TOKENS:
                handleGetTokens(in, (Server) event.getSender());
                break;
            case Constants.ACTION_SYNC:
                handleSync(in);
                break;
            case "RequestShopData":
                handleShopDataRequest(in, (Server) event.getSender());
                break;
            case "PurchaseItem":
                handlePurchaseItem(in, (Server) event.getSender());
                break;
        }
    }

    private boolean validateToken(ByteArrayDataInput in) {
        String receivedToken;
        try {
            receivedToken = in.readUTF();
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] SECURITY: Received message without security token!");
            return false;
        }

        String expectedToken = getSecurityToken();
        if (!receivedToken.equals(expectedToken)) {
            String recMsg = receivedToken.length() > 4 ? receivedToken.substring(0, 4) + "..." : receivedToken;
            String expMsg = expectedToken.length() > 4 ? expectedToken.substring(0, 4) + "..." : expectedToken;
            plugin.getLogger().warning("[RexTokenX] SECURITY: Received message with INVALID security token from backend! (Rec: " + recMsg + ", Exp: " + expMsg + ")");
            return false;
        }
        return true;
    }

    private void handleGetTokens(ByteArrayDataInput in, Server server) {
        if (!validateToken(in)) return;
        
        UUID playerId;
        try {
            playerId = UUID.fromString(in.readUTF());
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] Received malformed GetTokens message");
            return;
        }
        
        plugin.getTokenManager().getTokens(playerId).thenAccept(tokens -> {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF(Constants.ACTION_GET_TOKENS);
            out.writeUTF(getSecurityToken());
            out.writeUTF(playerId.toString());
            out.writeLong(tokens);
            
            server.sendData(Constants.CHANNEL, out.toByteArray());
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
            plugin.getLogger().warning("[RexTokenX] Received malformed Sync message");
            return;
        }
        
        ProxiedPlayer player = ProxyServer.getInstance().getPlayer(playerId);
        if (player != null) {
            plugin.getTokenManager().setTokens(playerId, player.getName(), tokens);
        }
    }

    private void handleShopDataRequest(ByteArrayDataInput in, Server server) {
        if (!validateToken(in)) return;
        
        try {
            ShopData shopData = plugin.getShopDataManager().getShopData();
            if (shopData == null) {
                plugin.getLogger().warning("[RexTokenX] Shop data is null, cannot send to backend");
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
            
            server.sendData(Constants.CHANNEL, out.toByteArray());
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to send shop data: " + e.getMessage());
        }
    }

    private void handlePurchaseItem(ByteArrayDataInput in, Server server) {
        if (!validateToken(in)) return;
        
        UUID playerId;
        String itemId;
        long cost;
        try {
            playerId = UUID.fromString(in.readUTF());
            itemId = in.readUTF();
            cost = in.readLong();
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] Received malformed PurchaseItem message");
            return;
        }

        if (cost <= 0) {
            plugin.getLogger().warning("[RexTokenX] Rejected purchase with invalid cost: " + cost);
            return;
        }
        
        ProxiedPlayer player = ProxyServer.getInstance().getPlayer(playerId);
        if (player != null) {
            plugin.getTokenManager().removeTokens(playerId, player.getName(), cost)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Purchase approved for " + player.getName() + " - Item: " + itemId + ", Cost: " + cost);
                        
                        // Send signed confirmation to execute commands
                        ByteArrayDataOutput out = ByteStreams.newDataOutput();
                        out.writeUTF("ExecutePurchase");
                        out.writeUTF(getSecurityToken());
                        out.writeUTF(playerId.toString());
                        out.writeUTF(itemId);
                        
                        server.sendData(Constants.CHANNEL, out.toByteArray());
                        
                        // Update token cache on backend
                        plugin.getTokenManager().getTokens(playerId).thenAccept(newBalance -> {
                            ByteArrayDataOutput tokenUpdate = ByteStreams.newDataOutput();
                            tokenUpdate.writeUTF(Constants.ACTION_SET_TOKENS);
                            tokenUpdate.writeUTF(getSecurityToken());
                            tokenUpdate.writeUTF(playerId.toString());
                            tokenUpdate.writeLong(newBalance);
                            
                            server.sendData(Constants.CHANNEL, tokenUpdate.toByteArray());
                        });
                    } else {
                        plugin.getLogger().warning("[RexTokenX] Purchase denied for " + player.getName() + " - Insufficient tokens");
                        plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("insufficient-tokens")));
                    }
                });
        }
    }

    public void sendShopOpen(ProxiedPlayer player) {
        if (player.getServer() != null) {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF("OpenShop");
            out.writeUTF(getSecurityToken());
            out.writeUTF(player.getUniqueId().toString());
            
            player.getServer().sendData(Constants.CHANNEL, out.toByteArray());
        }
    }

    public void sendTokenUpdate(ProxiedPlayer player, long tokens) {
        if (player.getServer() != null) {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF(Constants.ACTION_SET_TOKENS);
            out.writeUTF(getSecurityToken());
            out.writeUTF(player.getUniqueId().toString());
            out.writeLong(tokens);
            
            player.getServer().sendData(Constants.CHANNEL, out.toByteArray());
        }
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
            for (ProxiedPlayer player : ProxyServer.getInstance().getPlayers()) {
                if (player.getServer() != null) {
                    player.getServer().sendData(Constants.CHANNEL, message);
                }
                serverCount++;
            }
            
            plugin.getLogger().info("[RexTokenX] Shop data update sent to " + serverCount + " connected players");
        } catch (IOException e) {
            plugin.getLogger().severe("[RexTokenX] Failed to broadcast shop data update: " + e.getMessage());
        }
    }

    private String getSecurityToken() {
        return plugin.getConfigManager().getSecurityToken();
    }
}
