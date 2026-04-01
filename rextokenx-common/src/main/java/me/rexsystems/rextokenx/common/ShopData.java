package me.rexsystems.rextokenx.common;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.*;

/**
 * ShopData uses manual DataInput/DataOutput serialization instead of Java's
 * native ObjectInputStream to prevent Remote Code Execution (RCE) attacks
 * via crafted deserialization gadget chains.
 */
public class ShopData {
    private String title;
    private int size;
    private Map<String, PageData> pages;
    private NavigationData navigation;

    // ─── Manual Serialization ────────────────────────────────────────

    public void write(DataOutput out) throws IOException {
        out.writeUTF(title != null ? title : "");
        out.writeInt(size);

        // Pages
        out.writeInt(pages != null ? pages.size() : 0);
        if (pages != null) {
            for (Map.Entry<String, PageData> entry : pages.entrySet()) {
                out.writeUTF(entry.getKey());
                entry.getValue().write(out);
            }
        }

        // Navigation
        out.writeBoolean(navigation != null);
        if (navigation != null) {
            navigation.write(out);
        }
    }

    public static ShopData read(DataInput in) throws IOException {
        ShopData data = new ShopData();
        data.title = in.readUTF();
        data.size = in.readInt();

        int pageCount = in.readInt();
        if (pageCount < 0 || pageCount > 100) {
            throw new IOException("Invalid page count: " + pageCount);
        }
        data.pages = new LinkedHashMap<>();
        for (int i = 0; i < pageCount; i++) {
            String key = in.readUTF();
            data.pages.put(key, PageData.read(in));
        }

        boolean hasNav = in.readBoolean();
        if (hasNav) {
            data.navigation = NavigationData.read(in);
        }

        return data;
    }

    // ─── Inner Classes ───────────────────────────────────────────────

    public static class PageData {
        private String title;
        private Map<String, ItemData> items;

        public void write(DataOutput out) throws IOException {
            out.writeUTF(title != null ? title : "");
            out.writeInt(items != null ? items.size() : 0);
            if (items != null) {
                for (Map.Entry<String, ItemData> entry : items.entrySet()) {
                    out.writeUTF(entry.getKey());
                    entry.getValue().write(out);
                }
            }
        }

        public static PageData read(DataInput in) throws IOException {
            PageData page = new PageData();
            page.title = in.readUTF();
            int itemCount = in.readInt();
            if (itemCount < 0 || itemCount > 500) {
                throw new IOException("Invalid item count: " + itemCount);
            }
            page.items = new LinkedHashMap<>();
            for (int i = 0; i < itemCount; i++) {
                String key = in.readUTF();
                page.items.put(key, ItemData.read(in));
            }
            return page;
        }

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public Map<String, ItemData> getItems() { return items; }
        public void setItems(Map<String, ItemData> items) { this.items = items; }
    }

    public static class ItemData {
        private int slot;
        private String material;
        private String name;
        private List<String> lore;
        private long cost;
        private List<String> commands;
        private List<String> allowedServers;

        public void write(DataOutput out) throws IOException {
            out.writeInt(slot);
            out.writeUTF(material != null ? material : "STONE");
            out.writeUTF(name != null ? name : "");
            writeStringList(out, lore);
            out.writeLong(cost);
            writeStringList(out, commands);
            writeStringList(out, allowedServers);
        }

        public static ItemData read(DataInput in) throws IOException {
            ItemData item = new ItemData();
            item.slot = in.readInt();
            item.material = in.readUTF();
            item.name = in.readUTF();
            item.lore = readStringList(in);
            item.cost = in.readLong();
            item.commands = readStringList(in);
            item.allowedServers = readStringList(in);
            return item;
        }

        public int getSlot() { return slot; }
        public void setSlot(int slot) { this.slot = slot; }
        public String getMaterial() { return material; }
        public void setMaterial(String material) { this.material = material; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public List<String> getLore() { return lore; }
        public void setLore(List<String> lore) { this.lore = lore; }
        public long getCost() { return cost; }
        public void setCost(long cost) { this.cost = cost; }
        public List<String> getCommands() { return commands; }
        public void setCommands(List<String> commands) { this.commands = commands; }
        public List<String> getAllowedServers() { return allowedServers; }
        public void setAllowedServers(List<String> allowedServers) { this.allowedServers = allowedServers; }
    }

    public static class NavigationData {
        private NavItem previousPage;
        private NavItem nextPage;
        private NavItem close;
        private NavItem info;

        public void write(DataOutput out) throws IOException {
            writeNavItem(out, previousPage);
            writeNavItem(out, nextPage);
            writeNavItem(out, close);
            writeNavItem(out, info);
        }

        public static NavigationData read(DataInput in) throws IOException {
            NavigationData nav = new NavigationData();
            nav.previousPage = readNavItem(in);
            nav.nextPage = readNavItem(in);
            nav.close = readNavItem(in);
            nav.info = readNavItem(in);
            return nav;
        }

        private static void writeNavItem(DataOutput out, NavItem item) throws IOException {
            out.writeBoolean(item != null);
            if (item != null) {
                item.write(out);
            }
        }

        private static NavItem readNavItem(DataInput in) throws IOException {
            if (in.readBoolean()) {
                return NavItem.read(in);
            }
            return null;
        }

        public static class NavItem {
            private boolean enabled;
            private int slot;
            private String material;
            private String name;
            private List<String> lore;

            public void write(DataOutput out) throws IOException {
                out.writeBoolean(enabled);
                out.writeInt(slot);
                out.writeUTF(material != null ? material : "BARRIER");
                out.writeUTF(name != null ? name : "");
                writeStringList(out, lore);
            }

            public static NavItem read(DataInput in) throws IOException {
                NavItem item = new NavItem();
                item.enabled = in.readBoolean();
                item.slot = in.readInt();
                item.material = in.readUTF();
                item.name = in.readUTF();
                item.lore = readStringList(in);
                return item;
            }

            public boolean isEnabled() { return enabled; }
            public void setEnabled(boolean enabled) { this.enabled = enabled; }
            public int getSlot() { return slot; }
            public void setSlot(int slot) { this.slot = slot; }
            public String getMaterial() { return material; }
            public void setMaterial(String material) { this.material = material; }
            public String getName() { return name; }
            public void setName(String name) { this.name = name; }
            public List<String> getLore() { return lore; }
            public void setLore(List<String> lore) { this.lore = lore; }
        }

        public NavItem getPreviousPage() { return previousPage; }
        public void setPreviousPage(NavItem previousPage) { this.previousPage = previousPage; }
        public NavItem getNextPage() { return nextPage; }
        public void setNextPage(NavItem nextPage) { this.nextPage = nextPage; }
        public NavItem getClose() { return close; }
        public void setClose(NavItem close) { this.close = close; }
        public NavItem getInfo() { return info; }
        public void setInfo(NavItem info) { this.info = info; }
    }

    // ─── Utility Methods ─────────────────────────────────────────────

    private static void writeStringList(DataOutput out, List<String> list) throws IOException {
        out.writeInt(list != null ? list.size() : 0);
        if (list != null) {
            for (String s : list) {
                out.writeUTF(s != null ? s : "");
            }
        }
    }

    private static List<String> readStringList(DataInput in) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > 1000) {
            throw new IOException("Invalid list size: " + count);
        }
        List<String> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(in.readUTF());
        }
        return list;
    }

    // ─── Getters & Setters ───────────────────────────────────────────

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }
    public Map<String, PageData> getPages() { return pages; }
    public void setPages(Map<String, PageData> pages) { this.pages = pages; }
    public NavigationData getNavigation() { return navigation; }
    public void setNavigation(NavigationData navigation) { this.navigation = navigation; }
}
