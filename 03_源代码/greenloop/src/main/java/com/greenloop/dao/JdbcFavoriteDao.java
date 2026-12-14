package com.greenloop.dao;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.greenloop.model.Item;
import com.greenloop.util.TimeFormats;

/** favorite 表的 SQLite 实现；物品明细委托 ItemDao，避免重复写结果集映射。 */
public class JdbcFavoriteDao extends AbstractJdbcDao implements FavoriteDao {

    private final ItemDao itemDao;

    public JdbcFavoriteDao(ItemDao itemDao) {
        this.itemDao = itemDao;
    }

    @Override
    public void add(long userId, long itemId, LocalDateTime now) {
        withConnection(conn -> executeUpdate(conn,
                "INSERT OR IGNORE INTO favorite (user_id, item_id, created_at) VALUES (?,?,?)",
                userId, itemId, TimeFormats.format(now)));
    }

    @Override
    public void remove(long userId, long itemId) {
        withConnection(conn -> executeUpdate(conn,
                "DELETE FROM favorite WHERE user_id = ? AND item_id = ?", userId, itemId));
    }

    @Override
    public boolean exists(long userId, long itemId) {
        return withConnection(conn -> {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT 1 FROM favorite WHERE user_id = ? AND item_id = ?")) {
                bind(ps, userId, itemId);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    @Override
    public List<Item> listItems(long userId) {
        List<Long> ids = withConnection(conn -> {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT item_id FROM favorite WHERE user_id = ? ORDER BY created_at DESC")) {
                bind(ps, userId);
                List<Long> result = new ArrayList<>();
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(rs.getLong(1));
                    }
                }
                return result;
            }
        });
        List<Item> items = new ArrayList<>();
        for (Long id : ids) {
            Optional<Item> item = itemDao.findById(id);
            item.ifPresent(items::add);
        }
        return items;
    }

    @Override
    public int count(long userId) {
        return withConnection(conn -> {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM favorite WHERE user_id = ?")) {
                bind(ps, userId);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    @Override
    public int countAll() {
        return withConnection(conn -> {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM favorite")) {
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }
}
