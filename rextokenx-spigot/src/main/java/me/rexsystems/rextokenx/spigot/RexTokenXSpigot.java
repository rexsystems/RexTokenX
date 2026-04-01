package me.rexsystems.rextokenx.spigot;

import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import me.rexsystems.rextokenx.common.Constants;
import me.rexsystems.rextokenx.spigot.command.SpigotTokenCommand;
import me.rexsystems.rextokenx.spigot.config.SpigotConfigManager;
import me.rexsystems.rextokenx.spigot.database.SpigotDatabaseManager;
import me.rexsystems.rextokenx.spigot.expansion.TokensPlaceholderExpansion;
import me.rexsystems.rextokenx.spigot.listener.PlayerJoinListener;
import me.rexsystems.rextokenx.spigot.listener.RexPluginMessageListener;
import me.rexsystems.rextokenx.spigot.manager.ShopManager;
import me.rexsystems.rextokenx.spigot.manager.StandaloneShopDataManager;
import me.rexsystems.rextokenx.spigot.manager.StandaloneTokenManager;
import me.rexsystems.rextokenx.spigot.manager.TokenCacheManager;

public class RexTokenXSpigot extends JavaPlugin {
    private static final int BSTATS_PLUGIN_ID = 30456;
    
    private static RexTokenXSpigot instance;
    private SpigotConfigManager spigotConfigManager;
    private ShopManager shopManager;
    private TokenCacheManager tokenCacheManager;
    private RexPluginMessageListener messageListener;
    
    // Standalone mode only
    private SpigotDatabaseManager spigotDatabaseManager;
    private StandaloneTokenManager standaloneTokenManager;
    private StandaloneShopDataManager standaloneShopDataManager;
    
    private boolean standaloneMode;

    @Override
    public void onEnable() {
        instance = this;

        getLogger().info("Starting RexTokenX-Spigot by RexSystems...");
        
        // Load config
        spigotConfigManager = new SpigotConfigManager(this);
        spigotConfigManager.loadConfig();
        
        standaloneMode = spigotConfigManager.isStandalone();
        
        // Initialize cache (used in both modes)
        tokenCacheManager = new TokenCacheManager();
        
        if (standaloneMode) {
            initStandaloneMode();
        } else {
            initProxyMode();
        }

        // Register PlaceholderAPI expansion
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new TokensPlaceholderExpansion(this).register();
            getLogger().info("PlaceholderAPI expansion registered!");
        }
        
        // bStats
        new Metrics(this, BSTATS_PLUGIN_ID);

        getLogger().info("RexTokenX-Spigot has been enabled! Mode: " + (standaloneMode ? "STANDALONE" : "PROXY"));
    }

    private void initStandaloneMode() {
        getLogger().info("Initializing in STANDALONE mode...");
        
        // Initialize database
        spigotDatabaseManager = new SpigotDatabaseManager(this);
        if (!spigotDatabaseManager.initialize()) {
            getLogger().severe("Failed to initialize database! Plugin will not work properly.");
            return;
        }
        
        // Initialize token manager
        standaloneTokenManager = new StandaloneTokenManager(this);
        
        // Initialize shop data manager (load from local config)
        standaloneShopDataManager = new StandaloneShopDataManager(this);
        
        // Initialize shop manager and feed it local shop data
        shopManager = new ShopManager(this);
        shopManager.setShopData(standaloneShopDataManager.getShopData());
        
        // Override shop manager purchase to use local database
        shopManager.setStandaloneMode(true);
        
        // Register commands
        SpigotTokenCommand cmd = new SpigotTokenCommand(this);
        getCommand("rtx").setExecutor(cmd);
        getCommand("rtx").setTabCompleter(cmd);
        
        // Register player join listener for cache population
        getServer().getPluginManager().registerEvents(new PlayerJoinListener(this), this);
    }

    private void initProxyMode() {
        getLogger().info("Initializing in PROXY mode...");
        
        // Initialize shop manager
        shopManager = new ShopManager(this);
        messageListener = new RexPluginMessageListener(this);

        // Register plugin channels
        getServer().getMessenger().registerOutgoingPluginChannel(this, Constants.CHANNEL);
        getServer().getMessenger().registerIncomingPluginChannel(this, Constants.CHANNEL, messageListener);

        // Register join listener
        getServer().getPluginManager().registerEvents(new PlayerJoinListener(this), this);
    }

    @Override
    public void onDisable() {
        if (!standaloneMode) {
            getServer().getMessenger().unregisterOutgoingPluginChannel(this);
            getServer().getMessenger().unregisterIncomingPluginChannel(this);
        }
        
        if (spigotDatabaseManager != null) {
            spigotDatabaseManager.shutdown();
        }

        getLogger().info("RexTokenX-Spigot has been disabled!");
    }

    public boolean isStandaloneMode() {
        return standaloneMode;
    }

    public static RexTokenXSpigot getInstance() {
        return instance;
    }
    
    public SpigotConfigManager getSpigotConfigManager() {
        return spigotConfigManager;
    }

    public ShopManager getShopManager() {
        return shopManager;
    }

    public TokenCacheManager getTokenCacheManager() {
        return tokenCacheManager;
    }
    
    public SpigotDatabaseManager getSpigotDatabaseManager() {
        return spigotDatabaseManager;
    }
    
    public StandaloneTokenManager getStandaloneTokenManager() {
        return standaloneTokenManager;
    }
    
    public StandaloneShopDataManager getStandaloneShopDataManager() {
        return standaloneShopDataManager;
    }
    
    public RexPluginMessageListener getMessageListener() {
        return messageListener;
    }
}
