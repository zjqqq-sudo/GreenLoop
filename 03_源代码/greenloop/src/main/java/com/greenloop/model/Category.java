package com.greenloop.model;

/** 物品分类。停用后不可再被选择，但既有物品保留原分类。 */
public final class Category {
    private final long id;
    private final String name;
    private final int sortNo;
    private final boolean enabled;

    public Category(long id, String name, int sortNo, boolean enabled) {
        this.id = id;
        this.name = name == null ? "" : name.trim();
        this.sortNo = sortNo;
        this.enabled = enabled;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getSortNo() {
        return sortNo;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
