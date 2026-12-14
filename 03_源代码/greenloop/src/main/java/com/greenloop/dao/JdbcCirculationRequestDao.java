package com.greenloop.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.greenloop.model.CirculationRequest;
import com.greenloop.model.FlowStatus;
import com.greenloop.util.TimeFormats;

/** circulation_request 表的 SQLite 实现。 */
public class JdbcCirculationRequestDao extends AbstractJdbcDao implements CirculationRequestDao {

    private static final String COLUMNS = "id, item_id, requester_id, owner_id, message, status, "
            + "reject_reason, created_at, respond_at, finish_at";

    @Override
    public long insert(CirculationRequest request) {
        String sql = "INSERT INTO circulation_request (item_id, requester_id, owner_id, message, "
                + "status, reject_reason, created_at, respond_at, finish_at) "
                + "VALUES (?,?,?,?,?,?,?,?,?)";
        return withConnection(conn -> executeInsert(conn, sql, request.getItemId(),
                request.getRequesterId(), request.getOwnerId(), request.getMessage(),
                request.getStatus().name(), request.getRejectReason(),
                TimeFormats.format(request.getCreatedAt()),
                TimeFormats.format(request.getRespondAt()),
                TimeFormats.format(request.getFinishAt())));
    }

    @Override
    public Optional<CirculationRequest> findById(long requestId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT " + COLUMNS + " FROM circulation_request WHERE id = ?")) {
                bind(ps, requestId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.<CirculationRequest>empty();
                }
            }
        });
    }

    @Override
    public List<CirculationRequest> findByRequester(long userId) {
        return query("SELECT " + COLUMNS + " FROM circulation_request WHERE requester_id = ? "
                + "ORDER BY created_at DESC, id DESC", userId);
    }

    @Override
    public List<CirculationRequest> findByOwner(long userId) {
        return query("SELECT " + COLUMNS + " FROM circulation_request WHERE owner_id = ? "
                + "ORDER BY created_at DESC, id DESC", userId);
    }

    @Override
    public List<CirculationRequest> findByItem(long itemId) {
        return query("SELECT " + COLUMNS + " FROM circulation_request WHERE item_id = ? "
                + "ORDER BY created_at DESC, id DESC", itemId);
    }

    @Override
    public Optional<CirculationRequest> findActive(long itemId, long requesterId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT " + COLUMNS + " FROM circulation_request "
                    + "WHERE item_id = ? AND requester_id = ? AND status IN ('PENDING','ACCEPTED')")) {
                bind(ps, itemId, requesterId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.<CirculationRequest>empty();
                }
            }
        });
    }

    @Override
    public int updateStatus(long requestId, FlowStatus expected, FlowStatus target, String reason,
                            LocalDateTime respondAt, LocalDateTime finishAt) {
        String sql = "UPDATE circulation_request SET status = ?, "
                + "reject_reason = COALESCE(?, reject_reason), "
                + "respond_at = COALESCE(?, respond_at), "
                + "finish_at = COALESCE(?, finish_at) WHERE id = ? AND status = ?";
        return withConnection(conn -> executeUpdate(conn, sql, target.name(), reason,
                TimeFormats.format(respondAt), TimeFormats.format(finishAt), requestId,
                expected.name()));
    }

    @Override
    public int countByStatus(FlowStatus status) {
        return withConnection(conn -> {
            String sql = "SELECT COUNT(*) FROM circulation_request"
                    + (status == null ? "" : " WHERE status = ?");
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

    private List<CirculationRequest> query(String sql, Object... args) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                bind(ps, args);
                List<CirculationRequest> list = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
                return list;
            }
        });
    }

    private CirculationRequest map(ResultSet rs) throws SQLException {
        return CirculationRequest.fromStorage(rs.getLong("id"), rs.getLong("item_id"),
                rs.getLong("requester_id"), rs.getLong("owner_id"), rs.getString("message"),
                FlowStatus.of(rs.getString("status")), rs.getString("reject_reason"),
                TimeFormats.parse(rs.getString("created_at")),
                TimeFormats.parse(rs.getString("respond_at")),
                TimeFormats.parse(rs.getString("finish_at")));
    }
}
