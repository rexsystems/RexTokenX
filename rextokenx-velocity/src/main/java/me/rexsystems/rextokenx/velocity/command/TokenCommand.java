package me.rexsystems.rextokenx.velocity.command;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import me.rexsystems.rextokenx.velocity.RexTokenX;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class TokenCommand implements SimpleCommand {
    private final RexTokenX plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final List<String> shopAliases;

    public TokenCommand(RexTokenX plugin) {
        this.plugin = plugin;
        this.shopAliases = plugin.getConfigManager().getCommandAliases();
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            invocation.source().sendMessage(Component.text("This command can only be used by players!"));
            return;
        }

        String[] args = invocation.arguments();
        String commandUsed = invocation.alias().toLowerCase();
        
        // Log command execution
        String fullCommand = "/" + commandUsed + (args.length > 0 ? " " + String.join(" ", args) : "");
        plugin.getLogger().info("[RexTokenX] Player " + player.getUsername() + " (" + player.getUniqueId() + ") executed: " + fullCommand);
        
        // Check if command is a shop alias (tshop, tokenshop, etc)
        if (shopAliases.contains(commandUsed)) {
            plugin.getLogger().info("[RexTokenX] Opening shop for " + player.getUsername() + " via alias: " + commandUsed);
            openShop(player);
            return;
        }

        if (args.length == 0) {
            showBalance(player);
            return;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "balance", "bal" -> showBalance(player);
            case "shop" -> openShop(player);
            case "give" -> giveTokens(player, args);
            case "take", "remove" -> takeTokens(player, args);
            case "set" -> setTokens(player, args);
            case "reload" -> reloadPlugin(player);
            case "version", "about" -> showVersion(player);
            case "help" -> showHelp(player);
            default -> showHelp(player);
        }
    }

    private void showBalance(Player player) {
        plugin.getTokenManager().getTokens(player.getUniqueId()).thenAccept(tokens -> {
            String message = plugin.getConfigManager().getMessage("tokens-balance")
                .replace("{tokens}", String.valueOf(tokens));
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + message));
        });
    }

    private void openShop(Player player) {
        String message = plugin.getConfigManager().getMessage("prefix") + "<green>Opening shop...";
        player.sendMessage(miniMessage.deserialize(message));
        plugin.getMessageHandler().sendShopOpen(player);
    }

    private void giveTokens(Player player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.give")) {
            plugin.getLogger().warn("[RexTokenX] Player " + player.getUsername() + " tried to use /rtx give without permission");
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx give <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        plugin.getServer().getPlayer(targetName).ifPresentOrElse(target -> {
            plugin.getLogger().info("[RexTokenX] Admin " + player.getUsername() + " is giving " + amount + " tokens to " + target.getUsername());
            
            plugin.getTokenManager().addTokens(target.getUniqueId(), target.getUsername(), amount)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Successfully gave " + amount + " tokens to " + target.getUsername() + " (by " + player.getUsername() + ")");
                        
                        String adminMsg = plugin.getConfigManager().getMessage("admin-give")
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{player}", target.getUsername());
                        player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                        String targetMsg = plugin.getConfigManager().getMessage("tokens-added")
                            .replace("{amount}", String.valueOf(amount));
                        target.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                    } else {
                        plugin.getLogger().error("[RexTokenX] Failed to give " + amount + " tokens to " + target.getUsername() + " (by " + player.getUsername() + ")");
                        player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Failed to give tokens!"));
                    }
                });
        }, () -> {
            plugin.getLogger().warn("[RexTokenX] Admin " + player.getUsername() + " tried to give tokens to non-existent player: " + targetName);
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        });
    }

    private void takeTokens(Player player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.take")) {
            plugin.getLogger().warn("[RexTokenX] Player " + player.getUsername() + " tried to use /rtx take without permission");
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx take <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        plugin.getServer().getPlayer(targetName).ifPresentOrElse(target -> {
            plugin.getLogger().info("[RexTokenX] Admin " + player.getUsername() + " is taking " + amount + " tokens from " + target.getUsername());
            
            plugin.getTokenManager().removeTokens(target.getUniqueId(), target.getUsername(), amount)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Successfully took " + amount + " tokens from " + target.getUsername() + " (by " + player.getUsername() + ")");
                        
                        String adminMsg = plugin.getConfigManager().getMessage("admin-take")
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{player}", target.getUsername());
                        player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                        String targetMsg = plugin.getConfigManager().getMessage("tokens-removed")
                            .replace("{amount}", String.valueOf(amount));
                        target.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                    } else {
                        plugin.getLogger().warn("[RexTokenX] Failed to take " + amount + " tokens from " + target.getUsername() + " - insufficient balance (by " + player.getUsername() + ")");
                        player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("insufficient-tokens")));
                    }
                });
        }, () -> {
            plugin.getLogger().warn("[RexTokenX] Admin " + player.getUsername() + " tried to take tokens from non-existent player: " + targetName);
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        });
    }

    private void setTokens(Player player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.set")) {
            plugin.getLogger().warn("[RexTokenX] Player " + player.getUsername() + " tried to use /rtx set without permission");
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx set <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount < 0) {
                player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        plugin.getServer().getPlayer(targetName).ifPresentOrElse(target -> {
            plugin.getLogger().info("[RexTokenX] Admin " + player.getUsername() + " is setting " + target.getUsername() + "'s tokens to " + amount);
            
            plugin.getTokenManager().setTokens(target.getUniqueId(), target.getUsername(), amount)
                .thenAccept(v -> {
                    plugin.getLogger().info("[RexTokenX] Successfully set " + target.getUsername() + "'s tokens to " + amount + " (by " + player.getUsername() + ")");
                    
                    String adminMsg = plugin.getConfigManager().getMessage("admin-set")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{player}", target.getUsername());
                    player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                    String targetMsg = plugin.getConfigManager().getMessage("tokens-set")
                        .replace("{amount}", String.valueOf(amount));
                    target.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                });
        }, () -> {
            plugin.getLogger().warn("[RexTokenX] Admin " + player.getUsername() + " tried to set tokens for non-existent player: " + targetName);
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        });
    }

    private void showHelp(Player player) {
        player.sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        player.sendMessage(miniMessage.deserialize("<yellow>/rtx balance</yellow> <gray>- Check your token balance"));
        player.sendMessage(miniMessage.deserialize("<yellow>/rtx shop</yellow> <gray>- Open the token shop"));
        player.sendMessage(miniMessage.deserialize("<yellow>/rtx version</yellow> <gray>- Plugin information"));
        
        if (player.hasPermission("rextokenx.admin")) {
            player.sendMessage(miniMessage.deserialize("<red><bold>Admin Commands:"));
            player.sendMessage(miniMessage.deserialize("<yellow>/rtx give <player> <amount></yellow> <gray>- Give tokens"));
            player.sendMessage(miniMessage.deserialize("<yellow>/rtx take <player> <amount></yellow> <gray>- Take tokens"));
            player.sendMessage(miniMessage.deserialize("<yellow>/rtx set <player> <amount></yellow> <gray>- Set tokens"));
            player.sendMessage(miniMessage.deserialize("<yellow>/rtx reload</yellow> <gray>- Reload configuration"));
        }
        
        player.sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
    }

    private void showVersion(Player player) {
        player.sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        player.sendMessage(miniMessage.deserialize("<gray>Version: <white>1.0.0"));
        player.sendMessage(miniMessage.deserialize("<gray>Author: <white>RexSystems"));
        player.sendMessage(miniMessage.deserialize("<gray>Website: <aqua>https://rexsystems.me"));
        player.sendMessage(miniMessage.deserialize("<gray>Platform: <white>Velocity"));
        player.sendMessage(miniMessage.deserialize("<gray>License: <white>AGPL-3.0"));
        player.sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
    }

    private void reloadPlugin(Player player) {
        if (!player.hasPermission("rextokenx.admin.reload")) {
            plugin.getLogger().warn("[RexTokenX] Player " + player.getUsername() + " tried to use /rtx reload without permission");
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        plugin.getLogger().info("[RexTokenX] Admin " + player.getUsername() + " is reloading the plugin configuration");
        
        try {
            // Reload configs
            plugin.getConfigManager().loadConfig();
            plugin.getShopDataManager().loadShopData();
            
            // Broadcast shop data update to all connected Spigot servers
            plugin.getMessageHandler().broadcastShopDataUpdate();
            
            plugin.getLogger().info("[RexTokenX] Configuration reloaded successfully by " + player.getUsername());
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<green>Configuration reloaded successfully!"));
        } catch (Exception e) {
            plugin.getLogger().error("[RexTokenX] Failed to reload configuration", e);
            player.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Failed to reload configuration! Check console for errors."));
        }
    }

    @Override
    public List<String> suggest(Invocation invocation) {
        String[] args = invocation.arguments();
        List<String> suggestions = new ArrayList<>();

        if (args.length == 0 || args.length == 1) {
            suggestions.add("balance");
            suggestions.add("shop");
            suggestions.add("help");
            suggestions.add("version");
            
            if (invocation.source().hasPermission("rextokenx.admin")) {
                suggestions.add("give");
                suggestions.add("take");
                suggestions.add("set");
                suggestions.add("reload");
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") || 
                                         args[0].equalsIgnoreCase("take") || 
                                         args[0].equalsIgnoreCase("set"))) {
            plugin.getServer().getAllPlayers().forEach(p -> suggestions.add(p.getUsername()));
        }

        return suggestions;
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        return CompletableFuture.completedFuture(suggest(invocation));
    }
}
