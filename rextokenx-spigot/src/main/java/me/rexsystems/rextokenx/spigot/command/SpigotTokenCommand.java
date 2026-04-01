package me.rexsystems.rextokenx.spigot.command;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;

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
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players!");
            return true;
        }

        String commandUsed = label.toLowerCase();

        // Check if command is a shop alias
        if (plugin.getSpigotConfigManager().getCommandAliases().contains(commandUsed)) {
            openShop(player);
            return true;
        }

        if (args.length == 0) {
            showBalance(player);
            return true;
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

    private void giveTokens(Player player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.give") && !player.hasPermission("rextokenx.admin")) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Usage: /rtx give <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                player.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("invalid-amount")));
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null || !target.isOnline()) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("player-not-found")));
            return;
        }

        plugin.getStandaloneTokenManager().addTokens(target.getUniqueId(), target.getName(), amount)
            .thenAccept(success -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (success) {
                    String adminMsg = plugin.getSpigotConfigManager().getMessage("admin-give")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{player}", target.getName());
                    player.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + adminMsg));

                    String targetMsg = plugin.getSpigotConfigManager().getMessage("tokens-added")
                        .replace("{amount}", String.valueOf(amount));
                    target.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + targetMsg));
                } else {
                    player.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Failed to give tokens!"));
                }
            }));
    }

    private void takeTokens(Player player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.take") && !player.hasPermission("rextokenx.admin")) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Usage: /rtx take <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount <= 0) {
                player.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("invalid-amount")));
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null || !target.isOnline()) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("player-not-found")));
            return;
        }

        plugin.getStandaloneTokenManager().removeTokens(target.getUniqueId(), target.getName(), amount)
            .thenAccept(success -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (success) {
                    String adminMsg = plugin.getSpigotConfigManager().getMessage("admin-take")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{player}", target.getName());
                    player.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + adminMsg));

                    String targetMsg = plugin.getSpigotConfigManager().getMessage("tokens-removed")
                        .replace("{amount}", String.valueOf(amount));
                    target.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("prefix") + targetMsg));
                } else {
                    player.sendMessage(miniMessage.deserialize(
                        plugin.getSpigotConfigManager().getMessage("insufficient-tokens")));
                }
            }));
    }

    private void setTokens(Player player, String[] args) {
        if (!player.hasPermission("rextokenx.admin.set") && !player.hasPermission("rextokenx.admin")) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        if (args.length < 3) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Usage: /rtx set <player> <amount>"));
            return;
        }

        String targetName = args[1];
        long amount;

        try {
            amount = Long.parseLong(args[2]);
            if (amount < 0) {
                player.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("invalid-amount")));
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("invalid-amount")));
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null || !target.isOnline()) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("player-not-found")));
            return;
        }

        plugin.getStandaloneTokenManager().setTokens(target.getUniqueId(), target.getName(), amount)
            .thenAccept(v -> Bukkit.getScheduler().runTask(plugin, () -> {
                String adminMsg = plugin.getSpigotConfigManager().getMessage("admin-set")
                    .replace("{amount}", String.valueOf(amount))
                    .replace("{player}", target.getName());
                player.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("prefix") + adminMsg));

                String targetMsg = plugin.getSpigotConfigManager().getMessage("tokens-set")
                    .replace("{amount}", String.valueOf(amount));
                target.sendMessage(miniMessage.deserialize(
                    plugin.getSpigotConfigManager().getMessage("prefix") + targetMsg));
            }));
    }

    private void showVersion(Player player) {
        String mode = plugin.getSpigotConfigManager().isStandalone() ? "Standalone" : "Proxy";
        player.sendMessage(miniMessage.deserialize("<gray><st>                    </st> <gold><bold>RexTokenX</bold></gold> <gray><st>                    </st>"));
        player.sendMessage(miniMessage.deserialize("<gray>Version: <white>" + plugin.getDescription().getVersion()));
        player.sendMessage(miniMessage.deserialize("<gray>Author: <white>RexSystems"));
        player.sendMessage(miniMessage.deserialize("<gray>Website: <aqua>https://rexsystems.me"));
        player.sendMessage(miniMessage.deserialize("<gray>Platform: <white>Spigot <dark_gray>(<yellow>" + mode + "<dark_gray>)"));
        player.sendMessage(miniMessage.deserialize("<gray>License: <white>AGPL-3.0"));
        player.sendMessage(miniMessage.deserialize("<gray><st>                                                      </st>"));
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

    private void reloadPlugin(Player player) {
        if (!player.hasPermission("rextokenx.admin.reload") && !player.hasPermission("rextokenx.admin")) {
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("no-permission")));
            return;
        }

        try {
            plugin.getSpigotConfigManager().loadConfig();
            if (plugin.getStandaloneShopDataManager() != null) {
                plugin.getStandaloneShopDataManager().loadShopData();
                plugin.getShopManager().setShopData(plugin.getStandaloneShopDataManager().getShopData());
            }
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<green>Configuration reloaded successfully!"));
        } catch (Exception e) {
            plugin.getLogger().severe("[RexTokenX] Failed to reload configuration: " + e.getMessage());
            player.sendMessage(miniMessage.deserialize(
                plugin.getSpigotConfigManager().getMessage("prefix") + "<red>Failed to reload configuration! Check console."));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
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
