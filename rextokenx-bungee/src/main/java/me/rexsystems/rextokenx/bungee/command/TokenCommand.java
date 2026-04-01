package me.rexsystems.rextokenx.bungee.command;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Command;
import net.md_5.bungee.api.plugin.TabExecutor;
import me.rexsystems.rextokenx.bungee.RexTokenXBungee;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class TokenCommand extends Command implements TabExecutor {
    private final RexTokenXBungee plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final List<String> shopAliases;

    public TokenCommand(RexTokenXBungee plugin, String name, String permission, String... aliases) {
        super(name, permission, aliases);
        this.plugin = plugin;
        this.shopAliases = plugin.getConfigManager().getCommandAliases();
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof ProxiedPlayer)) {
            sender.sendMessage(new net.md_5.bungee.api.chat.TextComponent("This command can only be used by players!"));
            return;
        }

        ProxiedPlayer player = (ProxiedPlayer) sender;
        String commandUsed = getName().toLowerCase();
        
        // Log command execution
        String fullCommand = "/" + commandUsed + (args.length > 0 ? " " + String.join(" ", args) : "");
        plugin.getLogger().info("[RexTokenX] Player " + player.getName() + " (" + player.getUniqueId() + ") executed: " + fullCommand);
        
        // Check if command is a shop alias
        if (shopAliases.contains(commandUsed)) {
            plugin.getLogger().info("[RexTokenX] Opening shop for " + player.getName() + " via alias: " + commandUsed);
            openShop(player);
            return;
        }

        if (args.length == 0) {
            showBalance(player);
            return;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "balance":
            case "bal":
                showBalance(player);
                break;
            case "shop":
                openShop(player);
                break;
            case "give":
                giveTokens(player, args);
                break;
            case "take":
            case "remove":
                takeTokens(player, args);
                break;
            case "set":
                setTokens(player, args);
                break;
            case "reload":
                reloadPlugin(player);
                break;
            case "version":
            case "about":
                showVersion(player);
                break;
            case "help":
            default:
                showHelp(player);
                break;
        }
    }

    private void showBalance(ProxiedPlayer player) {
        plugin.getTokenManager().getTokens(player.getUniqueId()).thenAccept(tokens -> {
            String message = plugin.getConfigManager().getMessage("tokens-balance")
                .replace("{tokens}", String.valueOf(tokens));
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + message));
        });
    }

    private void openShop(ProxiedPlayer player) {
        String message = plugin.getConfigManager().getMessage("prefix") + "<green>Opening shop...";
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize(message));
        plugin.getMessageHandler().sendShopOpen(player);
    }

    private void giveTokens(ProxiedPlayer player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.give")) {
            plugin.getLogger().warning("[RexTokenX] Player " + player.getName() + " tried to use /rtx give without permission");
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx give <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        ProxiedPlayer target = ProxyServer.getInstance().getPlayer(targetName);
        if (target != null) {
            plugin.getLogger().info("[RexTokenX] Admin " + player.getName() + " is giving " + amount + " tokens to " + target.getName());
            
            plugin.getTokenManager().addTokens(target.getUniqueId(), target.getName(), amount)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Successfully gave " + amount + " tokens to " + target.getName() + " (by " + player.getName() + ")");
                        
                        String adminMsg = plugin.getConfigManager().getMessage("admin-give")
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{player}", target.getName());
                        plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                        String targetMsg = plugin.getConfigManager().getMessage("tokens-added")
                            .replace("{amount}", String.valueOf(amount));
                        plugin.adventure().player(target).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                    } else {
                        plugin.getLogger().severe("[RexTokenX] Failed to give " + amount + " tokens to " + target.getName() + " (by " + player.getName() + ")");
                        plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Failed to give tokens!"));
                    }
                });
        } else {
            plugin.getLogger().warning("[RexTokenX] Admin " + player.getName() + " tried to give tokens to non-existent player: " + targetName);
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        }
    }

    private void takeTokens(ProxiedPlayer player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.take")) {
            plugin.getLogger().warning("[RexTokenX] Player " + player.getName() + " tried to use /rtx take without permission");
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx take <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        ProxiedPlayer target = ProxyServer.getInstance().getPlayer(targetName);
        if (target != null) {
            plugin.getLogger().info("[RexTokenX] Admin " + player.getName() + " is taking " + amount + " tokens from " + target.getName());
            
            plugin.getTokenManager().removeTokens(target.getUniqueId(), target.getName(), amount)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Successfully took " + amount + " tokens from " + target.getName() + " (by " + player.getName() + ")");
                        
                        String adminMsg = plugin.getConfigManager().getMessage("admin-take")
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{player}", target.getName());
                        plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                        String targetMsg = plugin.getConfigManager().getMessage("tokens-removed")
                            .replace("{amount}", String.valueOf(amount));
                        plugin.adventure().player(target).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                    } else {
                        plugin.getLogger().warning("[RexTokenX] Failed to take " + amount + " tokens from " + target.getName() + " - insufficient balance (by " + player.getName() + ")");
                        plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("insufficient-tokens")));
                    }
                });
        } else {
            plugin.getLogger().warning("[RexTokenX] Admin " + player.getName() + " tried to take tokens from non-existent player: " + targetName);
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        }
    }

    private void setTokens(ProxiedPlayer player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.set")) {
            plugin.getLogger().warning("[RexTokenX] Player " + player.getName() + " tried to use /rtx set without permission");
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx set <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount < 0) {
                plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        ProxiedPlayer target = ProxyServer.getInstance().getPlayer(targetName);
        if (target != null) {
            plugin.getLogger().info("[RexTokenX] Admin " + player.getName() + " is setting " + target.getName() + "'s tokens to " + amount);
            
            plugin.getTokenManager().setTokens(target.getUniqueId(), target.getName(), amount)
                .thenAccept(v -> {
                    plugin.getLogger().info("[RexTokenX] Successfully set " + target.getName() + "'s tokens to " + amount + " (by " + player.getName() + ")");
                    
                    String adminMsg = plugin.getConfigManager().getMessage("admin-set")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{player}", target.getName());
                    plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                    String targetMsg = plugin.getConfigManager().getMessage("tokens-set")
                        .replace("{amount}", String.valueOf(amount));
                    plugin.adventure().player(target).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                });
        } else {
            plugin.getLogger().warning("[RexTokenX] Admin " + player.getName() + " tried to set tokens for non-existent player: " + targetName);
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        }
    }

    private void showHelp(ProxiedPlayer player) {
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<yellow>/rtx balance</yellow> <gray>- Check your token balance"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<yellow>/rtx shop</yellow> <gray>- Open the token shop"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<yellow>/rtx version</yellow> <gray>- Plugin information"));
        
        if (player.hasPermission("rextokenx.admin")) {
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<red><bold>Admin Commands:"));
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<yellow>/rtx give <player> <amount></yellow> <gray>- Give tokens"));
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<yellow>/rtx take <player> <amount></yellow> <gray>- Take tokens"));
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<yellow>/rtx set <player> <amount></yellow> <gray>- Set tokens"));
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<yellow>/rtx reload</yellow> <gray>- Reload configuration"));
        }
        
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
    }

    private void showVersion(ProxiedPlayer player) {
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray>Version: <white>1.0.0"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray>Author: <white>RexSystems"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray>Website: <aqua>https://rexsystems.me"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray>Platform: <white>BungeeCord"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray>License: <white>AGPL-3.0"));
        plugin.adventure().player(player).sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
    }

    private void reloadPlugin(ProxiedPlayer player) {
        if (!player.hasPermission("rextokenx.admin.reload")) {
            plugin.getLogger().warning("[RexTokenX] Player " + player.getName() + " tried to use /rtx reload without permission");
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        plugin.getLogger().info("[RexTokenX] Admin " + player.getName() + " is reloading the plugin configuration");
        
        try {
            // Reload configs
            plugin.getConfigManager().loadConfig();
            plugin.getShopDataManager().loadShopData();
            
            // Broadcast shop data update to all connected Spigot servers
            plugin.getMessageHandler().broadcastShopDataUpdate();
            
            plugin.getLogger().info("[RexTokenX] Configuration reloaded successfully by " + player.getName());
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<green>Configuration reloaded successfully!"));
        } catch (Exception e) {
            plugin.getLogger().severe("[RexTokenX] Failed to reload configuration: " + e.getMessage());
            plugin.adventure().player(player).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Failed to reload configuration! Check console for errors."));
        }
    }

    @Override
    public Iterable<String> onTabComplete(CommandSender sender, String[] args) {
        List<String> suggestions = new ArrayList<>();

        if (args.length <= 1) {
            suggestions.add("balance");
            suggestions.add("shop");
            suggestions.add("help");
            suggestions.add("version");
            
            if (sender.hasPermission("rextokenx.admin")) {
                suggestions.add("give");
                suggestions.add("take");
                suggestions.add("set");
                suggestions.add("reload");
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") || 
                                           args[0].equalsIgnoreCase("take") || 
                                           args[0].equalsIgnoreCase("set"))) {
            suggestions.addAll(ProxyServer.getInstance().getPlayers().stream()
                .map(ProxiedPlayer::getName)
                .collect(Collectors.toList()));
        }

        if (args.length > 0) {
            String lastArg = args[args.length - 1].toLowerCase();
            return suggestions.stream()
                .filter(s -> s.toLowerCase().startsWith(lastArg))
                .collect(Collectors.toList());
        }

        return suggestions;
    }
}
