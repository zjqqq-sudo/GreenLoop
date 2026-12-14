package com.greenloop.model;

/**
 * 物品材料与默认排放因子（kgCO2e/kg）。
 * 因子取值为课程统一口径，只用于本系统的减排估算，不作为碳资产计量依据。
 */
public enum Material {
    PAPER("纸质", 1.30),
    PLASTIC("塑料", 2.00),
    METAL("金属", 3.50),
    FABRIC("织物", 2.80),
    ELECTRONIC("电子", 8.00),
    OTHER("其他", 2.50);

    private final String label;
    private final double factor;

    Material(String label, double factor) {
        this.label = label;
        this.factor = factor;
    }

    public String label() {
        return label;
    }

    public double factor() {
        return factor;
    }

    public static Material of(String text) {
        for (Material m : values()) {
            if (m.name().equalsIgnoreCase(String.valueOf(text).trim())) {
                return m;
            }
        }
        throw new IllegalArgumentException("未知材料: " + text);
    }
}
