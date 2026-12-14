package com.greenloop.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;

import com.greenloop.util.TimeFormats;

/** carbon_record 表的 SQLite 实现。 */
public class JdbcCarbonRecordDao extends AbstractJdbcDao implements CarbonRecordDao {

    @Override
    public void insert(long itemId, long requestId, int weightG, String material, double factor,
                       double reuseRatio, long co2SavedG, LocalDateTime calcAt) {
        String sql = "INSERT INTO carbon_record (item_id, request_id, weight_g, material, factor, "
                + "reuse_ratio, co2_saved_g, calc_at) VALUES (?,?,?,?,?,?,?,?)";
        withConnection(conn -> executeUpdate(conn, sql, itemId, requestId, weightG, material,
                factor, reuseRatio, co2SavedG, TimeFormats.format(calcAt)));
    }

    @Override
    public boolean existsByRequest(long requestId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT 1 FROM carbon_record WHERE request_id = ?")) {
                bind(ps, requestId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }
}
