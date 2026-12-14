package com.greenloop.util;

import java.util.regex.Pattern;

import com.greenloop.infra.ValidationException;

/** 账号类输入的集中校验，规则与需求文档 BR-01 一致。 */
public final class Validator {

    private static final Pattern LOGIN_NAME = Pattern.compile("^[A-Za-z0-9_]{4,20}$");
    private static final Pattern HAS_LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern HAS_DIGIT = Pattern.compile("[0-9]");

    private Validator() {
    }

    public static String loginName(String value) {
        String v = value == null ? "" : value.trim();
        if (!LOGIN_NAME.matcher(v).matches()) {
            throw new ValidationException("登录名", "登录名需为 4-20 位字母、数字或下划线");
        }
        return v;
    }

    public static String password(String value) {
        String v = value == null ? "" : value;
        if (v.length() < 8 || v.length() > 32) {
            throw new ValidationException("密码", "密码长度需为 8-32 位");
        }
        if (!HAS_LETTER.matcher(v).find() || !HAS_DIGIT.matcher(v).find()) {
            throw new ValidationException("密码", "密码必须同时包含字母与数字");
        }
        return v;
    }

    public static String nickName(String value) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty() || v.length() > 20) {
            throw new ValidationException("昵称", "昵称需为 1-20 个字符");
        }
        return v;
    }
}
