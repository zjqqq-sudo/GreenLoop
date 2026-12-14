package com.greenloop.model;

/** 用户角色。管理员可执行学生的全部用例，反之不成立。 */
public enum Role {
    STUDENT, ADMIN;

    public static Role of(String text) {
        if (text == null) {
            throw new IllegalArgumentException("role 不能为空");
        }
        for (Role r : values()) {
            if (r.name().equalsIgnoreCase(text.trim())) {
                return r;
            }
        }
        throw new IllegalArgumentException("未知角色: " + text);
    }
}
