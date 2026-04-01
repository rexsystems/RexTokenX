package me.rexsystems.rextokenx.spigot.manager;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import me.rexsystems.rextokenx.common.Constants;
import me.rexsystems.rextokenx.common.ShopData;
import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;

import java.util.*;

public class ShopManager implements Listener {
    private final RexTokenXSpigot plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private ShopData shopData;
    private final Map<UUID, String> currentPage = new HashMap<>();
    private final Map<UUID, Long> pendingShopOpen = new HashMap<>();
    private boolean standaloneMode = false;

    public ShopManager(RexTokenXSpigot plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public void setStandaloneMode(boolean standaloneMode) {
        this.standaloneMode = standaloneMode;
    }

    public void requestShopData(Player player) {
        if (standaloneMode) {
            // In standalone mode, just open the shop directly with local data
            requestTokens(player);
            Bukkit.getScheduler().runTaskLater(plugin, () -> openShop(player), 2L);
            return;
        }
        
        // Proxy mode: request tokens and shop data from proxy
        requestTokens(player);
        
        pendingShopOpen.put(player.getUniqueId(), System.currentTimeMillis());
        
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF("RequestShopData");
        out.writeUTF(plugin.getSpigotConfigManager().getSecurityToken());
        player.sendPluginMessage(plugin, Constants.CHANNEL, out.toByteArray());
        
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (pendingShopOpen.containsKey(player.getUniqueId())) {
                openShop(player);
                pendingShopOpen.remove(player.getUniqueId());
            }
        }, 10L);
    }

    public void openShop(Player player) {
        openShop(player, getFirstPageId());
    }

    public void openShop(Player player, String pageId) {
        if (shopData == null) {
            player.sendMessage(miniMessage.deserialize("<red>Shop is not available right now. Please try again."));
            return;
        }

        ShopData.PageData page = shopData.getPages().get(pageId);
        if (page == null) {
            player.sendMessage(miniMessage.deserialize("<red>Invalid shop page!"));
            return;
        }

        currentPage.put(player.getUniqueId(), pageId);
        
        String title = page.getTitle() != null ? page.getTitle() : shopData.getTitle();
        Inventory inv = Bukkit.createInventory(null, shopData.getSize(), 
            miniMessage.deserialize(title));

        // Get current server name
        String serverName = plugin.getServer().getName();

        // Add shop items (only if allowed on this server)
        for (Map.Entry<String, ShopData.ItemData> entry : page.getItems().entrySet()) {
            ShopData.ItemData item = entry.getValue();
            
            // Check if item is allowed on this server
            if (isItemAllowedOnServer(item, serverName)) {
                ItemStack stack = createShopItem(item, player);
                inv.setItem(item.getSlot(), stack);
            }
        }

        // Add navigation items
        addNavigationItems(inv, player, pageId);

        player.openInventory(inv);
    }
    
    private boolean isItemAllowedOnServer(ShopData.ItemData item, String serverName) {
        // If no allowed-servers list, item is available on all servers
        if (item.getAllowedServers() == null || item.getAllowedServers().isEmpty()) {
            return true;
        }
        
        // Check if current server is in the allowed list
        return item.getAllowedServers().contains(serverName);
    }

    private ItemStack createShopItem(ShopData.ItemData item, Player player) {
        Material material;
        try {
            material = Material.valueOf(item.getMaterial());
        } catch (IllegalArgumentException e) {
            material = Material.STONE;
        }

        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();

        if (meta != null) {
            // Replace {cost} placeholder in name and add <!italic> to prevent default italic
            String name = item.getName();
            if (item.getCost() > 0) {
                name = name.replace("{cost}", String.valueOf(item.getCost()));
            } else {
                // Remove lines with {cost} for decorative items
                name = name.replace("{cost}", "");
            }
            if (!name.contains("<!italic>")) {
                name = "<!italic>" + name;
            }
            meta.displayName(miniMessage.deserialize(name));

            List<Component> lore = new ArrayList<>();
            if (item.getLore() != null) {
                for (String line : item.getLore()) {
                    // Replace {cost} placeholder in lore and add <!italic>
                    String replaced = line;
                    if (item.getCost() > 0) {
                        replaced = replaced.replace("{cost}", String.valueOf(item.getCost()));
                    } else {
                        // Skip lines with {cost} for decorative items
                        if (line.contains("{cost}")) {
                            continue;
                        }
                    }
                    if (!replaced.contains("<!italic>")) {
                        replaced = "<!italic>" + replaced;
                    }
                    lore.add(miniMessage.deserialize(replaced));
                }
            }

            meta.lore(lore);
            stack.setItemMeta(meta);
        }

        return stack;
    }

    private void addNavigationItems(Inventory inv, Player player, String currentPageId) {
        ShopData.NavigationData nav = shopData.getNavigation();
        if (nav == null) return;

        long balance = plugin.getTokenCacheManager().getTokens(player.getUniqueId());

        // Info item
        if (nav.getInfo() != null && nav.getInfo().isEnabled()) {
            ItemStack info = createNavItem(nav.getInfo(), balance);
            inv.setItem(nav.getInfo().getSlot(), info);
        }

        // Close item
        if (nav.getClose() != null && nav.getClose().isEnabled()) {
            ItemStack close = createNavItem(nav.getClose(), balance);
            inv.setItem(nav.getClose().getSlot(), close);
        }

        // Previous/Next page items
        List<String> pageIds = new ArrayList<>(shopData.getPages().keySet());
        int currentIndex = pageIds.indexOf(currentPageId);

        if (currentIndex > 0 && nav.getPreviousPage() != null && nav.getPreviousPage().isEnabled()) {
            ItemStack prev = createNavItem(nav.getPreviousPage(), balance);
            inv.setItem(nav.getPreviousPage().getSlot(), prev);
        }

        if (currentIndex < pageIds.size() - 1 && nav.getNextPage() != null && nav.getNextPage().isEnabled()) {
            ItemStack next = createNavItem(nav.getNextPage(), balance);
            inv.setItem(nav.getNextPage().getSlot(), next);
        }
    }

    private ItemStack createNavItem(ShopData.NavigationData.NavItem navItem, long balance) {
        Material material;
        try {
            material = Material.valueOf(navItem.getMaterial());
        } catch (IllegalArgumentException e) {
            material = Material.BARRIER;
        }

        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();

        if (meta != null) {
            // Add <!italic> to prevent default italic
            String name = navItem.getName();
            if (!name.contains("<!italic>")) {
                name = "<!italic>" + name;
            }
            meta.displayName(miniMessage.deserialize(name));

            if (navItem.getLore() != null) {
                List<Component> lore = new ArrayList<>();
                for (String line : navItem.getLore()) {
                    String replaced = line.replace("{balance}", String.valueOf(balance));
                    if (!replaced.contains("<!italic>")) {
                        replaced = "<!italic>" + replaced;
                    }
                    lore.add(miniMessage.deserialize(replaced));
                }
                meta.lore(lore);
            }

            stack.setItemMeta(meta);
        }

        return stack;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (shopData == null) return;

        String pageId = currentPage.get(player.getUniqueId());
        if (pageId == null) return;

        ShopData.PageData page = shopData.getPages().get(pageId);
        if (page == null) return;

        String title = page.getTitle() != null ? page.getTitle() : shopData.getTitle();
        if (!event.getView().title().equals(miniMessage.deserialize(title))) return;

        event.setCancelled(true);

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;

        int slot = event.getSlot();

        // Check navigation clicks
        if (handleNavigationClick(player, slot, pageId)) {
            return;
        }

        // Check shop item clicks
        for (Map.Entry<String, ShopData.ItemData> entry : page.getItems().entrySet()) {
            ShopData.ItemData item = entry.getValue();
            if (item.getSlot() == slot) {
                handlePurchase(player, entry.getKey(), item);
                return;
            }
        }
    }

    private boolean handleNavigationClick(Player player, int slot, String currentPageId) {
        ShopData.NavigationData nav = shopData.getNavigation();
        if (nav == null) return false;

        // Close
        if (nav.getClose() != null && nav.getClose().getSlot() == slot) {
            player.closeInventory();
            return true;
        }

        // Previous page
        if (nav.getPreviousPage() != null && nav.getPreviousPage().getSlot() == slot) {
            List<String> pageIds = new ArrayList<>(shopData.getPages().keySet());
            int currentIndex = pageIds.indexOf(currentPageId);
            if (currentIndex > 0) {
                openShop(player, pageIds.get(currentIndex - 1));
            }
            return true;
        }

        // Next page
        if (nav.getNextPage() != null && nav.getNextPage().getSlot() == slot) {
            List<String> pageIds = new ArrayList<>(shopData.getPages().keySet());
            int currentIndex = pageIds.indexOf(currentPageId);
            if (currentIndex < pageIds.size() - 1) {
                openShop(player, pageIds.get(currentIndex + 1));
            }
            return true;
        }

        return false;
    }

    private void handlePurchase(Player player, String itemId, ShopData.ItemData item) {
        if (item.getCost() <= 0 || item.getCommands() == null || item.getCommands().isEmpty()) {
            plugin.getLogger().info("[RexTokenX] Player " + player.getName() + " clicked decorative item '" + itemId + "'");
            return;
        }

        long balance = plugin.getTokenCacheManager().getTokens(player.getUniqueId());

        if (balance < item.getCost()) {
            player.sendMessage(miniMessage.deserialize("<red>You need <yellow>" + item.getCost() +
                "</yellow> tokens! You have <yellow>" + balance + "</yellow>."));
            player.closeInventory();
            return;
        }

        player.closeInventory();

        if (standaloneMode) {
            // Standalone: process purchase locally via async DB
            plugin.getStandaloneTokenManager().removeTokens(player.getUniqueId(), player.getName(), item.getCost())
                .thenAccept(success -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (success) {
                        executePurchaseCommands(player, itemId);
                    } else {
                        player.sendMessage(miniMessage.deserialize("<red>Purchase failed! Insufficient tokens."));
                    }
                }));
        } else {
            // Proxy: register pending purchase for transaction verification,
            // then send purchase request to Velocity/BungeeCord
            if (plugin.getMessageListener() != null) {
                plugin.getMessageListener().registerPendingPurchase(player.getUniqueId());
            }
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF("PurchaseItem");
            out.writeUTF(plugin.getSpigotConfigManager().getSecurityToken());
            out.writeUTF(player.getUniqueId().toString());
            out.writeUTF(itemId);
            out.writeLong(item.getCost());
            player.sendPluginMessage(plugin, Constants.CHANNEL, out.toByteArray());
        }
    }

    public void executePurchaseCommands(Player player, String itemId) {
        if (shopData == null) return;

        for (ShopData.PageData page : shopData.getPages().values()) {
            ShopData.ItemData item = page.getItems().get(itemId);
            if (item != null) {
                plugin.getLogger().info("[RexTokenX] Executing purchase commands for " + player.getName() + " - Item: " + itemId);
                
                for (String cmd : item.getCommands()) {
                    String command = cmd.replace("{player}", player.getName());
                    plugin.getLogger().info("[RexTokenX] Executing command: " + command);
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
                }

                plugin.getLogger().info("[RexTokenX] Successfully completed purchase for " + player.getName() + " - Item: " + itemId + " Cost: " + item.getCost());
                
                player.sendMessage(miniMessage.deserialize("<green>Successfully purchased <yellow>" + 
                    item.getName() + "</yellow> for <yellow>" + item.getCost() + "</yellow> tokens!"));
                
                // Invalidate cache to force refresh
                plugin.getTokenCacheManager().invalidate(player.getUniqueId());
                requestTokens(player);
                return;
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        currentPage.remove(event.getPlayer().getUniqueId());
        pendingShopOpen.remove(event.getPlayer().getUniqueId());
        plugin.getTokenCacheManager().invalidate(event.getPlayer().getUniqueId());
        if (plugin.getMessageListener() != null) {
            plugin.getMessageListener().cleanupPlayer(event.getPlayer().getUniqueId());
        }
    }

    private void requestTokens(Player player) {
        if (standaloneMode) {
            // Load from local database async
            plugin.getStandaloneTokenManager().getTokens(player.getUniqueId())
                .thenAccept(tokens -> plugin.getTokenCacheManager().updateTokens(player.getUniqueId(), tokens));
            return;
        }
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF(Constants.ACTION_GET_TOKENS);
        out.writeUTF(plugin.getSpigotConfigManager().getSecurityToken());
        out.writeUTF(player.getUniqueId().toString());
        player.sendPluginMessage(plugin, Constants.CHANNEL, out.toByteArray());
    }

    private String getFirstPageId() {
        if (shopData == null || shopData.getPages().isEmpty()) {
            return "ranks";
        }
        return shopData.getPages().keySet().iterator().next();
    }

    public void setShopData(ShopData shopData) {
        this.shopData = shopData;
        plugin.getLogger().info("[RexTokenX] Shop data updated" + (standaloneMode ? " (standalone)" : " from proxy"));
    }
}
