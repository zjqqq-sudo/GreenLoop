package com.greenloop.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.greenloop.model.Item;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;
import com.greenloop.model.SearchCondition;
import com.greenloop.util.TimeFormats;

/** item 与 item_tag 的 SQLite 实现；标签在同一事务内整体替换。 */
public class JdbcItemDao extends AbstractJdbcDao implements ItemDao {

    private static final String COLUMNS =
            "id, owner_id, category_id, title, description, price_cents, condition_level, "
            + "weight_g, material, image_path, status, trade_count, publish_at, update_at";

    @Override
    public long insert(Item item) {
        String sql = "INSERT INTO item (owner_id, category_id, title, description, price_cents, "
                + "condition_level, weight_g, material, image_path, status, trade_count, "
                + "publish_at, update_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)";
        return withConnection(conn -> {
            long id = executeInsert(conn, sql, item.getOwnerId(), item.getCategoryId(),
                    item.getTitle(), item.getDescription(), item.getPriceCents(),
                    item.getConditionLevel(), item.getWeightG(), item.getMaterial().name(),
                    item.getImagePath(), item.getStatus().name(), item.getTradeCount(),
                    TimeFormats.format(item.getPublishAt()), TimeFormats.format(item.getUpdateAt()));
            replaceTags(conn, id, item.getTags());
            return id;
        });
    }

    @Override
    public void update(Item item) {
        String sql = "UPDATE item SET category_id = ?, title = ?, description = ?, price_cents = ?, "
                + "condition_level = ?, weight_g = ?, material = ?, image_path = ?, update_at = ? "
                + "WHERE id = ?";
        withConnection(conn -> {
            int rows = executeUpdate(conn, sql, item.getCategoryId(), item.getTitle(),
                    item.getDescription(), item.getPriceCents(), item.getConditionLevel(),
                    item.getWeightG(), item.getMaterial().name(), item.getImagePath(),
                    TimeFormats.format(item.getUpdateAt()), item.getId());
            if (rows == 0) {
                throw new com.greenloop.infra.BusinessRuleException("BR-06", "物品不存在或已被删除");
            }
            replaceTags(conn, item.getId(), item.getTags());
            return rows;
        });
    }

    @Override
    public int updateStatus(long itemId, ItemStatus expected, ItemStatus target, String reason,
                            LocalDateTime now) {
        String sql = "UPDATE item SET status = ?, off_shelf_reason = ?, trade_count = trade_count + ?, "
                + "update_at = ? WHERE id = ? AND status = ?";
        int tradeDelta = target == ItemStatus.TRADED ? 1 : 0;
        return withConnection(conn -> executeUpdate(conn, sql, target.name(), reason, tradeDelta,
                TimeFormats.format(now), itemId, expected.name()));
    }

    @Override
    public Optional<Item> findById(long itemId) {
        return withConnection(conn -> {
            Optional<Item> item = loadItem(conn, itemId);
            if (item.isEmpty()) {
                return item;
            }
            return Optional.of(withTags(conn, item.get()));
        });
    }

    @Override
    public List<Item> findByOwner(long ownerId, ItemStatus status) {
        return withConnection(conn -> {
            String sql = "SELECT " + COLUMNS + " FROM item WHERE owner_id = ?"
                    + (status == null ? "" : " AND status = ?")
                    + " ORDER BY publish_at DESC, id DESC";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (status == null) {
                    bind(ps, ownerId);
                } else {
                    bind(ps, ownerId, status.name());
                }
                List<Item> list = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
                List<Item> withTags = new ArrayList<>();
                for (Item item : list) {
                    withTags.add(withTags(conn, item));
                }
                return withTags;
            }
        });
    }

    @Override
    public int countByOwner(long ownerId, ItemStatus status) {
        return withConnection(conn -> {
            String sql = "SELECT COUNT(*) FROM item WHERE owner_id = ?"
                    + (status == null ? "" : " AND status = ?");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (status == null) {
                    bind(ps, ownerId);
                } else {
                    bind(ps, ownerId, status.name());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    @Override
    public List<Item> search(SearchCondition condition) {
        SearchCondition cond = condition == null ? SearchCondition.any() : condition;
        String sql = "SELECT " + prefixed() + " FROM item i WHERE i.status = 'ON_SALE'"
                + " AND (? = 0 OR i.category_id = ?)"
                + " AND (? = '' OR i.title LIKE ? OR i.description LIKE ?"
                + "      OR EXISTS (SELECT 1 FROM item_tag t WHERE t.item_id = i.id AND t.tag LIKE ?))"
                + " AND i.price_cents BETWEEN ? AND ?"
                + " ORDER BY i.publish_at DESC, i.id DESC";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                String like = "%" + cond.getKeyword() + "%";
                bind(ps, cond.getCategoryId(), cond.getCategoryId(), cond.getKeyword(),
                        like, like, like, cond.getMinPriceCents(), cond.getMaxPriceCents());
                List<Item> raw = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        raw.add(map(rs));
                    }
                }
                List<Item> result = new ArrayList<>();
                for (Item item : raw) {
                    result.add(withTags(conn, item));
                }
                return result;
            }
        });
    }

    @Override
    public List<Item> findAll(ItemStatus status) {
        String sql = "SELECT " + prefixed() + " FROM item i"
                + (status == null ? "" : " WHERE i.status = ?")
                + " ORDER BY i.publish_at DESC, i.id DESC";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (status != null) {
                    bind(ps, status.name());
                }
                List<Item> raw = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        raw.add(map(rs));
                    }
                }
                List<Item> result = new ArrayList<>();
                for (Item item : raw) {
                    result.add(withTags(conn, item));
                }
                return result;
            }
        });
    }

    @Override
    public void increaseViewCount(long itemId) {
        withConnection(conn -> executeUpdate(conn,
                "UPDATE item SET view_count = view_count + 1 WHERE id = ?", itemId));
    }

    /** 检索与列表需要带表别名，避免与 item_tag 子查询同名列冲突。 */
    private static String prefixed() {
        StringBuilder sb = new StringBuilder();
        for (String col : COLUMNS.split(",")) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append("i.").append(col.trim());
        }
        return sb.toString();
    }

    private Optional<Item> loadItem(Connection conn, long itemId) throws SQLException {        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT " + COLUMNS + " FROM item WHERE id = ?")) {
            bind(ps, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.<Item>empty();
            }
        }
    }

    private Item withTags(Connection conn, Item base) throws SQLException {
        List<String> tags = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT tag FROM item_tag WHERE item_id = ? ORDER BY tag")) {
            bind(ps, base.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tags.add(rs.getString(1));
                }
            }
        }
        return Item.fromStorage(base.getId(), base.getOwnerId(), base.getCategoryId(),
                base.getTitle(), base.getDescription(), base.getPriceCents(),
                base.getConditionLevel(), base.getWeightG(), base.getMaterial(), tags,
                base.getImagePath(), base.getStatus(), base.getTradeCount(),
                base.getPublishAt(), base.getUpdateAt());
    }

    private void replaceTags(Connection conn, long itemId, List<String> tags) throws SQLException {
        executeUpdate(conn, "DELETE FROM item_tag WHERE item_id = ?", itemId);
        for (String tag : tags) {
            executeUpdate(conn, "INSERT INTO item_tag (item_id, tag) VALUES (?, ?)", itemId, tag);
        }
    }

    private Item map(ResultSet rs) throws SQLException {        return Item.fromStorage(rs.getLong("id"), rs.getLong("owner_id"),
                rs.getLong("category_id"), rs.getString("title"), rs.getString("description"),
                rs.getLong("price_cents"), rs.getInt("condition_level"), rs.getInt("weight_g"),
                Material.of(rs.getString("material")), List.of(), rs.getString("image_path"),
                ItemStatus.of(rs.getString("status")), rs.getInt("trade_count"),
                TimeFormats.parse(rs.getString("publish_at")),
                TimeFormats.parse(rs.getString("update_at")));
    }
}
