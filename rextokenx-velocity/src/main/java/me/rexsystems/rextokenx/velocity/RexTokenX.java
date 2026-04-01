package me.rexsystems.rextokenx.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import org.bstats.velocity.Metrics;
import org.slf4j.Logger;
import me.rexsystems.rextokenx.velocity.command.TokenCommand;
import me.rexsystems.rextokenx.velocity.config.ConfigManager;
import me.rexsystems.rextokenx.velocity.database.DatabaseManager;
import me.rexsystems.rextokenx.velocity.manager.ShopDataManager;
import me.rexsystems.rextokenx.velocity.manager.TokenManager;
import me.rexsystems.rextokenx.velocity.messaging.PluginMessageHandler;

import java.nio.file.Path;

@Plugin(
    id = "rextokenx",
    name = "RexTokenX",
    version = "1.0.0",
    description = "High-performance token system for Minecraft networks",
    url = "https://rexsystems.me",
    authors = {"RexSystems"}
)
public class RexTokenX {
    private static final int BSTATS_PLUGIN_ID = 30458;
    
    private static RexTokenX instance;
    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;
    private final Metrics.Factory metricsFactory;
    
    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private TokenManager tokenManager;
    private PluginMessageHandler messageHandler;
    private ShopDataManager shopDataManager;

    @Inject
    public RexTokenX(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory, Metrics.Factory metricsFactory) {
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
        this.metricsFactory = metricsFactory;
        instance = this;
    }

    @Subscribe
    public void onProxyInitialization(ProxyInitializeEvent event) {
        logger.info("Starting RexTokenX by RexSystems...");
        
        // bStats
        metricsFactory.make(this, BSTATS_PLUGIN_ID);
        
        // Load configuration
        configManager = new ConfigManager(this);
        configManager.loadConfig();
        
        // Initialize database
        databaseManager = new DatabaseManager(this);
        if (!databaseManager.initialize()) {
            logger.error("Failed to initialize database! Plugin will not work properly.");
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

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        if (databaseManager != null) {
            databaseManager.shutdown();
        }
        logger.info("RexTokenX has been disabled!");
    }

    private void registerCommands() {
        // Register main command with default aliases
        server.getCommandManager().register("rtx", new TokenCommand(this), "tokens", "token");
        
        // Register custom aliases from config
        TokenCommand tokenCommand = new TokenCommand(this);
        for (String alias : configManager.getCommandAliases()) {
            server.getCommandManager().register(alias, tokenCommand);
            logger.info("Registered command alias: /" + alias);
        }
    }

    public static RexTokenX getInstance() {
        return instance;
    }

    public ProxyServer getServer() {
        return server;
    }

    public Logger getLogger() {
        return logger;
    }

    public Path getDataDirectory() {
        return dataDirectory;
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
}
