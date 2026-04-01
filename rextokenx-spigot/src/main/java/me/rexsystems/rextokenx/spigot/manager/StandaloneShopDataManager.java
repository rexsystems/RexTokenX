package me.rexsystems.rextokenx.spigot.manager;

import me.rexsystems.rextokenx.common.ShopData;
import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;

import java.util.*;

public class StandaloneShopDataManager {
    private final RexTokenXSpigot plugin;
    private ShopData shopData;

    public StandaloneShopDataManager(RexTokenXSpigot plugin) {
        this.plugin = plugin;
        loadShopData();
    }

    @SuppressWarnings("unchecked")
    public void loadShopData() {
        shopData = new ShopData();

        shopData.setTitle(plugin.getSpigotConfigManager().getShopTitle());
        shopData.setSize(plugin.getSpigotConfigManager().getShopSize());

        // Load navigation
        ShopData.NavigationData nav = new ShopData.NavigationData();
        Map<String, Object> navConfig = plugin.getSpigotConfigManager().getNavigationConfig();

        if (navConfig != null && !navConfig.isEmpty()) {
            nav.setPreviousPage(loadNavItem((Map<String, Object>) navConfig.get("previous-page")));
            nav.setNextPage(loadNavItem((Map<String, Object>) navConfig.get("next-page")));
            nav.setClose(loadNavItem((Map<String, Object>) navConfig.get("close")));
            nav.setInfo(loadNavItem((Map<String, Object>) navConfig.get("info")));
        }

        shopData.setNavigation(nav);

        // Load pages
        Map<String, ShopData.PageData> pages = new LinkedHashMap<>();
        Map<String, Object> pagesConfig = plugin.getSpigotConfigManager().getShopPages();

        if (pagesConfig != null) {
            for (Map.Entry<String, Object> entry : pagesConfig.entrySet()) {
                String pageId = entry.getKey();
                Map<String, Object> pageConfig = (Map<String, Object>) entry.getValue();

                ShopData.PageData page = new ShopData.PageData();
                page.setTitle((String) pageConfig.get("title"));

                Map<String, ShopData.ItemData> items = new LinkedHashMap<>();
                Map<String, Object> itemsConfig = (Map<String, Object>) pageConfig.get("items");

                if (itemsConfig != null) {
                    for (Map.Entry<String, Object> itemEntry : itemsConfig.entrySet()) {
                        String itemId = itemEntry.getKey();
                        Map<String, Object> itemConfig = (Map<String, Object>) itemEntry.getValue();

                        ShopData.ItemData item = new ShopData.ItemData();
                        item.setSlot(((Number) itemConfig.get("slot")).intValue());
                        item.setMaterial((String) itemConfig.get("material"));
                        item.setName((String) itemConfig.get("name"));
                        item.setLore((List<String>) itemConfig.get("lore"));

                        Object costObj = itemConfig.get("cost");
                        item.setCost(costObj != null ? ((Number) costObj).longValue() : 0);
                        item.setCommands((List<String>) itemConfig.get("commands"));
                        item.setAllowedServers((List<String>) itemConfig.get("allowed-servers"));

                        items.put(itemId, item);
                    }
                }

                page.setItems(items);
                pages.put(pageId, page);
            }
        }

        shopData.setPages(pages);
        plugin.getLogger().info("[RexTokenX] Shop data loaded locally (standalone mode)");
    }

    @SuppressWarnings("unchecked")
    private ShopData.NavigationData.NavItem loadNavItem(Map<String, Object> config) {
        if (config == null) return null;

        ShopData.NavigationData.NavItem item = new ShopData.NavigationData.NavItem();
        item.setEnabled((Boolean) config.getOrDefault("enabled", true));
        item.setSlot(((Number) config.get("slot")).intValue());
        item.setMaterial((String) config.get("material"));
        item.setName((String) config.get("name"));
        item.setLore((List<String>) config.get("lore"));

        return item;
    }

    public ShopData getShopData() {
        return shopData;
    }
}
