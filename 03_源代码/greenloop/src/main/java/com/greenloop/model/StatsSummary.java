package com.greenloop.model;

/** 全平台统计汇总（不可变）。 */
public final class StatsSummary {

    private final int totalItems;
    private final int onSaleItems;
    private final int tradedItems;
    private final int offShelfItems;
    private final int totalUsers;
    private final int totalRequests;
    private final int completedRequests;
    private final long totalCarbonG;
    private final int totalFavorites;

    public StatsSummary(int totalItems, int onSaleItems, int tradedItems, int offShelfItems,
                        int totalUsers, int totalRequests, int completedRequests,
                        long totalCarbonG, int totalFavorites) {
        this.totalItems = totalItems;
        this.onSaleItems = onSaleItems;
        this.tradedItems = tradedItems;
        this.offShelfItems = offShelfItems;
        this.totalUsers = totalUsers;
        this.totalRequests = totalRequests;
        this.completedRequests = completedRequests;
        this.totalCarbonG = totalCarbonG;
        this.totalFavorites = totalFavorites;
    }

    public int getTotalItems() {
        return totalItems;
    }

    public int getOnSaleItems() {
        return onSaleItems;
    }

    public int getTradedItems() {
        return tradedItems;
    }

    public int getOffShelfItems() {
        return offShelfItems;
    }

    public int getTotalUsers() {
        return totalUsers;
    }

    public int getTotalRequests() {
        return totalRequests;
    }

    public int getCompletedRequests() {
        return completedRequests;
    }

    public long getTotalCarbonG() {
        return totalCarbonG;
    }

    public int getTotalFavorites() {
        return totalFavorites;
    }

    public String displayCarbonKg() {
        return String.format("%.2f", totalCarbonG / 1000.0);
    }

    /** 流转完成率，0-100，保留一位小数。 */
    public String displayCompletionRate() {
        if (totalRequests == 0) {
            return "0.0";
        }
        return String.format("%.1f", completedRequests * 100.0 / totalRequests);
    }
}
