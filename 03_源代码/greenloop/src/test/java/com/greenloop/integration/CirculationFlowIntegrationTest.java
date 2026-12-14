package com.greenloop.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.greenloop.app.AppAssembly;
import com.greenloop.infra.DbManager;
import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;
import com.greenloop.model.SearchCondition;
import com.greenloop.model.StatsRow;
import com.greenloop.model.StatsSummary;
import com.greenloop.ui.AppContext;
import com.greenloop.util.Result;

/**
 * 集成测试一：一条完整的供需闭环。
 *
 * <p>不启动界面，直接用组合根装配出运行期的对象图，按真实调用顺序
 * “注册 → 登录 → 发布 → 检索 → 收藏 → 申请 → 同意 → 交付 → 互评 → 统计”，
 * 断言跨越物品、申请、减排记录、信用分与统计五个模块的数据一致性。</p>
 */
class CirculationFlowIntegrationTest {

    private static final String PASSWORD = "Passw0rd2026";

    @TempDir
    Path tempDir;

    private AppContext context;
    private long ownerId;
    private long requesterId;

    @BeforeEach
    void setUp() {
        String dbPath = tempDir.resolve("flow.db").toString();
        DbManager.resetForTest(dbPath);
        context = AppAssembly.assemble(dbPath);
        ownerId = context.auth().register("zhangjiaqi", PASSWORD, "张佳淇").getData();
        requesterId = context.auth().register("lixiaoyu", PASSWORD, "李小雨").getData();
    }

    private ItemForm paperBook(long priceCents, int weightG) {
        return new ItemForm(1, "高等数学（第七版）上册", "笔记完整，无缺页", priceCents, 4, weightG,
                Material.PAPER, List.of("教材", "考研"), null);
    }

    @Test
    @DisplayName("闭环：发布→检索→收藏→申请→同意→交付→互评→统计全部贯通")
    void fullLoop_producesConsistentDataAcrossModules() {
        // 1. 登录拿到快照，信用分初始 100
        assertEquals(100, context.auth().login("zhangjiaqi", PASSWORD).getData().getCreditScore());

        // 2. 发布
        long itemId = context.items().publish(ownerId, paperBook(1500, 450)).getData();
        Item published = context.items().getById(itemId).getData();
        assertEquals(ItemStatus.ON_SALE, published.getStatus());
        assertEquals("张佳淇", context.nickOf(published.getOwnerId()));

        // 3. 检索：关键词命中，且检索结果里能看到这件物品
        List<Item> hits = context.items().search(
                new SearchCondition(0L, "高等数学", 0L, Long.MAX_VALUE));
        assertEquals(1, hits.size());
        assertEquals(itemId, hits.get(0).getId());

        // 4. 收藏 → 收藏列表与计数同步
        assertTrue(context.favorites().toggle(requesterId, itemId).getData());
        assertTrue(context.favorites().isFavorited(requesterId, itemId));
        assertEquals(1, context.favorites().listMine(requesterId).size());

        // 5. 申请：物品此时仍在架
        long requestId = context.flows().apply(itemId, requesterId, "书还在吗？我想自提。").getData();
        assertEquals(ItemStatus.ON_SALE, context.items().getById(itemId).getData().getStatus());
        assertEquals(1, context.flows().listIncoming(ownerId).size());
        assertEquals(1, context.flows().listMine(requesterId).size());

        // 6. 同意：物品转为锁定，申请进入已同意
        assertTrue(context.flows().accept(requestId, ownerId).isOk());
        assertEquals(ItemStatus.LOCKED, context.items().getById(itemId).getData().getStatus());

        // 7. 交付：物品已流转，减排记录按 重量×因子×复用系数 落库
        assertTrue(context.flows().complete(requestId, ownerId).isOk());
        Item traded = context.items().getById(itemId).getData();
        assertEquals(ItemStatus.TRADED, traded.getStatus());
        assertEquals(1, traded.getTradeCount());
        assertEquals(527, traded.carbonSavedGrams()); // 450 × 1.30 × 0.90 = 526.5 → 527

        // 8. 互评：求物者给 5 星（发布者 +4），发布者给 4 星（求物者 +2）
        assertTrue(context.reviews().submit(requestId, requesterId, 5, "书很新，沟通顺畅").isOk());
        assertTrue(context.reviews().submit(requestId, ownerId, 4, "爽快，按时来取").isOk());
        assertEquals(104, context.userDao().findById(ownerId).orElseThrow().getCreditScore());
        assertEquals(102, context.userDao().findById(requesterId).orElseThrow().getCreditScore());
        assertEquals(1, context.reviews().countReceived(ownerId));
        assertEquals(5.0, context.reviews().averageScore(ownerId), 0.001);
        assertTrue(context.reviews().hasReviewed(requestId, requesterId));

        // 9. 统计口径与上面每一步对得上
        StatsSummary summary = context.stats().summary();
        assertEquals(1, summary.getTotalItems());
        assertEquals(0, summary.getOnSaleItems());
        assertEquals(1, summary.getTradedItems());
        assertEquals(1, summary.getTotalRequests());
        assertEquals(1, summary.getCompletedRequests());
        assertEquals(527, summary.getTotalCarbonG());
        assertEquals(1, summary.getTotalFavorites());
        assertEquals("100.0", summary.displayCompletionRate());
        assertEquals("0.53", summary.displayCarbonKg());

        StatsRow paperRow = context.stats().byCategory().stream()
                .filter(row -> "教材教辅".equals(row.getLabel()))
                .findFirst().orElseThrow();
        assertEquals(1, paperRow.getTradedCount());
        assertEquals(527, paperRow.getCarbonSavedG());
    }

    @Test
    @DisplayName("同一用户不能对同一次流转重复评价")
    void review_twice_isRejected() {
        long itemId = context.items().publish(ownerId, paperBook(1500, 450)).getData();
        long requestId = context.flows().apply(itemId, requesterId, null).getData();
        context.flows().accept(requestId, ownerId);
        context.flows().complete(requestId, ownerId);

        assertTrue(context.reviews().submit(requestId, requesterId, 5, null).isOk());
        Result<Long> again = context.reviews().submit(requestId, requesterId, 1, "再评一次");
        assertFalse(again.isOk());
        assertEquals("BR-12", again.getCode());
        // 重复提交不会二次改动信用分
        assertEquals(104, context.userDao().findById(ownerId).orElseThrow().getCreditScore());
    }

    @Test
    @DisplayName("统计报表导出 CSV：含汇总、分类与材料三段，内容与库内数据一致")
    void exportCsv_containsSummaryAndGroupRows() throws Exception {
        long itemId = context.items().publish(ownerId, paperBook(1500, 450)).getData();
        long requestId = context.flows().apply(itemId, requesterId, "想要").getData();
        context.flows().accept(requestId, ownerId);
        context.flows().complete(requestId, ownerId);

        Path file = context.stats().exportCsv(tempDir.resolve("export"));
        assertTrue(Files.exists(file));
        String csv = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFF"), "CSV 需带 BOM，Excel 才不会乱码");
        assertTrue(csv.contains("已完成流转,1"));
        assertTrue(csv.contains("累计减排(kg),0.53"));
        assertTrue(csv.contains("分类,流转件数,减排(kg)"));
        assertTrue(csv.contains("教材教辅,1,0.53"));
        assertTrue(csv.contains("材料,流转件数,减排(kg)"));
        assertTrue(csv.contains("纸质,1,0.53"));
    }

    @Test
    @DisplayName("下架物品不进入检索结果，重新上架后恢复可见")
    void offShelf_hidesItemFromSearch() {
        long itemId = context.items().publish(ownerId, paperBook(1500, 450)).getData();
        assertEquals(1, context.items().search(SearchCondition.any()).size());

        assertTrue(context.items().offShelf(itemId, ownerId).isOk());
        assertTrue(context.items().search(SearchCondition.any()).isEmpty());
        assertEquals(0, context.stats().summary().getOnSaleItems());

        assertTrue(context.items().reOnSale(itemId, ownerId).isOk());
        assertEquals(1, context.items().search(SearchCondition.any()).size());
    }
}
