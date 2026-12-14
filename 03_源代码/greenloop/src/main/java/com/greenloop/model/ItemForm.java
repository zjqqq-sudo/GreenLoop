package com.greenloop.model;

import com.greenloop.infra.ValidationException;

import java.util.ArrayList;
import java.util.List;

/**
 * 发布或修改物品时跨层传递的表单快照。
 *
 * <p>构造即校验，非法输入在进入业务层之前就被拒绝，
 * 因此服务层拿到的对象一定是满足前置条件的。</p>
 */
public final class ItemForm {

    public static final int TITLE_MIN = 1;
    public static final int TITLE_MAX = 60;
    public static final int DESC_MAX = 500;
    public static final long PRICE_MAX_CENTS = 9_999_900L;
    public static final int WEIGHT_MIN_G = 1;
    public static final int WEIGHT_MAX_G = 20_000;
    public static final int MAX_TAGS = 5;
    public static final int TAG_MAX_LEN = 12;

    private final long categoryId;
    private final String title;
    private final String description;
    private final long priceCents;
    private final int conditionLevel;
    private final int weightG;
    private final Material material;
    private final List<String> tags;
    private final String imagePath;

    public ItemForm(long categoryId, String title, String description, long priceCents,
                    int conditionLevel, int weightG, Material material,
                    List<String> tags, String imagePath) {
        if (categoryId <= 0) {
            throw new ValidationException("分类", "请选择物品分类");
        }
        this.categoryId = categoryId;
        this.title = Checks.text(title, "标题", TITLE_MIN, TITLE_MAX);
        this.description = description == null ? "" : description.trim();
        if (this.description.length() > DESC_MAX) {
            throw new ValidationException("描述", "描述不能超过 " + DESC_MAX + " 字");
        }
        this.priceCents = Checks.range(priceCents, "价格", 0, PRICE_MAX_CENTS);
        this.conditionLevel = Checks.range(conditionLevel, "成色", 1, 5);
        this.weightG = Checks.range(weightG, "重量", WEIGHT_MIN_G, WEIGHT_MAX_G);
        this.material = Checks.notNull(material, "材料");
        this.tags = normalizeTags(tags);
        this.imagePath = imagePath == null || imagePath.isBlank() ? null : imagePath.trim();
    }

    private static List<String> normalizeTags(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> cleaned = new ArrayList<>();
        for (String t : raw) {
            if (t == null) {
                continue;
            }
            String v = t.trim();
            if (v.isEmpty()) {
                continue;
            }
            if (v.length() > TAG_MAX_LEN) {
                throw new ValidationException("标签", "单个标签不能超过 " + TAG_MAX_LEN + " 个字符");
            }
            if (!cleaned.contains(v)) {
                cleaned.add(v);
            }
        }
        if (cleaned.size() > MAX_TAGS) {
            throw new ValidationException("标签", "标签最多 " + MAX_TAGS + " 个");
        }
        return List.copyOf(cleaned);
    }

    public long getCategoryId() {
        return categoryId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public long getPriceCents() {
        return priceCents;
    }

    public int getConditionLevel() {
        return conditionLevel;
    }

    public int getWeightG() {
        return weightG;
    }

    public Material getMaterial() {
        return material;
    }

    public List<String> getTags() {
        return tags;
    }

    public String getImagePath() {
        return imagePath;
    }
}
