package me.rexsystems.rextokenx.spigot.command;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;
import me.rexsystems.rextokenx.common.TopEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class SpigotTokenCommand implements CommandExecutor, TabCompleter {
    private final RexTokenXSpigot plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public SpigotTokenCommand(RexTokenXSpigot plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String commandUsed = label.toLowerCase();
        boolean isPlayer = sender instanceof Player;

        // Shop alias - only players
        if (plugin.getSpigotConfigManager().getCommandAliases().contains(commandUsed)) {
            if (!isPlayer) {
                sender.sendMessage(miniMessage.deserialize("<red>This command can only be used by players!"));
                return true;
            }
            openShop((Player) sender);
            return true;
        }

        if (args.length == 0) {
            if (!isPlayer) {
                showHelp(sender);
                return true;
            }
            showBalance((Player) sender);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "balance":
            case "bal":
                if (!isPlayer) {
                    sender.sendMessage(miniMessage.deserialize("<red>This command can only be used by players!"));
                    return true;
                }
                showBalance((Player) sender);
                break;
            case "shop":
                if (!isPlayer) {
                    sender.sendMessage(miniMessage.deserialize("<red>This command can only be used by players!"));
                    return true;
                }
                openShop((Player) sender);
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

        return true;
    }

    private void showBalance(Player player) {
        plugin.getStandaloneTokenManager().getTokens(player.getUniqueId()).thenAccept(tokens -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                String message = plugin.getSpigotConfigManager().getMessage("tokens-balance")
                    .replace("{tokens}", String.valueOf(tokens));
                player.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("prefix") + message));
            });
        });
    }

    private void openShop(Player player) {
        player.sendMessage(miniMessage.deserialize(
            plugin.getSpigotConfigManager().getMessage("prefix") + "<green>Opening shop..."));
        plugin.getShopManager().openShop(player);
    }

    private void giveTokens(CommandSender sender, String[] args) {
        // Console always has permission; players need rextokenx.admin.give
        if (sender instanceof Player && !sender.hasPermission("rextokenx.admin.give") && !sender.hasPermission("rextokenx.admin")) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Usage: /rtx give <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                sender.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("invalid-amount")));
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null || !target.isOnline()) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("player-not-found")));
            return;
        }

        plugin.getStandaloneTokenManager().addTokens(target.getUniqueId(), target.getName(), amount)
            .thenAccept(success -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (success) {
                    String adminMsg = plugin.getSpigotConfigManager().getMessage("admin-give")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{player}", target.getName());
                    sender.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + adminMsg));

                    String targetMsg = plugin.getSpigotConfigManager().getMessage("tokens-added")
                        .replace("{amount}", String.valueOf(amount));
                    target.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + targetMsg));
                } else {
                    sender.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Failed to give tokens!"));
                }
            }));
    }

    private void takeTokens(CommandSender sender, String[] args) {
        if (sender instanceof Player && !sender.hasPermission("rextokenx.admin.take") && !sender.hasPermission("rextokenx.admin")) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Usage: /rtx take <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                sender.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("invalid-amount")));
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null || !target.isOnline()) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("player-not-found")));
            return;
        }

        plugin.getStandaloneTokenManager().removeTokens(target.getUniqueId(), target.getName(), amount)
            .thenAccept(success -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (success) {
                    String adminMsg = plugin.getSpigotConfigManager().getMessage("admin-take")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{player}", target.getName());
                    sender.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + adminMsg));

                    String targetMsg = plugin.getSpigotConfigManager().getMessage("tokens-removed")
                        .replace("{amount}", String.valueOf(amount));
                    target.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + targetMsg));
                } else {
                    sender.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("insufficient-tokens")));
                }
            }));
    }

    private void setTokens(CommandSender sender, String[] args) {
        if (sender instanceof Player && !sender.hasPermission("rextokenx.admin.set") && !sender.hasPermission("rextokenx.admin")) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Usage: /rtx set <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount < 0) {
                sender.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("invalid-amount")));
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null || !target.isOnline()) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("player-not-found")));
            return;
        }

        plugin.getStandaloneTokenManager().setTokens(target.getUniqueId(), target.getName(), amount)
            .thenAccept(v -> Bukkit.getScheduler().runTask(plugin, () -> {
                String adminMsg = plugin.getSpigotConfigManager().getMessage("admin-set")
                    .replace("{amount}", String.valueOf(amount))
                    .replace("{player}", target.getName());
                sender.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("prefix") + adminMsg));

                String targetMsg = plugin.getSpigotConfigManager().getMessage("tokens-set")
                    .replace("{amount}", String.valueOf(amount));
                target.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("prefix") + targetMsg));
            }));
    }

    private void showVersion(CommandSender sender) {
        String mode = plugin.getSpigotConfigManager().isStandalone() ? "Standalone" : "Proxy";
        sender.sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        sender.sendMessage(miniMessage.deserialize("<gray>Version: <white>" + plugin.getDescription().getVersion()));
        sender.sendMessage(miniMessage.deserialize("<gray>Author: <white>RexSystems"));
        sender.sendMessage(miniMessage.deserialize("<gray>Website: <aqua>https://rexsystems.me"));
        sender.sendMessage(miniMessage.deserialize("<gray>Platform: <white>Spigot <dark_gray>(<yellow>" + mode + "<dark_gray>)"));
        sender.sendMessage(miniMessage.deserialize("<gray>License: <white>AGPL-3.0"));
        sender.sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        sender.sendMessage(miniMessage.deserialize("<yellow>/rtx balance</yellow> <gray>- Check your token balance"));
        sender.sendMessage(miniMessage.deserialize("<yellow>/rtx shop</yellow> <gray>- Open the token shop"));
        sender.sendMessage(miniMessage.deserialize("<yellow>/rtx version</yellow> <gray>- Plugin information"));

        if (!(sender instanceof Player) || sender.hasPermission("rextokenx.top")) {
            sender.sendMessage(miniMessage.deserialize("<yellow>/rtx top [page]</yellow> <gray>- Show the token leaderboard"));
        }

        if (!(sender instanceof Player) || sender.hasPermission("rextokenx.admin")) {
            sender.sendMessage(miniMessage.deserialize("<red><bold>Admin Commands:"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/rtx give <player> <amount></yellow> <gray>- Give tokens"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/rtx take <player> <amount></yellow> <gray>- Take tokens"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/rtx set <player> <amount></yellow> <gray>- Set tokens"));
            sender.sendMessage(miniMessage.deserialize("<yellow>/rtx reload</yellow> <gray>- Reload configuration"));
        }

        sender.sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
    }

    private void reloadPlugin(CommandSender sender) {
        if (sender instanceof Player && !sender.hasPermission("rextokenx.admin.reload") && !sender.hasPermission("rextokenx.admin")) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        try {
            plugin.getSpigotConfigManager().loadConfig();
            if (plugin.getStandaloneShopDataManager() != null) {
                plugin.getStandaloneShopDataManager().loadShopData();
                plugin.getShopManager().setShopData(plugin.getStandaloneShopDataManager().getShopData());
            }
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<green>Configuration reloaded successfully!"));
        } catch (Exception e) {
            plugin.getLogger().severe("[RexTokenX] Failed to reload configuration: " + e.getMessage());
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Failed to reload configuration! Check console."));
        }
    }

    private void showTop(CommandSender sender, String[] args) {
        // Console always has permission; players need rextokenx.top
        if (sender instanceof Player && !sender.hasPermission("rextokenx.top")) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        // In proxy mode there is no local database; the leaderboard lives on the proxy.
        if (!plugin.isStandaloneMode() || plugin.getSpigotDatabaseManager() == null) {
            sender.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix")
                    + "<red>Top is only available in standalone mode. Run /rtx top from the proxy."));
            return;
        }

        int requestedPage = 1;
        if (args.length >= 2) {
            try {
                requestedPage = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                sender.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Invalid page number!"));
                return;
            }
        }
        if (requestedPage < 1) requestedPage = 1;

        int pageSize = plugin.getSpigotConfigManager().getTopPageSize();
        final int page = requestedPage;

        plugin.getSpigotDatabaseManager().countPlayers().thenAccept(total -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (total <= 0) {
                sender.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("prefix")
                        + plugin.getSpigotConfigManager().getMessage("top-empty")));
                return;
            }

            int totalPages = (int) Math.ceil((double) total / pageSize);
            if (page > totalPages) {
                String msg = plugin.getSpigotConfigManager().getMessage("top-invalid-page")
                    .replace("{pages}", String.valueOf(totalPages));
                sender.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("prefix") + msg));
                return;
            }

            int offset = (page - 1) * pageSize;

            plugin.getSpigotDatabaseManager().getTopTokens(pageSize, offset)
                .thenAccept(entries -> Bukkit.getScheduler().runTask(plugin, () -> {
                    String header = plugin.getSpigotConfigManager().getMessage("top-header")
                        .replace("{page}", String.valueOf(page))
                        .replace("{pages}", String.valueOf(totalPages));
                    sender.sendMessage(miniMessage.deserialize(header));

                    String entryFormat = plugin.getSpigotConfigManager().getMessage("top-entry");
                    int rank = offset;
                    for (TopEntry entry : entries) {
                        rank++;
                        String line = entryFormat
                            .replace("{rank}", String.valueOf(rank))
                            .replace("{player}", entry.username() != null ? entry.username() : "Unknown")
                            .replace("{tokens}", String.valueOf(entry.tokens()));
                        sender.sendMessage(miniMessage.deserialize(line));
                    }

                    String footer = plugin.getSpigotConfigManager().getMessage("top-footer")
                        .replace("{page}", String.valueOf(page))
                        .replace("{pages}", String.valueOf(totalPages));
                    sender.sendMessage(miniMessage.deserialize(footer));
                }));
        }));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> suggestions = new ArrayList<>();

        if (args.length <= 1) {
            suggestions.add("balance");
            suggestions.add("shop");
            suggestions.add("help");
            suggestions.add("version");

            if (!(sender instanceof Player) || sender.hasPermission("rextokenx.top")) {
                suggestions.add("top");
            }

            if (!(sender instanceof Player) || sender.hasPermission("rextokenx.admin")) {
                suggestions.add("give");
                suggestions.add("take");
                suggestions.add("set");
                suggestions.add("reload");
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") ||
                                         args[0].equalsIgnoreCase("take") ||
                                         args[0].equalsIgnoreCase("set"))) {
            Bukkit.getOnlinePlayers().forEach(p -> suggestions.add(p.getName()));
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
