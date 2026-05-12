package me.rexsystems.rextokenx.bungee.command;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Command;
import net.md_5.bungee.api.plugin.TabExecutor;
import me.rexsystems.rextokenx.bungee.RexTokenXBungee;
import me.rexsystems.rextokenx.common.TopEntry;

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
        String commandUsed = getName().toLowerCase();
        boolean isPlayer = sender instanceof ProxiedPlayer;
        String senderName = isPlayer ? ((ProxiedPlayer) sender).getName() : "CONSOLE";

        // Log command execution
        String fullCommand = "/" + commandUsed + (args.length > 0 ? " " + String.join(" ", args) : "");
        plugin.getLogger().info("[RexTokenX] " + senderName + " executed: " + fullCommand);

        // Shop alias - only players
        if (shopAliases.contains(commandUsed)) {
            if (!isPlayer) {
                sendMessage(sender, "<red>This command can only be used by players!");
                return;
            }
            plugin.getLogger().info("[RexTokenX] Opening shop for " + senderName + " via alias: " + commandUsed);
            openShop((ProxiedPlayer) sender);
            return;
        }

        if (args.length == 0) {
            if (!isPlayer) {
                showHelp(sender);
                return;
            }
            showBalance((ProxiedPlayer) sender);
            return;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "balance":
            case "bal":
                if (!isPlayer) {
                    sendMessage(sender, "<red>This command can only be used by players!");
                    return;
                }
                showBalance((ProxiedPlayer) sender);
                break;
            case "shop":
                if (!isPlayer) {
                    sendMessage(sender, "<red>This command can only be used by players!");
                    return;
                }
                openShop((ProxiedPlayer) sender);
                break;
            case "give":
                giveTokens(sender, args);
                break;
            case "take":
            case "remove":
                takeTokens(sender, args);
                break;
            case "set":
                setTokens(sender, args);
                break;
            case "reload":
                reloadPlugin(sender);
                break;
            case "top":
                showTop(sender, args);
                break;
            case "version":
            case "about":
                showVersion(sender);
                break;
            case "help":
            default:
                showHelp(sender);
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

    private void giveTokens(CommandSender sender, String[] args) {
        String senderName = sender instanceof ProxiedPlayer ? ((ProxiedPlayer) sender).getName() : "CONSOLE";

        // Console always has permission; players need rextokenx.admin.give
        if (sender instanceof ProxiedPlayer && !sender.hasPermission("rextokenx.admin.give")) {
            plugin.getLogger().warning("[RexTokenX] Player " + senderName + " tried to use /rtx give without permission");
            sendMessage(sender, plugin.getConfigManager().getMessage("no-permission"));
            return;
        }

        if (args.length < 3) {
            sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx give <player> <amount>");
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                sendMessage(sender, plugin.getConfigManager().getMessage("invalid-amount"));
                return;
            }
        } catch (NumberFormatException e) {
            sendMessage(sender, plugin.getConfigManager().getMessage("invalid-amount"));
            return;
        }

        ProxiedPlayer target = ProxyServer.getInstance().getPlayer(targetName);
        if (target != null) {
            plugin.getLogger().info("[RexTokenX] " + senderName + " is giving " + amount + " tokens to " + target.getName());

            plugin.getTokenManager().addTokens(target.getUniqueId(), target.getName(), amount)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Successfully gave " + amount + " tokens to " + target.getName() + " (by " + senderName + ")");

                        String adminMsg = plugin.getConfigManager().getMessage("admin-give")
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{player}", target.getName());
                        sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + adminMsg);

                        String targetMsg = plugin.getConfigManager().getMessage("tokens-added")
                            .replace("{amount}", String.valueOf(amount));
                        plugin.adventure().player(target).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                    } else {
                        plugin.getLogger().severe("[RexTokenX] Failed to give " + amount + " tokens to " + target.getName() + " (by " + senderName + ")");
                        sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + "<red>Failed to give tokens!");
                    }
                });
        } else {
            plugin.getLogger().warning("[RexTokenX] " + senderName + " tried to give tokens to non-existent player: " + targetName);
            sendMessage(sender, plugin.getConfigManager().getMessage("player-not-found"));
        }
    }

    private void takeTokens(CommandSender sender, String[] args) {
        String senderName = sender instanceof ProxiedPlayer ? ((ProxiedPlayer) sender).getName() : "CONSOLE";

        if (sender instanceof ProxiedPlayer && !sender.hasPermission("rextokenx.admin.take")) {
            plugin.getLogger().warning("[RexTokenX] Player " + senderName + " tried to use /rtx take without permission");
            sendMessage(sender, plugin.getConfigManager().getMessage("no-permission"));
            return;
        }

        if (args.length < 3) {
            sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx take <player> <amount>");
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                sendMessage(sender, plugin.getConfigManager().getMessage("invalid-amount"));
                return;
            }
        } catch (NumberFormatException e) {
            sendMessage(sender, plugin.getConfigManager().getMessage("invalid-amount"));
            return;
        }

        ProxiedPlayer target = ProxyServer.getInstance().getPlayer(targetName);
        if (target != null) {
            plugin.getLogger().info("[RexTokenX] " + senderName + " is taking " + amount + " tokens from " + target.getName());

            plugin.getTokenManager().removeTokens(target.getUniqueId(), target.getName(), amount)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Successfully took " + amount + " tokens from " + target.getName() + " (by " + senderName + ")");

                        String adminMsg = plugin.getConfigManager().getMessage("admin-take")
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{player}", target.getName());
                        sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + adminMsg);

                        String targetMsg = plugin.getConfigManager().getMessage("tokens-removed")
                            .replace("{amount}", String.valueOf(amount));
                        plugin.adventure().player(target).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                    } else {
                        plugin.getLogger().warning("[RexTokenX] Failed to take " + amount + " tokens from " + target.getName() + " - insufficient balance (by " + senderName + ")");
                        sendMessage(sender, plugin.getConfigManager().getMessage("insufficient-tokens"));
                    }
                });
        } else {
            plugin.getLogger().warning("[RexTokenX] " + senderName + " tried to take tokens from non-existent player: " + targetName);
            sendMessage(sender, plugin.getConfigManager().getMessage("player-not-found"));
        }
    }

    private void setTokens(CommandSender sender, String[] args) {
        String senderName = sender instanceof ProxiedPlayer ? ((ProxiedPlayer) sender).getName() : "CONSOLE";

        if (sender instanceof ProxiedPlayer && !sender.hasPermission("rextokenx.admin.set")) {
            plugin.getLogger().warning("[RexTokenX] Player " + senderName + " tried to use /rtx set without permission");
            sendMessage(sender, plugin.getConfigManager().getMessage("no-permission"));
            return;
        }

        if (args.length < 3) {
            sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx set <player> <amount>");
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount < 0) {
                sendMessage(sender, plugin.getConfigManager().getMessage("invalid-amount"));
                return;
            }
        } catch (NumberFormatException e) {
            sendMessage(sender, plugin.getConfigManager().getMessage("invalid-amount"));
            return;
        }

        ProxiedPlayer target = ProxyServer.getInstance().getPlayer(targetName);
        if (target != null) {
            plugin.getLogger().info("[RexTokenX] " + senderName + " is setting " + target.getName() + "'s tokens to " + amount);

            plugin.getTokenManager().setTokens(target.getUniqueId(), target.getName(), amount)
                .thenAccept(v -> {
                    plugin.getLogger().info("[RexTokenX] Successfully set " + target.getName() + "'s tokens to " + amount + " (by " + senderName + ")");

                    String adminMsg = plugin.getConfigManager().getMessage("admin-set")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{player}", target.getName());
                    sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + adminMsg);

                    String targetMsg = plugin.getConfigManager().getMessage("tokens-set")
                        .replace("{amount}", String.valueOf(amount));
                    plugin.adventure().player(target).sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                });
        } else {
            plugin.getLogger().warning("[RexTokenX] " + senderName + " tried to set tokens for non-existent player: " + targetName);
            sendMessage(sender, plugin.getConfigManager().getMessage("player-not-found"));
        }
    }

    private void showHelp(CommandSender sender) {
        sendMessage(sender, "<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>");
        sendMessage(sender, "<yellow>/rtx balance</yellow> <gray>- Check your token balance");
        sendMessage(sender, "<yellow>/rtx shop</yellow> <gray>- Open the token shop");
        sendMessage(sender, "<yellow>/rtx version</yellow> <gray>- Plugin information");

        if (!(sender instanceof ProxiedPlayer) || sender.hasPermission("rextokenx.top")) {
            sendMessage(sender, "<yellow>/rtx top [page]</yellow> <gray>- Show the token leaderboard");
        }

        if (!(sender instanceof ProxiedPlayer) || sender.hasPermission("rextokenx.admin")) {
            sendMessage(sender, "<red><bold>Admin Commands:");
            sendMessage(sender, "<yellow>/rtx give <player> <amount></yellow> <gray>- Give tokens");
            sendMessage(sender, "<yellow>/rtx take <player> <amount></yellow> <gray>- Take tokens");
            sendMessage(sender, "<yellow>/rtx set <player> <amount></yellow> <gray>- Set tokens");
            sendMessage(sender, "<yellow>/rtx reload</yellow> <gray>- Reload configuration");
        }

        sendMessage(sender, "<gray><st>                                                      </st>");
    }

    private void showVersion(CommandSender sender) {
        sendMessage(sender, "<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>");
        sendMessage(sender, "<gray>Version: <white>1.0.0");
        sendMessage(sender, "<gray>Author: <white>RexSystems");
        sendMessage(sender, "<gray>Website: <aqua>https://rexsystems.me");
        sendMessage(sender, "<gray>Platform: <white>BungeeCord");
        sendMessage(sender, "<gray>License: <white>AGPL-3.0");
        sendMessage(sender, "<gray><st>                                                      </st>");
    }

    private void reloadPlugin(CommandSender sender) {
        String senderName = sender instanceof ProxiedPlayer ? ((ProxiedPlayer) sender).getName() : "CONSOLE";

        if (sender instanceof ProxiedPlayer && !sender.hasPermission("rextokenx.admin.reload")) {
            plugin.getLogger().warning("[RexTokenX] Player " + senderName + " tried to use /rtx reload without permission");
            sendMessage(sender, plugin.getConfigManager().getMessage("no-permission"));
            return;
        }

        plugin.getLogger().info("[RexTokenX] " + senderName + " is reloading the plugin configuration");

        try {
            // Reload configs
            plugin.getConfigManager().loadConfig();
            plugin.getShopDataManager().loadShopData();

            // Broadcast shop data update to all connected Spigot servers
            plugin.getMessageHandler().broadcastShopDataUpdate();

            plugin.getLogger().info("[RexTokenX] Configuration reloaded successfully by " + senderName);
            sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + "<green>Configuration reloaded successfully!");
        } catch (Exception e) {
            plugin.getLogger().severe("[RexTokenX] Failed to reload configuration: " + e.getMessage());
            sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + "<red>Failed to reload configuration! Check console for errors.");
        }
    }

    private void showTop(CommandSender sender, String[] args) {
        // Console always has permission; players need rextokenx.top
        if (sender instanceof ProxiedPlayer && !sender.hasPermission("rextokenx.top")) {
            sendMessage(sender, plugin.getConfigManager().getMessage("no-permission"));
            return;
        }

        int requestedPage = 1;
        if (args.length >= 2) {
            try {
                requestedPage = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + "<red>Invalid page number!");
                return;
            }
        }
        if (requestedPage < 1) requestedPage = 1;

        int pageSize = plugin.getConfigManager().getTopPageSize();
        final int page = requestedPage;

        plugin.getDatabaseManager().countPlayers().thenAccept(total -> {
            if (total <= 0) {
                sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + plugin.getConfigManager().getMessage("top-empty"));
                return;
            }

            int totalPages = (int) Math.ceil((double) total / pageSize);
            if (page > totalPages) {
                String msg = plugin.getConfigManager().getMessage("top-invalid-page")
                    .replace("{pages}", String.valueOf(totalPages));
                sendMessage(sender, plugin.getConfigManager().getMessage("prefix") + msg);
                return;
            }

            int offset = (page - 1) * pageSize;

            plugin.getDatabaseManager().getTopTokens(pageSize, offset).thenAccept(entries -> {
                String header = plugin.getConfigManager().getMessage("top-header")
                    .replace("{page}", String.valueOf(page))
                    .replace("{pages}", String.valueOf(totalPages));
                sendMessage(sender, header);

                String entryFormat = plugin.getConfigManager().getMessage("top-entry");
                int rank = offset;
                for (TopEntry entry : entries) {
                    rank++;
                    String line = entryFormat
                        .replace("{rank}", String.valueOf(rank))
                        .replace("{player}", entry.username() != null ? entry.username() : "Unknown")
                        .replace("{tokens}", String.valueOf(entry.tokens()));
                    sendMessage(sender, line);
                }

                String footer = plugin.getConfigManager().getMessage("top-footer")
                    .replace("{page}", String.valueOf(page))
                    .replace("{pages}", String.valueOf(totalPages));
                sendMessage(sender, footer);
            });
        });
    }

    /**
     * Sends a MiniMessage-formatted message to either a player or the console.
     */
    private void sendMessage(CommandSender sender, String miniMessageText) {
        Component component = miniMessage.deserialize(miniMessageText);
        if (sender instanceof ProxiedPlayer) {
            plugin.adventure().player((ProxiedPlayer) sender).sendMessage(component);
        } else {
            plugin.adventure().sender(sender).sendMessage(component);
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

            if (!(sender instanceof ProxiedPlayer) || sender.hasPermission("rextokenx.top")) {
                suggestions.add("top");
            }

            if (!(sender instanceof ProxiedPlayer) || sender.hasPermission("rextokenx.admin")) {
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
