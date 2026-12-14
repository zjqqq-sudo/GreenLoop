package com.greenloop.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;
import com.greenloop.model.StatsRow;

/** 统计查询的 SQLite 实现，全部使用聚合 SQL，不在内存里遍历全表。 */
public class JdbcStatsDao extends AbstractJdbcDao implements StatsDao {

    @Override
    public int countItems(ItemStatus status) {
        return withConnection(conn -> {
            String sql = "SELECT COUNT(*) FROM item" + (status == null ? "" : " WHERE status = ?");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (status != null) {
                    bind(ps, status.name());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    @Override
    public int countFavorites() {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM favorite")) {
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    @Override
    public long totalCarbonSavedG() {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COALESCE(SUM(co2_saved_g), 0) FROM carbon_record")) {
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getLong(1) : 0L;
                }
            }
        });
    }

    @Override
    public List<StatsRow> tradedByCategory() {
        String sql = "SELECT c.name AS label, "
                + "  COUNT(i.id) AS traded, "
                + "  COALESCE((SELECT SUM(cr.co2_saved_g) FROM carbon_record cr "
                + "            JOIN item i2 ON i2.id = cr.item_id "
                + "            WHERE i2.category_id = c.id), 0) AS carbon "
                + "FROM category c LEFT JOIN item i ON i.category_id = c.id AND i.status = 'TRADED' "
                + "GROUP BY c.id ORDER BY c.sort_no, c.id";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                List<StatsRow> rows = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows.add(new StatsRow(rs.getString("label"), rs.getInt("traded"),
                                rs.getLong("carbon")));
                    }
                }
                return rows;
            }
        });
    }

    @Override
    public List<StatsRow> carbonByMaterial() {
        String sql = "SELECT material AS label, COUNT(*) AS traded, SUM(co2_saved_g) AS carbon "
                + "FROM carbon_record GROUP BY material ORDER BY carbon DESC";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                List<StatsRow> rows = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String name = Material.of(rs.getString("label")).label();
                        rows.add(new StatsRow(name, rs.getInt("traded"), rs.getLong("carbon")));
                    }
                }
                return rows;
            }
        });
    }
}
