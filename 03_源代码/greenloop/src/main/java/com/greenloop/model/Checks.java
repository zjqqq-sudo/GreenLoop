package com.greenloop.model;

import com.greenloop.infra.ValidationException;

/** 实体内部使用的字段校验，集中在一处，避免每个构造器各写一套判断。 */
final class Checks {

    private Checks() {
    }

    static String text(String value, String field, int min, int max) {
        String v = value == null ? "" : value.trim();
        if (v.length() < min || v.length() > max) {
            throw new ValidationException(field,
                    field + " 长度必须在 " + min + "-" + max + " 之间，当前为 " + v.length() + " 个字符");
        }
        return v;
    }

    static long range(long value, String field, long min, long max) {
        if (value < min || value > max) {
            throw new ValidationException(field,
                    field + " 必须在 " + min + "-" + max + " 之间，当前为 " + value);
        }
        return value;
    }

    static int range(int value, String field, int min, int max) {
        if (value < min || value > max) {
            throw new ValidationException(field,
                    field + " 必须在 " + min + "-" + max + " 之间，当前为 " + value);
        }
        return value;
    }

    static <T> T notNull(T value, String field) {
        if (value == null) {
            throw new ValidationException(field, field + " 不能为空");
        }
        return value;
    }
}
