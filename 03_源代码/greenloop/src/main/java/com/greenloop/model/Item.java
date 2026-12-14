package com.greenloop.model;

import com.greenloop.infra.AuthException;
import com.greenloop.infra.BusinessRuleException;
import com.greenloop.infra.ValidationException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 物品实体（不可变快照）。
 *
 * <p>表示不变性：标题 1-60 字；描述不超过 500 字；价格 0-9 999 900 分；
 * 成色 1-5；重量 1-20 000 克；标签去重且不超过 5 个；状态只能是四种之一。
 * 「已锁定必然对应一条已同意申请」属于外部不变性，由流转模块在事务内维护。</p>
 */
public final class Item {

    /** 复用折算系数 η：按生产阶段排放的一定比例计为节约。 */
    public static final double REUSE_RATIO = 0.90;

    private final long id;
    private final long ownerId;
    private final long categoryId;
    private final String title;
    private final String description;
    private final long priceCents;
    private final int conditionLevel;
    private final int weightG;
    private final Material material;
    private final List<String> tags;
    private final String imagePath;
    private final ItemStatus status;
    private final int tradeCount;
    private final LocalDateTime publishAt;
    private final LocalDateTime updateAt;

    private Item(long id, long ownerId, long categoryId, String title, String description,
                 long priceCents, int conditionLevel, int weightG, Material material,
                 List<String> tags, String imagePath, ItemStatus status, int tradeCount,
                 LocalDateTime publishAt, LocalDateTime updateAt) {
        if (ownerId <= 0) {
            throw new ValidationException("发布者", "发布者无效");
        }
        if (categoryId <= 0) {
            throw new ValidationException("分类", "请选择物品分类");
        }
        this.id = id;
        this.ownerId = ownerId;
        this.categoryId = categoryId;
        this.title = Checks.text(title, "标题", ItemForm.TITLE_MIN, ItemForm.TITLE_MAX);
        this.description = description == null ? "" : description.trim();
        if (this.description.length() > ItemForm.DESC_MAX) {
            throw new ValidationException("描述", "描述不能超过 " + ItemForm.DESC_MAX + " 字");
        }
        this.priceCents = Checks.range(priceCents, "价格", 0, ItemForm.PRICE_MAX_CENTS);
        this.conditionLevel = Checks.range(conditionLevel, "成色", 1, 5);
        this.weightG = Checks.range(weightG, "重量", ItemForm.WEIGHT_MIN_G, ItemForm.WEIGHT_MAX_G);
        this.material = Checks.notNull(material, "材料");
        this.tags = tags == null ? List.of() : List.copyOf(tags);
        this.imagePath = imagePath;
        this.status = Checks.notNull(status, "物品状态");
        this.tradeCount = Math.max(0, tradeCount);
        this.publishAt = Checks.notNull(publishAt, "发布时间");
        this.updateAt = Checks.notNull(updateAt, "更新时间");
    }

    /** 由表单创建一件新物品，初始状态为在架、流转次数为 0。 */
    public static Item create(long ownerId, ItemForm form, LocalDateTime now) {
        return new Item(0L, ownerId, form.getCategoryId(), form.getTitle(), form.getDescription(),
                form.getPriceCents(), form.getConditionLevel(), form.getWeightG(),
                form.getMaterial(), form.getTags(), form.getImagePath(),
                ItemStatus.ON_SALE, 0, now, now);
    }

    /** 从数据库记录还原，保留主键与状态。 */
    public static Item fromStorage(long id, long ownerId, long categoryId, String title,
                                   String description, long priceCents, int conditionLevel,
                                   int weightG, Material material, List<String> tags,
                                   String imagePath, ItemStatus status, int tradeCount,
                                   LocalDateTime publishAt, LocalDateTime updateAt) {
        return new Item(id, ownerId, categoryId, title, description, priceCents, conditionLevel,
                weightG, material, tags, imagePath, status, tradeCount, publishAt, updateAt);
    }

    public long getId() {
        return id;
    }

    public long getOwnerId() {
        return ownerId;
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

    /** 返回不可变副本，调用方无法通过修改返回值影响实体内部状态。 */
    public List<String> getTags() {
        return List.copyOf(tags);
    }

    public String getImagePath() {
        return imagePath;
    }

    public ItemStatus getStatus() {
        return status;
    }

    public int getTradeCount() {
        return tradeCount;
    }

    public LocalDateTime getPublishAt() {
        return publishAt;
    }

    public LocalDateTime getUpdateAt() {
        return updateAt;
    }

    public boolean isOnSale() {
        return status == ItemStatus.ON_SALE;
    }

    public boolean isLocked() {
        return status == ItemStatus.LOCKED;
    }

    public boolean isTraded() {
        return status == ItemStatus.TRADED;
    }

    public boolean isOffShelf() {
        return status == ItemStatus.OFF_SHELF;
    }

    /** 只有状态为在架时，发布者才可以修改内容。 */
    public boolean canEdit() {
        return status == ItemStatus.ON_SALE;
    }

    public void requireOwner(long operatorId) {
        if (operatorId != ownerId) {
            throw new AuthException("只能操作自己发布的物品");
        }
    }

    /**
     * 估算一次流转可节约的二氧化碳，单位为克。
     *
     * <p>计算口径：重量（千克）× 材料排放因子 × 复用系数，四舍五入到整克。</p>
     */
    public int carbonSavedGrams() {
        double grams = weightG * material.factor() * REUSE_RATIO;
        return (int) Math.round(grams);
    }

    /** 以千克展示的减排量，保留两位小数。 */
    public String displayCarbonSavedKg() {
        return String.format("%.2f", carbonSavedGrams() / 1000.0);
    }

    public String displayPrice() {
        return String.format("%.2f 元", priceCents / 100.0);
    }

    /** 变更状态，非法转移直接拒绝；返回新对象，不修改自身。 */
    public Item withStatus(ItemStatus target, LocalDateTime now) {
        if (target == null) {
            throw new ValidationException("状态", "目标状态不能为空");
        }
        if (target == status) {
            return this;
        }
        boolean legal;
        switch (status) {
            case ON_SALE:
                legal = target == ItemStatus.LOCKED || target == ItemStatus.OFF_SHELF;
                break;
            case LOCKED:
                legal = target == ItemStatus.TRADED || target == ItemStatus.ON_SALE;
                break;
            case OFF_SHELF:
                legal = target == ItemStatus.ON_SALE;
                break;
            default:
                legal = false;
                break;
        }
        if (!legal) {
            throw new BusinessRuleException("BR-09",
                    "物品当前为「" + status.label() + "」，不能变更为「" + target.label() + "」");
        }
        int newTradeCount = target == ItemStatus.TRADED ? tradeCount + 1 : tradeCount;
        return new Item(id, ownerId, categoryId, title, description, priceCents, conditionLevel,
                weightG, material, tags, imagePath, target, newTradeCount, publishAt, now);
    }

    /** 用表单内容替换可编辑字段，状态与发布时间保持不变。 */
    public Item withForm(ItemForm form, LocalDateTime now) {
        return new Item(id, ownerId, form.getCategoryId(), form.getTitle(), form.getDescription(),
                form.getPriceCents(), form.getConditionLevel(), form.getWeightG(),
                form.getMaterial(), form.getTags(), form.getImagePath(), status, tradeCount,
                publishAt, now);
    }
}
