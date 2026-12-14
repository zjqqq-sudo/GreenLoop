package com.greenloop.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.greenloop.TestDb;
import com.greenloop.model.Item;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;

class JdbcItemDaoTest {

    @TempDir
    Path tempDir;

    private ItemDao itemDao;
    private long ownerId;

    @BeforeEach
    void setUp() {
        TestDb.init(tempDir, "dao.db");
        SqliteDaoFactory factory = new SqliteDaoFactory();
        itemDao = factory.itemDao();
        ownerId = factory.userDao().insert(com.greenloop.model.User.newStudent("dao_owner", "持久化测试",
                "hash", "salt", LocalDateTime.now()));
    }

    private Item newItem(String title, ItemStatus status) {
        LocalDateTime now = LocalDateTime.of(2026, 11, 20, 10, 0, 0);
        return Item.fromStorage(0L, ownerId, 1, title, "描述", 999, 3, 800,
                Material.ELECTRONIC, List.of("数码", "平板"), "img/pad.png",
                status, 0, now, now);
    }

    @Test
    @DisplayName("插入后按 id 读出，字段与标签完整一致")
    void insertThenFindById_roundTrips() {
        long id = itemDao.insert(newItem("旧平板", ItemStatus.ON_SALE));
        Item loaded = itemDao.findById(id).orElseThrow();
        assertEquals("旧平板", loaded.getTitle());
        assertEquals(999, loaded.getPriceCents());
        assertEquals(Material.ELECTRONIC, loaded.getMaterial());
        assertEquals(List.of("平板", "数码"), loaded.getTags());
        assertEquals(ItemStatus.ON_SALE, loaded.getStatus());
        assertEquals("img/pad.png", loaded.getImagePath());
    }

    @Test
    @DisplayName("条件更新：当前状态不符时影响行数为 0")
    void updateStatus_wrongExpectedState_affectsZeroRows() {
        long id = itemDao.insert(newItem("待锁定", ItemStatus.ON_SALE));
        assertEquals(1, itemDao.updateStatus(id, ItemStatus.ON_SALE, ItemStatus.LOCKED,
                null, LocalDateTime.now()));
        assertEquals(0, itemDao.updateStatus(id, ItemStatus.ON_SALE, ItemStatus.LOCKED,
                null, LocalDateTime.now()));
    }

    @Test
    @DisplayName("置为已流转时流转次数加一")
    void updateStatus_toTraded_incrementsTradeCount() {
        long id = itemDao.insert(newItem("待成交", ItemStatus.ON_SALE));
        itemDao.updateStatus(id, ItemStatus.ON_SALE, ItemStatus.LOCKED, null, LocalDateTime.now());
        itemDao.updateStatus(id, ItemStatus.LOCKED, ItemStatus.TRADED, null, LocalDateTime.now());
        Item loaded = itemDao.findById(id).orElseThrow();
        assertEquals(ItemStatus.TRADED, loaded.getStatus());
        assertEquals(1, loaded.getTradeCount());
    }

    @Test
    @DisplayName("按状态查询只返回该状态的物品")
    void findByOwner_filtersByStatus() {
        long onSale = itemDao.insert(newItem("在架的", ItemStatus.ON_SALE));
        long offShelf = itemDao.insert(newItem("下架的", ItemStatus.OFF_SHELF));
        assertEquals(2, itemDao.findByOwner(ownerId, null).size());
        assertEquals(1, itemDao.findByOwner(ownerId, ItemStatus.ON_SALE).size());
        assertEquals(1, itemDao.findByOwner(ownerId, ItemStatus.OFF_SHELF).size());
        assertTrue(itemDao.findByOwner(ownerId, ItemStatus.ON_SALE).get(0).getId() == onSale);
        assertTrue(itemDao.findByOwner(ownerId, ItemStatus.OFF_SHELF).get(0).getId() == offShelf);
    }

    @Test
    @DisplayName("更新物品时标签整体替换，不残留旧标签")
    void update_replacesTagsCompletely() {
        long id = itemDao.insert(newItem("旧标签", ItemStatus.ON_SALE));
        Item base = itemDao.findById(id).orElseThrow();
        Item changed = Item.fromStorage(base.getId(), base.getOwnerId(), base.getCategoryId(),
                "新标签", base.getDescription(), base.getPriceCents(), base.getConditionLevel(),
                base.getWeightG(), base.getMaterial(), List.of("文具"), base.getImagePath(),
                base.getStatus(), base.getTradeCount(), base.getPublishAt(), LocalDateTime.now());
        itemDao.update(changed);
        assertEquals(List.of("文具"), itemDao.findById(id).orElseThrow().getTags());
    }

    @Test
    @DisplayName("countByOwner 与列表条数一致")
    void countByOwner_matchesList() {
        itemDao.insert(newItem("一", ItemStatus.ON_SALE));
        itemDao.insert(newItem("二", ItemStatus.ON_SALE));
        assertEquals(2, itemDao.countByOwner(ownerId, ItemStatus.ON_SALE));
    }
}
