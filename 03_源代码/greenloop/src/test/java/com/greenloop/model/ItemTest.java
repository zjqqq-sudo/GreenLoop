package com.greenloop.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.greenloop.infra.BusinessRuleException;

class ItemTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 20, 9, 30);

    private Item item(int weightG, Material material) {
        ItemForm form = new ItemForm(1, "测试物品", "", 500, 3, weightG, material,
                List.of("标签"), null);
        return Item.create(201L, form, NOW);
    }

    @Test
    @DisplayName("450 克教材按 1.30 因子与 0.9 复用系数折算为 0.53 千克")
    void carbonSavedGrams_paperTextbook() {
        Item textbook = item(450, Material.PAPER);
        assertEquals(527, textbook.carbonSavedGrams());
        assertEquals("0.53", textbook.displayCarbonSavedKg());
    }

    @Test
    @DisplayName("480 克平板按 8.00 因子折算为 3.46 千克")
    void carbonSavedGrams_tablet() {
        assertEquals("3.46", item(480, Material.ELECTRONIC).displayCarbonSavedKg());
    }

    @Test
    @DisplayName("90 克金属球拍折算为 0.28 千克")
    void carbonSavedGrams_metalRacket() {
        assertEquals("0.28", item(90, Material.METAL).displayCarbonSavedKg());
    }

    @Test
    @DisplayName("价格按分存储、按元展示，不做浮点累加")
    void displayPrice_formatsFromCents() {
        ItemForm form = new ItemForm(1, "台灯", "", 1250, 4, 700, Material.PLASTIC, List.of(), null);
        assertEquals("12.50 元", Item.create(201L, form, NOW).displayPrice());
        assertEquals(1250, Item.create(201L, form, NOW).getPriceCents());
    }

    @Test
    @DisplayName("getTags 返回不可变副本，外部修改不影响实体")
    void getTags_defensiveCopy() {
        List<String> raw = new ArrayList<>();
        raw.add("原始");
        ItemForm form = new ItemForm(1, "台灯", "", 100, 3, 700, Material.PLASTIC, raw, null);
        Item created = Item.create(201L, form, NOW);
        raw.add("偷偷添加");
        assertEquals(List.of("原始"), created.getTags());
        assertThrows(UnsupportedOperationException.class, () -> created.getTags().add("x"));
    }

    @Test
    @DisplayName("非法状态转移被拒绝，例如已流转不能再回到在架")
    void withStatus_illegalTransition_throws() {
        Item traded = item(500, Material.METAL)
                .withStatus(ItemStatus.LOCKED, NOW)
                .withStatus(ItemStatus.TRADED, NOW);
        assertThrows(BusinessRuleException.class,
                () -> traded.withStatus(ItemStatus.ON_SALE, NOW));
    }

    @Test
    @DisplayName("完成流转后流转次数加一，发布时间保持不变")
    void withStatus_traded_incrementsTradeCount() {
        Item traded = item(500, Material.METAL)
                .withStatus(ItemStatus.LOCKED, NOW)
                .withStatus(ItemStatus.TRADED, NOW.plusDays(1));
        assertEquals(1, traded.getTradeCount());
        assertEquals(NOW, traded.getPublishAt());
        assertTrue(traded.isTraded());
    }

    @Test
    @DisplayName("重量越界时构造即失败")
    void create_invalidWeight_throws() {
        assertThrows(RuntimeException.class, () -> item(0, Material.METAL));
        assertThrows(RuntimeException.class, () -> item(20_001, Material.METAL));
    }
}
