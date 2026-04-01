package me.rexsystems.rextokenx.spigot.listener;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import me.rexsystems.rextokenx.common.Constants;
import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;

public class PlayerJoinListener implements Listener {
    private final RexTokenXSpigot plugin;

    public PlayerJoinListener(RexTokenXSpigot plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        if (plugin.isStandaloneMode()) {
            // Standalone: load from local database async
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                plugin.getStandaloneTokenManager().getTokens(player.getUniqueId())
                    .thenAccept(tokens -> plugin.getTokenCacheManager().updateTokens(player.getUniqueId(), tokens));
            });
        } else {
            // Proxy mode: request from proxy
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                requestTokens(player);
            }, 20L);

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                requestTokens(player);
            }, 60L);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        plugin.getTokenCacheManager().invalidate(event.getPlayer().getUniqueId());
    }

    private void requestTokens(Player player) {
        if (!player.isOnline()) return;

        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF(Constants.ACTION_GET_TOKENS);
        out.writeUTF(plugin.getSpigotConfigManager().getSecurityToken());
        out.writeUTF(player.getUniqueId().toString());
        player.sendPluginMessage(plugin, Constants.CHANNEL, out.toByteArray());
    }
}
