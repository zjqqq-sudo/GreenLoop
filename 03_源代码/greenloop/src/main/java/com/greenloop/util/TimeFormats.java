package com.greenloop.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 时间格式统一入口：库中存 yyyy-MM-dd HH:mm:ss，内存用 LocalDateTime。 */
public final class TimeFormats {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private TimeFormats() {
    }

    public static String format(LocalDateTime time) {
        return time == null ? null : FORMATTER.format(time);
    }

    public static LocalDateTime parse(String text) {
        return text == null || text.isBlank() ? null : LocalDateTime.parse(text, FORMATTER);
    }
}
