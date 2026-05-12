package me.rexsystems.rextokenx.velocity.command;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import me.rexsystems.rextokenx.velocity.RexTokenX;
import me.rexsystems.rextokenx.common.TopEntry;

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
        CommandSource source = invocation.source();
        String[] args = invocation.arguments();
        String commandUsed = invocation.alias().toLowerCase();
        boolean isPlayer = source instanceof Player;
        String senderName = isPlayer ? ((Player) source).getUsername() : "CONSOLE";

        // Log command execution
        String fullCommand = "/" + commandUsed + (args.length > 0 ? " " + String.join(" ", args) : "");
        plugin.getLogger().info("[RexTokenX] " + senderName + " executed: " + fullCommand);

        // Shop alias - only players
        if (shopAliases.contains(commandUsed)) {
            if (!isPlayer) {
                source.sendMessage(miniMessage.deserialize("<red>This command can only be used by players!"));
                return;
            }
            plugin.getLogger().info("[RexTokenX] Opening shop for " + senderName + " via alias: " + commandUsed);
            openShop((Player) source);
            return;
        }

        if (args.length == 0) {
            if (!isPlayer) {
                showHelp(source);
                return;
            }
            showBalance((Player) source);
            return;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "balance", "bal" -> {
                if (!isPlayer) {
                    source.sendMessage(miniMessage.deserialize("<red>This command can only be used by players!"));
                    return;
                }
                showBalance((Player) source);
            }
            case "shop" -> {
                if (!isPlayer) {
                    source.sendMessage(miniMessage.deserialize("<red>This command can only be used by players!"));
                    return;
                }
                openShop((Player) source);
            }
            case "give" -> giveTokens(source, args);
            case "take", "remove" -> takeTokens(source, args);
            case "set" -> setTokens(source, args);
            case "reload" -> reloadPlugin(source);
            case "top" -> showTop(source, args);
            case "version", "about" -> showVersion(source);
            case "help" -> showHelp(source);
            default -> showHelp(source);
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

    private void giveTokens(CommandSource source, String[] args) {
        String senderName = source instanceof Player ? ((Player) source).getUsername() : "CONSOLE";

        // Console always has permission; players need rextokenx.admin.give
        if (source instanceof Player && !source.hasPermission("rextokenx.admin.give")) {
            plugin.getLogger().warn("[RexTokenX] Player " + senderName + " tried to use /rtx give without permission");
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx give <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        plugin.getServer().getPlayer(targetName).ifPresentOrElse(target -> {
            plugin.getLogger().info("[RexTokenX] " + senderName + " is giving " + amount + " tokens to " + target.getUsername());

            plugin.getTokenManager().addTokens(target.getUniqueId(), target.getUsername(), amount)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Successfully gave " + amount + " tokens to " + target.getUsername() + " (by " + senderName + ")");

                        String adminMsg = plugin.getConfigManager().getMessage("admin-give")
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{player}", target.getUsername());
                        source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                        String targetMsg = plugin.getConfigManager().getMessage("tokens-added")
                            .replace("{amount}", String.valueOf(amount));
                        target.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                    } else {
                        plugin.getLogger().error("[RexTokenX] Failed to give " + amount + " tokens to " + target.getUsername() + " (by " + senderName + ")");
                        source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Failed to give tokens!"));
                    }
                });
        }, () -> {
            plugin.getLogger().warn("[RexTokenX] " + senderName + " tried to give tokens to non-existent player: " + targetName);
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        });
    }

    private void takeTokens(CommandSource source, String[] args) {
        String senderName = source instanceof Player ? ((Player) source).getUsername() : "CONSOLE";

        if (source instanceof Player && !source.hasPermission("rextokenx.admin.take")) {
            plugin.getLogger().warn("[RexTokenX] Player " + senderName + " tried to use /rtx take without permission");
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx take <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        plugin.getServer().getPlayer(targetName).ifPresentOrElse(target -> {
            plugin.getLogger().info("[RexTokenX] " + senderName + " is taking " + amount + " tokens from " + target.getUsername());

            plugin.getTokenManager().removeTokens(target.getUniqueId(), target.getUsername(), amount)
                .thenAccept(success -> {
                    if (success) {
                        plugin.getLogger().info("[RexTokenX] Successfully took " + amount + " tokens from " + target.getUsername() + " (by " + senderName + ")");

                        String adminMsg = plugin.getConfigManager().getMessage("admin-take")
                            .replace("{amount}", String.valueOf(amount))
                            .replace("{player}", target.getUsername());
                        source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                        String targetMsg = plugin.getConfigManager().getMessage("tokens-removed")
                            .replace("{amount}", String.valueOf(amount));
                        target.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                    } else {
                        plugin.getLogger().warn("[RexTokenX] Failed to take " + amount + " tokens from " + target.getUsername() + " - insufficient balance (by " + senderName + ")");
                        source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("insufficient-tokens")));
                    }
                });
        }, () -> {
            plugin.getLogger().warn("[RexTokenX] " + senderName + " tried to take tokens from non-existent player: " + targetName);
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        });
    }

    private void setTokens(CommandSource source, String[] args) {
        String senderName = source instanceof Player ? ((Player) source).getUsername() : "CONSOLE";

        if (source instanceof Player && !source.hasPermission("rextokenx.admin.set")) {
            plugin.getLogger().warn("[RexTokenX] Player " + senderName + " tried to use /rtx set without permission");
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Usage: /rtx set <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount < 0) {
                source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("invalid-amount")));
            return;
        }

        plugin.getServer().getPlayer(targetName).ifPresentOrElse(target -> {
            plugin.getLogger().info("[RexTokenX] " + senderName + " is setting " + target.getUsername() + "'s tokens to " + amount);

            plugin.getTokenManager().setTokens(target.getUniqueId(), target.getUsername(), amount)
                .thenAccept(v -> {
                    plugin.getLogger().info("[RexTokenX] Successfully set " + target.getUsername() + "'s tokens to " + amount + " (by " + senderName + ")");

                    String adminMsg = plugin.getConfigManager().getMessage("admin-set")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{player}", target.getUsername());
                    source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + adminMsg));

                    String targetMsg = plugin.getConfigManager().getMessage("tokens-set")
                        .replace("{amount}", String.valueOf(amount));
                    target.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + targetMsg));
                });
        }, () -> {
            plugin.getLogger().warn("[RexTokenX] " + senderName + " tried to set tokens for non-existent player: " + targetName);
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("player-not-found")));
        });
    }

    private void showHelp(CommandSource source) {
        source.sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        source.sendMessage(miniMessage.deserialize("<yellow>/rtx balance</yellow> <gray>- Check your token balance"));
        source.sendMessage(miniMessage.deserialize("<yellow>/rtx shop</yellow> <gray>- Open the token shop"));
        source.sendMessage(miniMessage.deserialize("<yellow>/rtx version</yellow> <gray>- Plugin information"));

        if (!(source instanceof Player) || source.hasPermission("rextokenx.top")) {
            source.sendMessage(miniMessage.deserialize("<yellow>/rtx top [page]</yellow> <gray>- Show the token leaderboard"));
        }

        if (!(source instanceof Player) || source.hasPermission("rextokenx.admin")) {
            source.sendMessage(miniMessage.deserialize("<red><bold>Admin Commands:"));
            source.sendMessage(miniMessage.deserialize("<yellow>/rtx give <player> <amount></yellow> <gray>- Give tokens"));
            source.sendMessage(miniMessage.deserialize("<yellow>/rtx take <player> <amount></yellow> <gray>- Take tokens"));
            source.sendMessage(miniMessage.deserialize("<yellow>/rtx set <player> <amount></yellow> <gray>- Set tokens"));
            source.sendMessage(miniMessage.deserialize("<yellow>/rtx reload</yellow> <gray>- Reload configuration"));
        }

        source.sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
    }

    private void showVersion(CommandSource source) {
        source.sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        source.sendMessage(miniMessage.deserialize("<gray>Version: <white>1.0.0"));
        source.sendMessage(miniMessage.deserialize("<gray>Author: <white>RexSystems"));
        source.sendMessage(miniMessage.deserialize("<gray>Website: <aqua>https://rexsystems.me"));
        source.sendMessage(miniMessage.deserialize("<gray>Platform: <white>Velocity"));
        source.sendMessage(miniMessage.deserialize("<gray>License: <white>AGPL-3.0"));
        source.sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
    }

    private void reloadPlugin(CommandSource source) {
        String senderName = source instanceof Player ? ((Player) source).getUsername() : "CONSOLE";

        if (source instanceof Player && !source.hasPermission("rextokenx.admin.reload")) {
            plugin.getLogger().warn("[RexTokenX] Player " + senderName + " tried to use /rtx reload without permission");
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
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
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<green>Configuration reloaded successfully!"));
        } catch (Exception e) {
            plugin.getLogger().error("[RexTokenX] Failed to reload configuration", e);
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Failed to reload configuration! Check console for errors."));
        }
    }

    private void showTop(CommandSource source, String[] args) {
        // Console always has permission; players need rextokenx.top
        if (source instanceof Player && !source.hasPermission("rextokenx.top")) {
            source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("no-permission")));
            return;
        }

        int requestedPage = 1;
        if (args.length >= 2) {
            try {
                requestedPage = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + "<red>Invalid page number!"));
                return;
            }
        }
        if (requestedPage < 1) requestedPage = 1;

        int pageSize = plugin.getConfigManager().getTopPageSize();
        final int page = requestedPage;

        plugin.getDatabaseManager().countPlayers().thenAccept(total -> {
            if (total <= 0) {
                source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + plugin.getConfigManager().getMessage("top-empty")));
                return;
            }

            int totalPages = (int) Math.ceil((double) total / pageSize);
            if (page > totalPages) {
                String msg = plugin.getConfigManager().getMessage("top-invalid-page")
                    .replace("{pages}", String.valueOf(totalPages));
                source.sendMessage(miniMessage.deserialize(plugin.getConfigManager().getMessage("prefix") + msg));
                return;
            }

            int offset = (page - 1) * pageSize;

            plugin.getDatabaseManager().getTopTokens(pageSize, offset).thenAccept(entries -> {
                String header = plugin.getConfigManager().getMessage("top-header")
                    .replace("{page}", String.valueOf(page))
                    .replace("{pages}", String.valueOf(totalPages));
                source.sendMessage(miniMessage.deserialize(header));

                String entryFormat = plugin.getConfigManager().getMessage("top-entry");
                int rank = offset;
                for (TopEntry entry : entries) {
                    rank++;
                    String line = entryFormat
                        .replace("{rank}", String.valueOf(rank))
                        .replace("{player}", entry.username() != null ? entry.username() : "Unknown")
                        .replace("{tokens}", String.valueOf(entry.tokens()));
                    source.sendMessage(miniMessage.deserialize(line));
                }

                String footer = plugin.getConfigManager().getMessage("top-footer")
                    .replace("{page}", String.valueOf(page))
                    .replace("{pages}", String.valueOf(totalPages));
                source.sendMessage(miniMessage.deserialize(footer));
            });
        });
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

            if (!(invocation.source() instanceof Player) || invocation.source().hasPermission("rextokenx.top")) {
                suggestions.add("top");
            }

            if (!(invocation.source() instanceof Player) || invocation.source().hasPermission("rextokenx.admin")) {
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
