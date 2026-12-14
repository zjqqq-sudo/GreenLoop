package com.greenloop.util;

/** 错误码常量，集中定义避免各处手写字符串。 */
public final class ErrorCode {

    public static final String AUTH_FAILED = "AUTH_FAILED";
    public static final String AUTH_DISABLED = "AUTH_DISABLED";
    public static final String NAME_TAKEN = "NAME_TAKEN";
    public static final String WEAK_PASSWORD = "WEAK_PASSWORD";
    public static final String ITEM_NOT_FOUND = "ITEM_NOT_FOUND";
    public static final String CATEGORY_INVALID = "CATEGORY_INVALID";
    public static final String ITEM_STATE_INVALID = "ITEM_STATE_INVALID";

    private ErrorCode() {
    }
}
