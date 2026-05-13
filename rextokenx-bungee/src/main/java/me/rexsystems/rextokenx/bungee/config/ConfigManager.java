package me.rexsystems.rextokenx.bungee.config;

import org.yaml.snakeyaml.Yaml;
import me.rexsystems.rextokenx.bungee.RexTokenXBungee;
import me.rexsystems.rextokenx.common.config.ConfigMigrator;

import java.io.*;
import java.nio.file.Files;
import java.util.*;

public class ConfigManager {
    private final RexTokenXBungee plugin;
    private final Yaml yaml;
    private Map<String, Object> config;
    private Map<String, Object> shopConfig;

    public ConfigManager(RexTokenXBungee plugin) {
        this.plugin = plugin;
        this.yaml = new Yaml();
    }

    public void loadConfig() {
        loadMainConfig();
        loadShopConfig();
    }

    private void loadMainConfig() {
        File configFile = new File(plugin.getDataFolder(), "config.yml");
        
        if (!configFile.exists()) {
            saveResource("config.yml");
        }
        
        generateSecurityTokenIfDefault(configFile);
        migrateResource(configFile, "config.yml");

        try (InputStream input = new FileInputStream(configFile)) {
            config = yaml.load(input);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to load config.yml: " + e.getMessage());
            config = new HashMap<>();
        }
    }

    private void generateSecurityTokenIfDefault(File configFile) {
        try {
            String content = new String(Files.readAllBytes(configFile.toPath()));
            if (content.contains("CHANGE-ME-TO-A-RANDOM-SECRET")) {
                String newToken = UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString().substring(0, 8);
                content = content.replace("CHANGE-ME-TO-A-RANDOM-SECRET", newToken);
                Files.write(configFile.toPath(), content.getBytes());
                plugin.getLogger().info("[RexTokenX] Generated new random security token in config.yml!");
            }
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to check/generate security token in config: " + e.getMessage());
        }
    }

    private void loadShopConfig() {
        File shopFile = new File(plugin.getDataFolder(), "shop.yml");
        
        if (!shopFile.exists()) {
            saveResource("shop.yml");
        }
        
        // Note: shop.yml is user content (pages + items), not schema. Do NOT auto-migrate it,
        // otherwise removed items would be re-added from the bundled template on every restart.

        try (InputStream input = new FileInputStream(shopFile)) {
            shopConfig = yaml.load(input);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to load shop.yml: " + e.getMessage());
            shopConfig = new HashMap<>();
        }
    }

    private void migrateResource(File targetFile, String resourceName) {
        InputStream stream = plugin.getResourceAsStream(resourceName);
        if (stream == null) return;
        try {
            List<String> added = ConfigMigrator.migrate(targetFile, stream,
                msg -> plugin.getLogger().info("[RexTokenX] " + msg),
                msg -> plugin.getLogger().warning("[RexTokenX] " + msg));
            if (!added.isEmpty()) {
                plugin.getLogger().info("[RexTokenX] Added " + added.size()
                    + " missing key(s) to " + resourceName + ": " + String.join(", ", added));
            }
        } catch (Exception e) {
            plugin.getLogger().warning("[RexTokenX] Migration failed for " + resourceName
                + ": " + e.getMessage());
        }
    }

    private void saveResource(String resourceName) {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdir();
        }
        
        File outFile = new File(plugin.getDataFolder(), resourceName);
        
        try (InputStream in = plugin.getResourceAsStream(resourceName)) {
            if (in == null) {
                plugin.getLogger().severe("Resource " + resourceName + " not found in jar!");
                return;
            }
            Files.copy(in, outFile.toPath());
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save resource " + resourceName + ": " + e.getMessage());
        }
    }

    // Database config
    public String getDatabaseType() {
        return getConfigString("database.type", "sqlite");
    }

    public String getDatabaseHost() {
        return getConfigString("database.host", "localhost");
    }

    public int getDatabasePort() {
        return getConfigInt("database.port", 3306);
    }

    public String getDatabaseName() {
        return getConfigString("database.database", "rextokenx");
    }

    public String getDatabaseUsername() {
        return getConfigString("database.username", "root");
    }

    public String getDatabasePassword() {
        return getConfigString("database.password", "");
    }

    public int getDatabasePoolSize() {
        return getConfigInt("database.pool-size", 10);
    }

    // Security
    public String getSecurityToken() {
        return getConfigString("security-token", "CHANGE-ME-TO-A-RANDOM-SECRET");
    }

    // Token settings
    public long getStartingTokens() {
        return getConfigLong("tokens.starting-amount", 0);
    }

    public long getMaxTokens() {
        return getConfigLong("tokens.max-amount", 1000000000L);
    }

    public int getTopPageSize() {
        int size = getConfigInt("tokens.top-page-size", 10);
        return Math.max(1, Math.min(size, 50));
    }

    // Command aliases
    @SuppressWarnings("unchecked")
    public List<String> getCommandAliases() {
        Object aliases = getConfigValue("command-aliases");
        if (aliases instanceof List) {
            return (List<String>) aliases;
        }
        return Arrays.asList("tshop", "tokenshop");
    }

    // Messages
    public String getMessage(String key) {
        return getConfigString("messages." + key, key);
    }

    // Shop config
    public String getShopTitle() {
        return getShopString("gui.title", "<gold><bold>Token Shop");
    }

    public int getShopSize() {
        return getShopInt("gui.size", 54);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getShopPages() {
        Object pages = getShopValue("pages");
        if (pages instanceof Map) {
            return (Map<String, Object>) pages;
        }
        return new HashMap<>();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getNavigationConfig() {
        Object nav = getShopValue("gui.navigation");
        if (nav instanceof Map) {
            return (Map<String, Object>) nav;
        }
        return new HashMap<>();
    }

    // Helper methods
    private Object getConfigValue(String path) {
        return getValueFromPath(config, path);
    }

    private Object getShopValue(String path) {
        return getValueFromPath(shopConfig, path);
    }

    private Object getValueFromPath(Map<String, Object> map, String path) {
        String[] keys = path.split("\\.");
        Object current = map;
        
        for (String key : keys) {
            if (current instanceof Map) {
                current = ((Map<?, ?>) current).get(key);
            } else {
                return null;
            }
        }
        
        return current;
    }

    private String getConfigString(String path, String defaultValue) {
        Object value = getConfigValue(path);
        return value != null ? value.toString() : defaultValue;
    }

    private String getShopString(String path, String defaultValue) {
        Object value = getShopValue(path);
        return value != null ? value.toString() : defaultValue;
    }

    private int getConfigInt(String path, int defaultValue) {
        Object value = getConfigValue(path);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return defaultValue;
    }

    private int getShopInt(String path, int defaultValue) {
        Object value = getShopValue(path);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return defaultValue;
    }

    private long getConfigLong(String path, long defaultValue) {
        Object value = getConfigValue(path);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return defaultValue;
    }
}
