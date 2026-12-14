package com.greenloop.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.greenloop.model.Review;
import com.greenloop.util.TimeFormats;

/** review 表的 SQLite 实现。 */
public class JdbcReviewDao extends AbstractJdbcDao implements ReviewDao {

    private static final String COLUMNS = "id, request_id, from_user_id, to_user_id, direction, "
            + "score, content, created_at";

    @Override
    public long insert(Review review) {
        String sql = "INSERT INTO review (request_id, from_user_id, to_user_id, direction, score, "
                + "content, created_at) VALUES (?,?,?,?,?,?,?)";
        return withConnection(conn -> executeInsert(conn, sql, review.getRequestId(),
                review.getFromUserId(), review.getToUserId(), review.getDirection().name(),
                review.getScore(), review.getContent(),
                TimeFormats.format(review.getCreatedAt())));
    }

    @Override
    public boolean existsByRequestAndFrom(long requestId, long fromUserId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT 1 FROM review WHERE request_id = ? AND from_user_id = ?")) {
                bind(ps, requestId, fromUserId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    @Override
    public List<Review> findByToUser(long userId) {
        return query("SELECT " + COLUMNS + " FROM review WHERE to_user_id = ? "
                + "ORDER BY created_at DESC, id DESC", userId);
    }

    @Override
    public List<Review> findByRequest(long requestId) {
        return query("SELECT " + COLUMNS + " FROM review WHERE request_id = ? ORDER BY id", requestId);
    }

    @Override
    public int countByToUser(long userId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM review WHERE to_user_id = ?")) {
                bind(ps, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    @Override
    public double averageScore(long userId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT AVG(score) FROM review WHERE to_user_id = ?")) {
                bind(ps, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        double avg = rs.getDouble(1);
                        return rs.wasNull() ? 0.0 : avg;
                    }
                    return 0.0;
                }
            }
        });
    }

    private List<Review> query(String sql, Object... args) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                bind(ps, args);
                List<Review> list = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
                return list;
            }
        });
    }

    private Review map(ResultSet rs) throws SQLException {
        return new Review(rs.getLong("id"), rs.getLong("request_id"),
                rs.getLong("from_user_id"), rs.getLong("to_user_id"),
                Review.Direction.of(rs.getString("direction")), rs.getInt("score"),
                rs.getString("content"), TimeFormats.parse(rs.getString("created_at")));
    }
}
