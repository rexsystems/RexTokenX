package me.rexsystems.rextokenx.spigot.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import me.rexsystems.rextokenx.spigot.RexTokenXSpigot;
import me.rexsystems.rextokenx.spigot.config.SpigotConfigManager;
import me.rexsystems.rextokenx.common.TopEntry;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class SpigotDatabaseManager {
    private final RexTokenXSpigot plugin;
    private HikariDataSource dataSource;

    public SpigotDatabaseManager(RexTokenXSpigot plugin) {
        this.plugin = plugin;
    }

    public boolean initialize() {
        SpigotConfigManager config = plugin.getSpigotConfigManager();
        String dbType = config.getDatabaseType();

        try {
            HikariConfig hikariConfig = new HikariConfig();

            if (dbType.equalsIgnoreCase("sqlite")) {
                File dbFile = new File(plugin.getDataFolder(), "tokens.db");
                hikariConfig.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
                hikariConfig.setDriverClassName("org.sqlite.JDBC");
                hikariConfig.setMaximumPoolSize(1);
            } else {
                String host = config.getDatabaseHost();
                int port = config.getDatabasePort();
                String database = config.getDatabaseName();
                String username = config.getDatabaseUsername();
                String password = config.getDatabasePassword();
                int poolSize = config.getDatabasePoolSize();

                String jdbcUrl = String.format("jdbc:mysql://%s:%d/%s?useSSL=false&autoReconnect=true",
                    host, port, database);
                hikariConfig.setJdbcUrl(jdbcUrl);
                hikariConfig.setUsername(username);
                hikariConfig.setPassword(password);
                hikariConfig.setDriverClassName("com.mysql.cj.jdbc.Driver");
                hikariConfig.setMaximumPoolSize(poolSize);
            }

            hikariConfig.setConnectionTestQuery("SELECT 1");
            hikariConfig.setPoolName("RexTokenX-Spigot-Pool");

            dataSource = new HikariDataSource(hikariConfig);

            createTables();

            plugin.getLogger().info("Database initialized successfully using " + dbType);
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to initialize database: " + e.getMessage());
            return false;
        }
    }

    private void createTables() throws SQLException {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            String createTable = "CREATE TABLE IF NOT EXISTS player_tokens (" +
                "uuid VARCHAR(36) PRIMARY KEY," +
                "username VARCHAR(16) NOT NULL," +
                "tokens BIGINT NOT NULL DEFAULT 0," +
                "last_updated BIGINT NOT NULL" +
                ")";

            stmt.executeUpdate(createTable);

            try {
                stmt.executeUpdate("CREATE INDEX IF NOT EXISTS idx_username ON player_tokens(username)");
            } catch (SQLException ignored) {
            }
        }
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public CompletableFuture<Long> getTokens(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                     "SELECT tokens FROM player_tokens WHERE uuid = ?")) {

                stmt.setString(1, uuid.toString());
                ResultSet rs = stmt.executeQuery();

                if (rs.next()) {
                    return rs.getLong("tokens");
                }
                return plugin.getSpigotConfigManager().getStartingTokens();
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to get tokens for " + uuid + ": " + e.getMessage());
                return 0L;
            }
        });
    }

    public CompletableFuture<Void> setTokens(UUID uuid, String username, long tokens) {
        return CompletableFuture.runAsync(() -> {
            long maxTokens = plugin.getSpigotConfigManager().getMaxTokens();
            final long finalTokens = Math.max(0, Math.min(tokens, maxTokens));

            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO player_tokens (uuid, username, tokens, last_updated) VALUES (?, ?, ?, ?) " +
                     "ON CONFLICT(uuid) DO UPDATE SET tokens = ?, username = ?, last_updated = ?")) {

                long timestamp = System.currentTimeMillis();
                stmt.setString(1, uuid.toString());
                stmt.setString(2, username);
                stmt.setLong(3, finalTokens);
                stmt.setLong(4, timestamp);
                stmt.setLong(5, finalTokens);
                stmt.setString(6, username);
                stmt.setLong(7, timestamp);

                stmt.executeUpdate();
            } catch (SQLException e) {
                // Try MySQL syntax
                try (Connection conn = getConnection();
                     PreparedStatement stmt = conn.prepareStatement(
                         "INSERT INTO player_tokens (uuid, username, tokens, last_updated) VALUES (?, ?, ?, ?) " +
                         "ON DUPLICATE KEY UPDATE tokens = ?, username = ?, last_updated = ?")) {

                    long timestamp = System.currentTimeMillis();
                    stmt.setString(1, uuid.toString());
                    stmt.setString(2, username);
                    stmt.setLong(3, finalTokens);
                    stmt.setLong(4, timestamp);
                    stmt.setLong(5, finalTokens);
                    stmt.setString(6, username);
                    stmt.setLong(7, timestamp);

                    stmt.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().severe("Failed to set tokens for " + uuid + ": " + ex.getMessage());
                }
            }
        });
    }

    public CompletableFuture<Boolean> addTokens(UUID uuid, String username, long amount) {
        return getTokens(uuid).thenCompose(current -> {
            long newAmount = current + amount;
            long maxTokens = plugin.getSpigotConfigManager().getMaxTokens();

            if (newAmount > maxTokens) {
                return CompletableFuture.completedFuture(false);
            }

            return setTokens(uuid, username, newAmount).thenApply(v -> true);
        });
    }

    public CompletableFuture<Boolean> removeTokens(UUID uuid, String username, long amount) {
        return getTokens(uuid).thenCompose(current -> {
            if (current < amount) {
                return CompletableFuture.completedFuture(false);
            }

            return setTokens(uuid, username, current - amount).thenApply(v -> true);
        });
    }

    public CompletableFuture<List<TopEntry>> getTopTokens(int limit, int offset) {
        return CompletableFuture.supplyAsync(() -> {
            List<TopEntry> entries = new ArrayList<>();
            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                     "SELECT username, tokens FROM player_tokens ORDER BY tokens DESC LIMIT ? OFFSET ?")) {

                stmt.setInt(1, Math.max(1, limit));
                stmt.setInt(2, Math.max(0, offset));
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    entries.add(new TopEntry(rs.getString("username"), rs.getLong("tokens")));
                }
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to get top tokens: " + e.getMessage());
            }
            return entries;
        });
    }

    public CompletableFuture<Integer> countPlayers() {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                     "SELECT COUNT(*) FROM player_tokens")) {
                ResultSet rs = stmt.executeQuery();
                if (rs.next()) {
                    return rs.getInt(1);
                }
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to count players: " + e.getMessage());
            }
            return 0;
        });
    }

    public void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            plugin.getLogger().info("Database connection closed");
        }
    }
}
