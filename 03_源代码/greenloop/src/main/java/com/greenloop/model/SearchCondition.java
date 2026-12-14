package com.greenloop.model;

/**
 * 物品检索条件（不可变）。
 *
 * <p>价格区间以“分”为单位；categoryId 为 0 表示不限分类；keyword 为空表示不按关键词过滤。</p>
 */
public final class SearchCondition {

    private final long categoryId;
    private final String keyword;
    private final long minPriceCents;
    private final long maxPriceCents;

    public SearchCondition(long categoryId, String keyword, long minPriceCents, long maxPriceCents) {
        if (minPriceCents < 0 || maxPriceCents < 0) {
            throw new com.greenloop.infra.ValidationException("价格区间", "价格不能为负数");
        }
        if (maxPriceCents < minPriceCents) {
            throw new com.greenloop.infra.ValidationException("价格区间", "最高价不能低于最低价");
        }
        this.categoryId = Math.max(0, categoryId);
        String k = keyword == null ? "" : keyword.trim();
        this.keyword = k.length() > 30 ? k.substring(0, 30) : k;
        this.minPriceCents = minPriceCents;
        this.maxPriceCents = maxPriceCents;
    }

    /** 不限条件的检索。 */
    public static SearchCondition any() {
        return new SearchCondition(0L, "", 0L, Long.MAX_VALUE);
    }

    public boolean hasKeyword() {
        return !keyword.isEmpty();
    }

    public boolean hasPriceRange() {
        return minPriceCents > 0 || maxPriceCents < Long.MAX_VALUE;
    }

    public long getCategoryId() {
        return categoryId;
    }

    public String getKeyword() {
        return keyword;
    }

    public long getMinPriceCents() {
        return minPriceCents;
    }

    public long getMaxPriceCents() {
        return maxPriceCents;
    }
}
