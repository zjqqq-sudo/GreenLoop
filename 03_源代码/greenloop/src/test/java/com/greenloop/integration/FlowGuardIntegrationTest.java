package com.greenloop.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.greenloop.app.AppAssembly;
import com.greenloop.infra.DbManager;
import com.greenloop.model.CirculationRequest;
import com.greenloop.model.FlowStatus;
import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;
import com.greenloop.model.SearchCondition;
import com.greenloop.ui.AppContext;
import com.greenloop.util.Result;

/**
 * 集成测试二：流转链路上的错误分支与并发防重。
 *
 * <p>重点是“越权与非正常状态被拦在服务层”，而不是依赖界面按钮置灰：
 * 界面禁用只是体验优化，真正的约束必须由业务层给出可判定的失败码。</p>
 */
class FlowGuardIntegrationTest {

    private static final String PASSWORD = "Passw0rd2026";

    @TempDir
    Path tempDir;

    private AppContext context;
    private long ownerId;
    private long aliceId;
    private long bobId;

    @BeforeEach
    void setUp() {
        String dbPath = tempDir.resolve("guard.db").toString();
        DbManager.resetForTest(dbPath);
        context = AppAssembly.assemble(dbPath);
        ownerId = context.auth().register("wangzhe", PASSWORD, "王哲").getData();
        aliceId = context.auth().register("lixiaoyu", PASSWORD, "李小雨").getData();
        bobId = context.auth().register("chenmo", PASSWORD, "陈默").getData();
    }

    private long publishItem() {
        ItemForm form = new ItemForm(1, "线性代数辅导讲义", "无笔记", 2000, 5, 400,
                Material.PAPER, List.of("教材"), null);
        return context.items().publish(ownerId, form).getData();
    }

    @Test
    @DisplayName("不能申请自己发布的物品")
    void apply_ownItem_isRejected() {
        long itemId = publishItem();
        Result<Long> result = context.flows().apply(itemId, ownerId, "自己申请自己");
        assertFalse(result.isOk());
        assertEquals("ITEM_STATE_INVALID", result.getCode());
    }

    @Test
    @DisplayName("同一求物者重复申请被拒，只保留一条待回应记录")
    void apply_twice_isRejected() {
        long itemId = publishItem();
        assertTrue(context.flows().apply(itemId, aliceId, "第一封").isOk());
        Result<Long> second = context.flows().apply(itemId, aliceId, "第二封");
        assertFalse(second.isOk());
        assertEquals("REQUEST_DUPLICATED", second.getCode());
        assertEquals(1, context.flows().listMine(aliceId).size());
    }

    @Test
    @DisplayName("非发布者不能同意或完成他人的申请")
    void accept_andComplete_requireOwner() {
        long itemId = publishItem();
        long requestId = context.flows().apply(itemId, aliceId, "想借").getData();

        Result<Void> byStranger = context.flows().accept(requestId, bobId);
        assertFalse(byStranger.isOk());
        assertEquals("BR-10", byStranger.getCode());
        assertEquals(ItemStatus.ON_SALE, context.items().getById(itemId).getData().getStatus());

        assertTrue(context.flows().accept(requestId, ownerId).isOk());
        Result<Void> completeByStranger = context.flows().complete(requestId, aliceId);
        assertFalse(completeByStranger.isOk());
        assertEquals("BR-10", completeByStranger.getCode());
    }

    @Test
    @DisplayName("未同意的申请不能直接确认交付")
    void complete_beforeAccept_isRejected() {
        long itemId = publishItem();
        long requestId = context.flows().apply(itemId, aliceId, "想借").getData();
        Result<Void> result = context.flows().complete(requestId, ownerId);
        assertFalse(result.isOk());
        assertEquals("BR-10", result.getCode());
        assertEquals(ItemStatus.ON_SALE, context.items().getById(itemId).getData().getStatus());
    }

    @Test
    @DisplayName("同意一位求物者后：物品锁定、其余申请自动拒绝、锁定物品不可再申请")
    void accept_locksItemAndAutoRejectsOthers() {
        long itemId = publishItem();
        long first = context.flows().apply(itemId, aliceId, "先到先得").getData();
        long second = context.flows().apply(itemId, bobId, "我也想要").getData();

        assertTrue(context.flows().accept(first, ownerId).isOk());

        assertEquals(ItemStatus.LOCKED, context.items().getById(itemId).getData().getStatus());
        List<CirculationRequest> all = context.flows().listByItem(itemId);
        assertEquals(2, all.size());
        CirculationRequest other = all.stream().filter(r -> r.getId() == second)
                .findFirst().orElseThrow();
        assertEquals(FlowStatus.REJECTED, other.getStatus());
        assertEquals("发布者已同意其他申请", other.getRejectReason());

        Result<Long> third = context.flows().apply(itemId, context.auth()
                .register("zhaolei", PASSWORD, "赵磊").getData(), "还有吗");
        assertFalse(third.isOk());
        assertEquals("ITEM_STATE_INVALID", third.getCode());
    }

    @Test
    @DisplayName("待回应的申请可撤回，已被回应的不能撤回")
    void cancel_onlyPending() {
        long itemId = publishItem();
        long requestId = context.flows().apply(itemId, aliceId, "问问").getData();
        assertTrue(context.flows().cancel(requestId, aliceId).isOk());
        assertEquals(FlowStatus.CANCELLED, context.flows().listMine(aliceId).get(0).getStatus());

        long again = context.flows().apply(itemId, aliceId, "再问一次").getData();
        assertTrue(context.flows().accept(again, ownerId).isOk());
        Result<Void> cancelAccepted = context.flows().cancel(again, aliceId);
        assertFalse(cancelAccepted.isOk());
        assertEquals("BR-10", cancelAccepted.getCode());
    }

    @Test
    @DisplayName("已下架的物品无法申请，重新上架后恢复可申请")
    void apply_offShelfItem_isRejected() {
        long itemId = publishItem();
        assertTrue(context.items().offShelf(itemId, ownerId).isOk());

        Result<Long> result = context.flows().apply(itemId, aliceId, "想要");
        assertFalse(result.isOk());
        assertEquals("ITEM_STATE_INVALID", result.getCode());
        assertTrue(context.items().search(SearchCondition.any()).isEmpty());

        assertTrue(context.items().reOnSale(itemId, ownerId).isOk());
        assertTrue(context.flows().apply(itemId, aliceId, "想要").isOk());
        Item item = context.items().getById(itemId).getData();
        assertEquals(ItemStatus.ON_SALE, item.getStatus());
    }
}
