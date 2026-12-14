package com.greenloop.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

import com.greenloop.model.AccountStatus;
import com.greenloop.model.Role;
import com.greenloop.model.User;
import com.greenloop.util.TimeFormats;

/** user 表的 SQLite 实现。 */
public class JdbcUserDao extends AbstractJdbcDao implements UserDao {

    private static final String COLUMNS =
            "id, login_name, nick_name, password_hash, salt, role, credit_score, status, "
            + "created_at, last_login_at";

    @Override
    public long insert(User user) {
        String sql = "INSERT INTO user (login_name, nick_name, password_hash, salt, role, "
                + "credit_score, status, created_at, last_login_at) VALUES (?,?,?,?,?,?,?,?,?)";
        return withConnection(conn -> executeInsert(conn, sql,
                user.getLoginName(), user.getNickName(), user.getPasswordHash(), user.getSalt(),
                user.getRole().name(), user.getCreditScore(), user.getStatus().name(),
                TimeFormats.format(user.getCreatedAt()), TimeFormats.format(user.getLastLoginAt())));
    }

    @Override
    public Optional<User> findById(long userId) {
        return findOne("SELECT " + COLUMNS + " FROM user WHERE id = ?", userId);
    }

    @Override
    public Optional<User> findByLoginName(String loginName) {
        return findOne("SELECT " + COLUMNS + " FROM user WHERE login_name = ?",
                loginName == null ? "" : loginName.trim());
    }

    private Optional<User> findOne(String sql, Object arg) {
        return withConnection(conn -> {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
                bind(ps, arg);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.<User>empty();
                }
            }
        });
    }

    @Override
    public void updateLastLogin(long userId, LocalDateTime time) {
        withConnection(conn -> executeUpdate(conn, "UPDATE user SET last_login_at = ? WHERE id = ?",
                TimeFormats.format(time), userId));
    }

    @Override
    public void updateSecret(long userId, String passwordHash, String salt) {
        withConnection(conn -> executeUpdate(conn,
                "UPDATE user SET password_hash = ?, salt = ? WHERE id = ?",
                passwordHash, salt, userId));
    }

    @Override
    public void updateStatus(long userId, String status) {
        withConnection(conn -> executeUpdate(conn, "UPDATE user SET status = ? WHERE id = ?",
                status, userId));
    }

    @Override
    public java.util.List<User> findAll() {
        return withConnection(conn -> {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT " + COLUMNS + " FROM user ORDER BY created_at DESC, id DESC")) {
                java.util.List<User> list = new java.util.ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
                return list;
            }
        });
    }

    @Override
    public void updateCredit(long userId, int creditScore) {
        int clamped = Math.max(0, Math.min(150, creditScore));
        withConnection(conn -> executeUpdate(conn, "UPDATE user SET credit_score = ? WHERE id = ?",
                clamped, userId));
    }

    @Override
    public int countAll() {
        return withConnection(conn -> {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM user")) {
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    private User map(ResultSet rs) throws SQLException {
        return new User(rs.getLong("id"), rs.getString("login_name"), rs.getString("nick_name"),
                rs.getString("password_hash"), rs.getString("salt"),
                Role.of(rs.getString("role")), rs.getInt("credit_score"),
                AccountStatus.of(rs.getString("status")),
                TimeFormats.parse(rs.getString("created_at")),
                TimeFormats.parse(rs.getString("last_login_at")));
    }
}
