package com.greenloop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.greenloop.TestDb;
import com.greenloop.dao.ItemDao;
import com.greenloop.dao.SqliteDaoFactory;
import com.greenloop.infra.AuthException;
import com.greenloop.infra.BusinessRuleException;
import com.greenloop.infra.ValidationException;
import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;
import com.greenloop.util.ErrorCode;
import com.greenloop.util.Result;

class ItemServiceTest {

    private long ownerId;
    private long otherId;

    @TempDir
    Path tempDir;

    private ItemService service;
    private ItemDao itemDao;

    @BeforeEach
    void setUp() {
        TestDb.init(tempDir, "item.db");
        SqliteDaoFactory factory = new SqliteDaoFactory();
        itemDao = factory.itemDao();
        service = new DefaultItemService(itemDao, factory.categoryDao(), Clock.systemDefaultZone());
        // 物品表有外键指向 user，先建两个真实账号，并用返回的 id 作为发布者
        ownerId = insertUser("owner_01");
        otherId = insertUser("other_01");
    }

    private long insertUser(String loginName) {
        com.greenloop.dao.UserDao userDao = new SqliteDaoFactory().userDao();
        com.greenloop.model.User user = com.greenloop.model.User.newStudent(loginName, "测试用户",
                "hash", "salt", java.time.LocalDateTime.now());
        return userDao.insert(user);
    }

    private ItemForm form(String title) {
        return new ItemForm(1, title, "九成新", 1200, 4, 450, Material.PAPER,
                List.of("教材"), null);
    }

    @Test
    @DisplayName("合法表单发布成功，落库为在架状态且字段一致")
    void publish_validForm_persistsOnSaleItem() {
        Result<Long> result = service.publish(ownerId, form("线性代数"));
        assertTrue(result.isOk());
        Item item = service.getById(result.getData()).getData();
        assertEquals("线性代数", item.getTitle());
        assertEquals(ItemStatus.ON_SALE, item.getStatus());
        assertEquals(ownerId, item.getOwnerId());
        assertEquals(450, item.getWeightG());
    }

    @Test
    @DisplayName("空白标题被拒绝")
    void publish_blankTitle_throws() {
        assertThrows(ValidationException.class, () -> service.publish(ownerId, form("   ")));
    }

    @Test
    @DisplayName("标题超过 60 字被拒绝，60 字正好通过")
    void publish_titleLengthBoundary() {
        String sixty = "书".repeat(60);
        assertTrue(service.publish(ownerId, form(sixty)).isOk());
        assertThrows(ValidationException.class, () -> service.publish(ownerId, form(sixty + "书")));
    }

    @Test
    @DisplayName("重量越界被拒绝")
    void publish_weightOutOfRange_throws() {
        assertThrows(ValidationException.class, () -> service.publish(ownerId,
                new ItemForm(1, "钥匙扣", "", 100, 3, 0, Material.METAL, List.of(), null)));
        assertThrows(ValidationException.class, () -> service.publish(ownerId,
                new ItemForm(1, "冰箱", "", 100, 3, 20_001, Material.METAL, List.of(), null)));
    }

    @Test
    @DisplayName("价格超过上限与成色越界均被拒绝")
    void publish_priceAndConditionOutOfRange_throw() {
        assertThrows(ValidationException.class, () -> new ItemForm(1, "台灯", "", 9_999_901L,
                3, 500, Material.PLASTIC, List.of(), null));
        assertThrows(ValidationException.class, () -> new ItemForm(1, "台灯", "", 100,
                6, 500, Material.PLASTIC, List.of(), null));
    }

    @Test
    @DisplayName("标签超过 5 个被拒绝，重复标签被合并")
    void publish_tagsRule() {
        assertThrows(ValidationException.class, () -> new ItemForm(1, "台灯", "", 100, 3, 500,
                Material.PLASTIC, List.of("a", "b", "c", "d", "e", "f"), null));
        ItemForm form = new ItemForm(1, "台灯", "", 100, 3, 500, Material.PLASTIC,
                List.of("闲置", "闲置", "台灯"), null);
        assertEquals(2, form.getTags().size());
    }

    @Test
    @DisplayName("不存在的分类被拒绝")
    void publish_unknownCategory_throws() {
        ItemForm bad = new ItemForm(999, "台灯", "", 100, 3, 500, Material.PLASTIC, List.of(), null);
        assertThrows(ValidationException.class, () -> service.publish(ownerId, bad));
    }

    @Test
    @DisplayName("发布者本人可以修改，标题更新成功")
    void update_byOwner_changesTitle() {
        long id = service.publish(ownerId, form("旧标题")).getData();
        assertTrue(service.update(id, ownerId, form("新标题")).isOk());
        assertEquals("新标题", service.getById(id).getData().getTitle());
    }

    @Test
    @DisplayName("非发布者修改被拒绝，抛 AuthException")
    void update_byStranger_throwsAuth() {
        long id = service.publish(ownerId, form("旧标题")).getData();
        assertThrows(AuthException.class, () -> service.update(id, otherId, form("被改标题")));
    }

    @Test
    @DisplayName("锁定状态的物品不允许修改，抛 BR-06")
    void update_lockedItem_throwsBusinessRule() {
        long id = service.publish(ownerId, form("待交付")).getData();
        service.lockItem(id);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.update(id, ownerId, form("强行修改")));
        assertEquals("BR-06", ex.getRuleNo());
    }

    @Test
    @DisplayName("下架与重新上架形成闭环")
    void offShelfAndReOnSale_roundTrip() {
        long id = service.publish(ownerId, form("可下架")).getData();
        assertTrue(service.offShelf(id, ownerId).isOk());
        assertEquals(ItemStatus.OFF_SHELF, service.getById(id).getData().getStatus());
        assertTrue(service.reOnSale(id, ownerId).isOk());
        assertEquals(ItemStatus.ON_SALE, service.getById(id).getData().getStatus());
    }

    @Test
    @DisplayName("已流转物品不能下架")
    void offShelf_tradedItem_rejected() {
        long id = service.publish(ownerId, form("已成交")).getData();
        service.lockItem(id);
        service.markTraded(id);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.offShelf(id, ownerId));
        assertEquals("BR-09", ex.getRuleNo());
    }

    @Test
    @DisplayName("重新上架仅对已下架物品有效")
    void reOnSale_requiresOffShelfState() {
        long id = service.publish(ownerId, form("在架物品")).getData();
        assertThrows(BusinessRuleException.class, () -> service.reOnSale(id, ownerId));
    }

    @Test
    @DisplayName("我的物品列表只返回本人物品，可按状态过滤")
    void listMine_filtersByOwnerAndStatus() {
        long id1 = service.publish(ownerId, form("物品一")).getData();
        service.publish(ownerId, form("物品二"));
        service.publish(otherId, form("他人物品"));
        assertEquals(2, service.listMine(ownerId, null).size());
        service.offShelf(id1, ownerId);
        assertEquals(1, service.listMine(ownerId, ItemStatus.OFF_SHELF).size());
        assertEquals(1, service.listMine(ownerId, ItemStatus.ON_SALE).size());
    }

    @Test
    @DisplayName("查询不存在的物品返回 ITEM_NOT_FOUND")
    void getById_missing_returnsNotFound() {
        Result<Item> result = service.getById(9999);
        assertFalse(result.isOk());
        assertEquals(ErrorCode.ITEM_NOT_FOUND, result.getCode());
    }
}
