package com.greenloop.model;

/**
 * 流转申请状态机。
 *
 * <pre>
 * PENDING ──同意──> ACCEPTED ──交付完成──> COMPLETED
 *    │                  │
 *    ├──拒绝──> REJECTED └──物品无可交付，回到 ON_SALE（物品侧）
 *    ├──撤回──> CANCELLED
 *    └──超时──> EXPIRED
 * </pre>
 */
public enum FlowStatus {
    PENDING("待回应"),
    ACCEPTED("已同意"),
    COMPLETED("已完成"),
    REJECTED("已拒绝"),
    CANCELLED("已撤回"),
    EXPIRED("已过期");

    private final String label;

    FlowStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** 进行中的状态：同一物品与同一求物者只允许一条。 */
    public boolean isActive() {
        return this == PENDING || this == ACCEPTED;
    }

    public static FlowStatus of(String text) {
        if (text == null) {
            throw new IllegalArgumentException("流转状态不能为空");
        }
        for (FlowStatus s : values()) {
            if (s.name().equalsIgnoreCase(text.trim())) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知流转状态: " + text);
    }
}
