package com.factory.stats;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * SQLite-backed storage for zone production statistics.
 * Tracks totals per zone+product (not per player).
 */
public class StatsDatabase {

    private Connection connection;
    private final File dbFile;
    private final Logger logger;
    private final JavaPlugin plugin;

    public StatsDatabase(JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.dbFile = new File(plugin.getDataFolder(), "data/stats.db");
    }

    public void init() {
        try {
            dbFile.getParentFile().mkdirs();
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
            createTable();
            logger.info("Stats database connected.");
        } catch (Exception e) {
            logger.severe("Failed to connect to stats database: " + e.getMessage());
        }
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException e) {
            logger.warning("Error closing stats database: " + e.getMessage());
        }
    }

    private void createTable() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS zone_stats (
                    zone_id    TEXT    NOT NULL,
                    product_id TEXT    NOT NULL,
                    started    INTEGER NOT NULL DEFAULT 0,
                    collected  INTEGER NOT NULL DEFAULT 0,
                    cancelled  INTEGER NOT NULL DEFAULT 0,
                    revenue    REAL    NOT NULL DEFAULT 0,
                    PRIMARY KEY (zone_id, product_id)
                )
            """);
            try { stmt.execute("ALTER TABLE zone_stats ADD COLUMN revenue REAL NOT NULL DEFAULT 0"); }
            catch (SQLException ignored) {}
        }
        // Отдельная таблица для revenue по нациям
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS nation_revenue (
                    nation_name TEXT NOT NULL,
                    revenue     REAL NOT NULL DEFAULT 0,
                    PRIMARY KEY (nation_name)
                )
            """);
        }
    }

    // -------------------------------------------------------------------------
    // Write (async)
    // -------------------------------------------------------------------------

    public void recordStart(String zoneId, String productId) {
        runAsync(() -> update(zoneId, productId, "started"));
    }

    public void recordCollect(String zoneId, String productId) {
        runAsync(() -> update(zoneId, productId, "collected"));
    }

    public void recordRevenue(String zoneId, String productId, double cost) {
        runAsync(() -> {
            try {
                ensureRow(zoneId, productId);
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE zone_stats SET revenue = revenue + ? WHERE zone_id = ? AND product_id = ?")) {
                    ps.setDouble(1, cost);
                    ps.setString(2, zoneId);
                    ps.setString(3, productId);
                    ps.executeUpdate();
                }
            } catch (SQLException e) {
                logger.warning("recordRevenue error: " + e.getMessage());
            }
        });
    }

    public void recordNationRevenue(String nationName, double cost) {
        if (nationName == null || nationName.isEmpty()) return;
        runAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO nation_revenue (nation_name, revenue) VALUES (?, ?) " +
                    "ON CONFLICT(nation_name) DO UPDATE SET revenue = revenue + ?")) {
                ps.setString(1, nationName);
                ps.setDouble(2, cost);
                ps.setDouble(3, cost);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.warning("recordNationRevenue error: " + e.getMessage());
            }
        });
    }

    public double getNationRevenue(String nationName) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT revenue FROM nation_revenue WHERE nation_name = ?")) {
            ps.setString(1, nationName);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getDouble("revenue");
        } catch (SQLException e) {
            logger.warning("getNationRevenue error: " + e.getMessage());
        }
        return 0;
    }
    public void recordCancel(String zoneId, String productId) {
        runAsync(() -> update(zoneId, productId, "cancelled"));
    }

    private void update(String zoneId, String productId, String column) {
        try {
            ensureRow(zoneId, productId);
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE zone_stats SET " + column + " = " + column + " + 1 " +
                    "WHERE zone_id = ? AND product_id = ?")) {
                ps.setString(1, zoneId);
                ps.setString(2, productId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            logger.warning("Stats update error: " + e.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // Read
    // -------------------------------------------------------------------------

    /** Returns all stats for a zone, ordered by collected desc. */
    public List<ZoneStats> getZoneStats(String zoneId) {
        List<ZoneStats> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT product_id, started, collected, cancelled " +
                "FROM zone_stats WHERE zone_id = ? ORDER BY collected DESC")) {
            ps.setString(1, zoneId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                result.add(new ZoneStats(
                        zoneId,
                        rs.getString("product_id"),
                        rs.getInt("started"),
                        rs.getInt("collected"),
                        rs.getInt("cancelled")
                ));
            }
        } catch (SQLException e) {
            logger.warning("Stats getZoneStats error: " + e.getMessage());
        }
        return result;
    }

    // -------------------------------------------------------------------------

    private void ensureRow(String zoneId, String productId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO zone_stats (zone_id, product_id) VALUES (?, ?)")) {
            ps.setString(1, zoneId);
            ps.setString(2, productId);
            ps.executeUpdate();
        }
    }

    private void runAsync(Runnable task) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, task);
    }
}
