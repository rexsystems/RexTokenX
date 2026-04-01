package me.rexsystems.rextokenx.spigot.expansion;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import me.rexsystems.rextokenx.common.Constants;
import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;

import java.text.DecimalFormat;

public class TokensPlaceholderExpansion extends PlaceholderExpansion {
    private final RexTokenXSpigot plugin;
    private final DecimalFormat formatter = new DecimalFormat("#,###");
    private final DecimalFormat shortFormatter = new DecimalFormat("#.#");

    public TokensPlaceholderExpansion(RexTokenXSpigot plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "rextokenx";
    }

    @Override
    public @NotNull String getAuthor() {
        return "RexSystems";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }

        // If cache is empty and player is online, request tokens
        if (player.isOnline() && !plugin.getTokenCacheManager().isCacheValid(player.getUniqueId())) {
            requestTokens((Player) player);
        }

        long tokens = plugin.getTokenCacheManager().getTokens(player.getUniqueId());

        return switch (params.toLowerCase()) {
            case "tokens" -> String.valueOf(tokens);
            case "tokens_formatted" -> formatter.format(tokens);
            case "tokens_short" -> formatShort(tokens);
            case "tokens_raw" -> String.valueOf(tokens);
            default -> null;
        };
    }

    private String formatShort(long tokens) {
        if (tokens < 1000) {
            return String.valueOf(tokens);
        } else if (tokens < 1000000) {
            return shortFormatter.format(tokens / 1000.0) + "K";
        } else if (tokens < 1000000000) {
            return shortFormatter.format(tokens / 1000000.0) + "M";
        } else {
            return shortFormatter.format(tokens / 1000000000.0) + "B";
        }
    }

    private void requestTokens(Player player) {
        if (plugin.isStandaloneMode()) {
            // Standalone: async DB lookup
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                plugin.getStandaloneTokenManager().getTokens(player.getUniqueId())
                    .thenAccept(tokens -> plugin.getTokenCacheManager().updateTokens(player.getUniqueId(), tokens));
            });
        } else {
            // Proxy mode
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                ByteArrayDataOutput out = ByteStreams.newDataOutput();
                out.writeUTF(Constants.ACTION_GET_TOKENS);
                out.writeUTF(plugin.getSpigotConfigManager().getSecurityToken());
                out.writeUTF(player.getUniqueId().toString());
                player.sendPluginMessage(plugin, Constants.CHANNEL, out.toByteArray());
            });
        }
    }
}
