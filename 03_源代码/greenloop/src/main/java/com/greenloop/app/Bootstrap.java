package com.greenloop.app;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import com.greenloop.dao.SqliteDaoFactory;
import com.greenloop.infra.DbManager;
import com.greenloop.infra.SchemaInitializer;
import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;
import com.greenloop.service.DefaultAuthService;
import com.greenloop.service.DefaultItemService;
import com.greenloop.service.ItemService;
import com.greenloop.util.PasswordHasher;

/**
 * 启动装配与冒烟入口：建库 → 装配 DAO/服务 → 走一遍注册、登录、发布、查询。
 *
 * <p>图形界面已接入，这里只验证业务模块与持久化可用。</p>
 */
public final class Bootstrap {

    private Bootstrap() {
    }

    public static void main(String[] args) {
        String dbPath = args.length > 0 ? args[0] : Path.of("data", "greenloop.db").toString();
        DbManager.init(dbPath);
        SchemaInitializer.initializeIfNeeded(dbPath);

        SqliteDaoFactory factory = new SqliteDaoFactory();
        DefaultAuthService auth = new DefaultAuthService(factory.userDao(),
                new PasswordHasher(), java.time.Clock.systemDefaultZone());
        ItemService items = new DefaultItemService(factory.itemDao(), factory.categoryDao(),
                java.time.Clock.systemDefaultZone());

        System.out.println("[GreenLoop] 数据库：" + dbPath);
        long userId = auth.register("demo_user", "Passw0rd2026", "演示同学").getData();
        System.out.println("[GreenLoop] 注册成功，用户 id=" + userId);
        System.out.println("[GreenLoop] 登录结果：" + auth.login("demo_user", "Passw0rd2026")
                .getData().getNickName());

        ItemForm form = new ItemForm(1, "高等数学（第七版）上册", "笔记完整，无缺页",
                1500, 4, 450, Material.PAPER, List.of("教材", "考研"), null);
        long itemId = items.publish(userId, form).getData();
        Item item = items.getById(itemId).getData();
        System.out.println("[GreenLoop] 发布成功：" + item.getTitle() + " / " + item.displayPrice()
                + " / 预估减排 " + item.displayCarbonSavedKg() + " kg");
        System.out.println("[GreenLoop] 我的在架物品数：" + items.listMine(userId, ItemStatus.ON_SALE).size());
        items.offShelf(itemId, userId);
        System.out.println("[GreenLoop] 下架后状态：" + items.getById(itemId).getData().getStatus());
        System.out.println("[GreenLoop] 冒烟完成，" + LocalDateTime.now());
    }
}
