package com.greenloop.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.greenloop.app.AppAssembly;
import com.greenloop.infra.DbManager;
import com.greenloop.model.Category;
import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;
import com.greenloop.model.SearchCondition;
import com.greenloop.model.UserSnapshot;
import com.greenloop.ui.AppContext;
import com.greenloop.util.Result;

/**
 * 集成测试三：管理员后台。
 *
 * <p>覆盖“管理员能否登录”“停用账号是否真正阻止登录”“强制下架是否同步影响检索”
 * “分类维护是否立刻可用于发布”，这些点跨了账号、物品、分类三个模块。</p>
 */
class AdminIntegrationTest {

    private static final String PASSWORD = "Passw0rd2026";

    @TempDir
    Path tempDir;

    private AppContext context;
    private long adminId;
    private long studentId;
    private long itemId;

    @BeforeEach
    void setUp() {
        String dbPath = tempDir.resolve("admin.db").toString();
        DbManager.resetForTest(dbPath);
        context = AppAssembly.assemble(dbPath);

        UserSnapshot admin = context.auth().login(AppAssembly.ADMIN_LOGIN,
                AppAssembly.ADMIN_PASSWORD).getData();
        adminId = admin.getId();
        assertTrue(admin.isAdmin());

        studentId = context.auth().register("lixiaoyu", PASSWORD, "李小雨").getData();
        itemId = context.items().publish(studentId, new ItemForm(1, "宿舍台灯", "九成新", 3000, 4,
                800, Material.PLASTIC, List.of("生活"), null)).getData();
    }

    @Test
    @DisplayName("管理员登录成功，种子哈希已被真实哈希覆盖")
    void adminLogin_works() {
        assertTrue(context.admin().listUsers().stream().anyMatch(UserSnapshot::isAdmin));
        assertEquals("系统管理员", context.userDao().findById(adminId).orElseThrow().getNickName());
    }

    @Test
    @DisplayName("停用账号后该用户无法登录；重新启用后恢复")
    void disableUser_blocksLogin() {
        assertTrue(context.admin().setUserEnabled(adminId, studentId, false).isOk());
        Result<UserSnapshot> blocked = context.auth().login("lixiaoyu", PASSWORD);
        assertFalse(blocked.isOk());
        assertEquals("AUTH_DISABLED", blocked.getCode());

        assertTrue(context.admin().setUserEnabled(adminId, studentId, true).isOk());
        assertTrue(context.auth().login("lixiaoyu", PASSWORD).isOk());
    }

    @Test
    @DisplayName("管理员不能停用自己；普通用户也不能借服务层停用他人")
    void setUserEnabled_guardsOperator() {
        Result<Void> self = context.admin().setUserEnabled(adminId, adminId, false);
        assertFalse(self.isOk());
        assertEquals("BR-13", self.getCode());

        long another = context.auth().register("chenmo", PASSWORD, "陈默").getData();
        Result<Void> byStudent = context.admin().setUserEnabled(studentId, another, false);
        assertFalse(byStudent.isOk());
        assertEquals("BR-13", byStudent.getCode());
        assertTrue(context.auth().login("chenmo", PASSWORD).isOk());
    }

    @Test
    @DisplayName("强制下架：物品转为已下架并从检索结果里消失，理由必填")
    void forceOffShelf_removesItemFromSearch() {
        Result<Void> blank = context.admin().forceOffShelf(itemId, "   ");
        assertFalse(blank.isOk());
        assertEquals("BR-13", blank.getCode());

        assertTrue(context.admin().forceOffShelf(itemId, "疑似违规商品").isOk());
        Item item = context.items().getById(itemId).getData();
        assertEquals(ItemStatus.OFF_SHELF, item.getStatus());
        assertTrue(context.items().search(SearchCondition.any()).isEmpty());
        assertEquals(1, context.stats().summary().getOffShelfItems());
    }

    @Test
    @DisplayName("新增分类后立即可用于发布，停用后不能再用它发布新物品")
    void addCategory_thenDisable() {
        Result<Long> created = context.admin().addCategory("实验器材", 70);
        assertTrue(created.isOk());
        long categoryId = created.getData();
        assertTrue(context.admin().listCategories().stream()
                .map(Category::getName).anyMatch("实验器材"::equals));

        long published = context.items().publish(studentId, new ItemForm(categoryId, "烧杯一套",
                "未使用", 1000, 5, 300, Material.OTHER, List.of(), null)).getData();
        assertEquals(categoryId, context.items().getById(published).getData().getCategoryId());

        assertTrue(context.admin().setCategoryEnabled(categoryId, false).isOk());
        assertThrows(com.greenloop.infra.ValidationException.class,
                () -> context.items().publish(studentId, new ItemForm(categoryId, "量筒",
                        "未使用", 800, 5, 200, Material.OTHER, List.of(), null)));
        // 已发布的物品不受影响，仍在架
        assertEquals(ItemStatus.ON_SALE, context.items().getById(published).getData().getStatus());
    }
}
