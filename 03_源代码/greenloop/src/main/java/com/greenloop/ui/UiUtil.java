package com.greenloop.ui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Window;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;

import com.greenloop.infra.AppException;

/** 界面通用工具：消息框、格式化和异常提示。 */
public final class UiUtil {

    private static final DateTimeFormatter MINUTE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private UiUtil() {
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "提示", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "操作未完成", JOptionPane.WARNING_MESSAGE);
    }

    public static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "请确认",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    /** 单行输入，取消返回 null。 */
    public static String ask(Component parent, String title, String message) {
        return JOptionPane.showInputDialog(parent, message, title, JOptionPane.PLAIN_MESSAGE);
    }

    /** 统一异常处理：业务异常展示中文提示，其余异常展示类型与消息，便于排查。 */
    public static void handle(Component parent, Throwable t) {
        if (t instanceof AppException) {
            error(parent, t.getMessage());
            return;
        }
        String message = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        error(parent, "系统异常：" + message);
    }

    public static void center(Window window) {
        window.setLocationRelativeTo(null);
    }

    public static String money(long cents) {
        return String.format("%.2f 元", cents / 100.0);
    }

    /** 元字符串转分，非法输入抛 IllegalArgumentException。 */
    public static long toCents(String yuan) {
        String text = yuan == null ? "" : yuan.trim();
        if (text.isEmpty()) {
            return 0L;
        }
        return Math.round(Double.parseDouble(text) * 100);
    }

    public static String time(LocalDateTime time) {
        return time == null ? "-" : MINUTE.format(time);
    }

    public static String safe(String value) {
        return value == null || value.trim().isEmpty() ? "-" : value.trim();
    }

    public static JScrollPane scroll(Component view) {
        JScrollPane pane = new JScrollPane(view);
        pane.setBorder(null);
        pane.getViewport().setBackground(Theme.CARD);
        pane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        return pane;
    }

    public static JTextArea textArea(int rows) {
        JTextArea area = new JTextArea(rows, 20);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(Theme.font(java.awt.Font.PLAIN, 13));
        area.setForeground(Theme.TEXT);
        area.setBackground(java.awt.Color.WHITE);
        area.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(Theme.BORDER, 1, true),
                new javax.swing.border.EmptyBorder(6, 8, 6, 8)));
        return area;
    }

    public static Dimension size(int width, int height) {
        return new Dimension(width, height);
    }
}
