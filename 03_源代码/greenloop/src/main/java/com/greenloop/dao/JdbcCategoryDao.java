package com.greenloop.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.greenloop.model.Category;

/** category 表的 SQLite 实现。 */
public class JdbcCategoryDao extends AbstractJdbcDao implements CategoryDao {

    @Override
    public Optional<Category> findById(long categoryId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id, name, sort_no, enabled FROM category WHERE id = ?")) {
                bind(ps, categoryId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.<Category>empty();
                }
            }
        });
    }

    @Override
    public List<Category> findAllEnabled() {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id, name, sort_no, enabled FROM category WHERE enabled = 1 "
                    + "ORDER BY sort_no, id")) {
                List<Category> list = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
                return list;
            }
        });
    }

    private Category map(ResultSet rs) throws SQLException {
        return new Category(rs.getLong("id"), rs.getString("name"), rs.getInt("sort_no"),
                rs.getInt("enabled") == 1);
    }

    @Override
    public List<Category> findAll() {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id, name, sort_no, enabled FROM category ORDER BY sort_no, id")) {
                List<Category> list = new ArrayList<>();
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
    public long insert(String name, int sortNo) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new com.greenloop.infra.ValidationException("分类名称", "分类名称不能为空");
        }
        if (value.length() > 12) {
            throw new com.greenloop.infra.ValidationException("分类名称", "分类名称不能超过 12 字");
        }
        return withConnection(conn -> {
            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT COUNT(*) FROM category WHERE name = ?")) {
                bind(check, value);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        throw new com.greenloop.infra.BusinessRuleException("BR-11", "该分类已存在");
                    }
                }
            }
            return executeInsert(conn,
                    "INSERT INTO category (name, sort_no, enabled) VALUES (?, ?, 1)", value, sortNo);
        });
    }

    @Override
    public void updateEnabled(long categoryId, boolean enabled) {
        withConnection(conn -> executeUpdate(conn,
                "UPDATE category SET enabled = ? WHERE id = ?", enabled ? 1 : 0, categoryId));
    }
}
