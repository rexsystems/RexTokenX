package me.rexsystems.rextokenx.bungee;

import org.bstats.bungeecord.Metrics;
import net.kyori.adventure.platform.bungeecord.BungeeAudiences;
import net.md_5.bungee.api.plugin.Plugin;
import me.rexsystems.rextokenx.bungee.command.TokenCommand;
import me.rexsystems.rextokenx.bungee.config.ConfigManager;
import me.rexsystems.rextokenx.bungee.database.DatabaseManager;
import me.rexsystems.rextokenx.bungee.manager.ShopDataManager;
import me.rexsystems.rextokenx.bungee.manager.TokenManager;
import me.rexsystems.rextokenx.bungee.messaging.PluginMessageHandler;

import java.io.File;
import java.nio.file.Path;
import java.util.logging.Logger;

public class RexTokenXBungee extends Plugin {
    private static final int BSTATS_PLUGIN_ID = 30457;
    
    private static RexTokenXBungee instance;
    private Logger logger;
    private BungeeAudiences adventure;
    
    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private TokenManager tokenManager;
    private PluginMessageHandler messageHandler;
    private ShopDataManager shopDataManager;

    @Override
    public void onEnable() {
        instance = this;
        this.logger = getLogger();
        this.adventure = BungeeAudiences.create(this);
        
        logger.info("Starting RexTokenX by RexSystems (BungeeCord)...");
        
        // bStats
        new Metrics(this, BSTATS_PLUGIN_ID);
        
        // Load configuration
        configManager = new ConfigManager(this);
        configManager.loadConfig();
        
        // Initialize database
        databaseManager = new DatabaseManager(this);
        if (!databaseManager.initialize()) {
            logger.severe("Failed to initialize database! Plugin will not work properly.");
            return;
        }
        
        // Initialize managers
        tokenManager = new TokenManager(this);
        shopDataManager = new ShopDataManager(this);
        messageHandler = new PluginMessageHandler(this);
        
        // Register commands
        registerCommands();
        
        logger.info("RexTokenX has been enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (this.adventure != null) {
            this.adventure.close();
            this.adventure = null;
        }
        if (databaseManager != null) {
            databaseManager.shutdown();
        }
        logger.info("RexTokenX has been disabled!");
    }

    private void registerCommands() {
        // Register main command
        getProxy().getPluginManager().registerCommand(this, new TokenCommand(this, "rtx", null, "tokens", "token"));
        
        // Register custom aliases from config
        for (String alias : configManager.getCommandAliases()) {
            getProxy().getPluginManager().registerCommand(this, new TokenCommand(this, alias, null));
            logger.info("Registered command alias: /" + alias);
        }
    }

    public static RexTokenXBungee getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public TokenManager getTokenManager() {
        return tokenManager;
    }

    public PluginMessageHandler getMessageHandler() {
        return messageHandler;
    }

    public ShopDataManager getShopDataManager() {
        return shopDataManager;
    }

    public BungeeAudiences adventure() {
        if (this.adventure == null) {
            throw new IllegalStateException("Cannot retrieve audience platform while plugin is disabled");
        }
        return this.adventure;
    }
    
    public Path getDataDirectory() {
        return getDataFolder().toPath();
    }
}
