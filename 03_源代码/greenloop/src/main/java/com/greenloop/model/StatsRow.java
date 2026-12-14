package com.greenloop.model;

/** 统计报表中的一行：分组名称、流转件数、减排克数。 */
public final class StatsRow {

    private final String label;
    private final int tradedCount;
    private final long carbonSavedG;

    public StatsRow(String label, int tradedCount, long carbonSavedG) {
        this.label = label == null ? "" : label;
        this.tradedCount = tradedCount;
        this.carbonSavedG = carbonSavedG;
    }

    public String getLabel() {
        return label;
    }

    public int getTradedCount() {
        return tradedCount;
    }

    public long getCarbonSavedG() {
        return carbonSavedG;
    }

    public String displayCarbonKg() {
        return String.format("%.2f", carbonSavedG / 1000.0);
    }
}
