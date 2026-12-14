package com.greenloop.model;

/** 物品状态：在架、已同意待交付（锁定）、已流转、已下架。 */
public enum ItemStatus {
    ON_SALE("在架"),
    LOCKED("已锁定"),
    TRADED("已流转"),
    OFF_SHELF("已下架");

    private final String label;

    ItemStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ItemStatus of(String text) {
        for (ItemStatus s : values()) {
            if (s.name().equalsIgnoreCase(String.valueOf(text).trim())) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知物品状态: " + text);
    }
}
