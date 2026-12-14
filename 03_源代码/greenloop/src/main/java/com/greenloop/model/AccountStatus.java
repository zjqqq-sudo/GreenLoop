package com.greenloop.model;

/** 账号状态。DISABLED 后不可登录，也不可执行写操作。 */
public enum AccountStatus {
    ACTIVE, DISABLED;

    public static AccountStatus of(String text) {
        if (text == null) {
            throw new IllegalArgumentException("status 不能为空");
        }
        String v = text.trim().toUpperCase();
        if ("ACTIVE".equals(v)) {
            return ACTIVE;
        }
        if ("DISABLED".equals(v)) {
            return DISABLED;
        }
        throw new IllegalArgumentException("未知账号状态: " + text);
    }
}
