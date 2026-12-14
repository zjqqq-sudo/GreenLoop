package com.greenloop.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;

/**
 * 界面主题：莫兰迪浅蓝配色、圆角卡片与扁平按钮。
 *
 * <p>全局外观只在启动时安装一次；各面板通过本类取色与取组件，避免样式散落在各处。</p>
 */
public final class Theme {

    public static final Color BG = new Color(0xF3F6FA);
    public static final Color CARD = new Color(0xFFFFFF);
    public static final Color PRIMARY = new Color(0x6E93B8);
    public static final Color PRIMARY_DARK = new Color(0x4F769A);
    public static final Color PRIMARY_LIGHT = new Color(0xE7EEF6);
    public static final Color ACCENT = new Color(0xA9C1D6);
    public static final Color TEXT = new Color(0x2E3944);
    public static final Color MUTED = new Color(0x7C8894);
    public static final Color BORDER = new Color(0xDCE4ED);
    public static final Color ZEBRA = new Color(0xF8FAFD);
    public static final Color ROW_HOVER = new Color(0xEFF5FB);
    public static final Color SUCCESS = new Color(0x5F8F70);
    public static final Color WARN = new Color(0xB98B3E);
    public static final Color DANGER = new Color(0xAE6464);
    public static final Color HEADER_BG = new Color(0xEDF2F8);

    private static String FONT_NAME = pickFontName();
    private static boolean installed;

    private Theme() {
    }

    /** 优先使用雅黑，缺失时退回系统无衬线字体，避免中文回落到宋体。 */
    private static String pickFontName() {
        String[] candidates = {"Microsoft YaHei UI", "Microsoft YaHei", "微软雅黑",
                "PingFang SC", "Source Han Sans SC", "Noto Sans CJK SC"};
        java.util.Set<String> families = new java.util.HashSet<>(java.util.Arrays.asList(
                java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getAvailableFontFamilyNames()));
        for (String candidate : candidates) {
            if (families.contains(candidate)) {
                return candidate;
            }
        }
        return Font.SANS_SERIF;
    }

    /** 安装全局字体与控件默认色，必须在创建任何窗口前调用。 */
    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // 系统外观不可用时保留默认外观，不影响功能
        }
        Font base = font(Font.PLAIN, 13);
        String[] keys = {"Label", "Button", "TextField", "PasswordField", "TextArea", "ComboBox",
                "CheckBox", "RadioButton", "Table", "TableHeader", "List", "Spinner", "TabbedPane",
                "Menu", "MenuItem", "OptionPane", "ToolTip", "FormattedTextField"};
        for (String key : keys) {
            UIManager.put(key + ".font", base);
        }
        UIManager.put("Panel.background", BG);
        UIManager.put("OptionPane.background", CARD);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("Table.showGrid", Boolean.FALSE);
        UIManager.put("Table.intercellSpacing", new Dimension(0, 0));
        UIManager.put("Table.selectionBackground", PRIMARY_LIGHT);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.background", CARD);
        UIManager.put("Table.focusCellHighlightBorder",
                BorderFactory.createLineBorder(PRIMARY, 1));
        UIManager.put("ScrollPane.border", new EmptyBorder(0, 0, 0, 0));
        UIManager.put("TabbedPane.selected", CARD);
        UIManager.put("TabbedPane.contentBorderInsets", new java.awt.Insets(8, 0, 0, 0));
    }

    public static Font font(int style, int size) {
        return new Font(FONT_NAME, style, size);
    }

    public static JLabel title(String text, int size) {
        JLabel label = new JLabel(text);
        label.setFont(font(Font.BOLD, size));
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel sectionTitle(String text) {
        return title(text, 15);
    }

    public static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setFont(font(Font.PLAIN, 12));
        label.setForeground(MUTED);
        return label;
    }

    public static JLabel body(String text) {
        JLabel label = new JLabel(text);
        label.setFont(font(Font.PLAIN, 13));
        label.setForeground(TEXT);
        return label;
    }

    /** 白底圆角卡片容器。 */
    public static JPanel card(LayoutManager layout) {
        RoundedPanel panel = new RoundedPanel(14, CARD);
        panel.setLayout(layout == null ? new BorderLayout() : layout);
        panel.setBorder(new EmptyBorder(16, 18, 16, 18));
        return panel;
    }

    public static JPanel card(LayoutManager layout, Color bg) {
        RoundedPanel panel = new RoundedPanel(14, bg);
        panel.setLayout(layout == null ? new BorderLayout() : layout);
        panel.setBorder(new EmptyBorder(16, 18, 16, 18));
        return panel;
    }

    public static JButton primary(String text) {
        return new RoundButton(text, PRIMARY, Color.WHITE, PRIMARY_DARK);
    }

    public static JButton secondary(String text) {
        return new RoundButton(text, PRIMARY_LIGHT, PRIMARY_DARK, new Color(0xD8E4F0));
    }

    public static JButton danger(String text) {
        return new RoundButton(text, new Color(0xF6E8E8), DANGER, new Color(0xEED6D6));
    }

    public static JButton success(String text) {
        return new RoundButton(text, new Color(0xE7F1EA), SUCCESS, new Color(0xD5E7DB));
    }

    public static JButton ghost(String text) {
        return new RoundButton(text, new Color(0, 0, 0, 0), MUTED, new Color(0xEDF1F6));
    }

    /** 状态徽标：浅底深字，圆角。 */
    public static JLabel pill(String text, Color fg, Color bg) {
        return new PillLabel(text, fg, bg);
    }

    /** 数字指标卡：大号数值 + 说明文字。 */
    public static JPanel metric(String value, String caption) {
        JPanel panel = card(new BorderLayout());
        JLabel valueLabel = new JLabel(value);
        valueLabel.setFont(font(Font.BOLD, 26));
        valueLabel.setForeground(PRIMARY_DARK);
        JLabel captionLabel = muted(caption);
        panel.add(valueLabel, BorderLayout.NORTH);
        panel.add(captionLabel, BorderLayout.SOUTH);
        return panel;
    }

    public static JTextField textField(int columns) {
        JTextField field = new JTextField(columns);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                new EmptyBorder(6, 8, 6, 8)));
        field.setBackground(Color.WHITE);
        field.setForeground(TEXT);
        return field;
    }

    public static JPasswordField passwordField(int columns) {
        JPasswordField field = new JPasswordField(columns);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                new EmptyBorder(6, 8, 6, 8)));
        field.setBackground(Color.WHITE);
        field.setForeground(TEXT);
        return field;
    }

    public static <T> JComboBox<T> combo(T[] items) {
        JComboBox<T> box = new JComboBox<>(items);
        box.setBackground(Color.WHITE);
        box.setForeground(TEXT);
        box.setBorder(BorderFactory.createLineBorder(BORDER, 1, true));
        return box;
    }

    /** 表头浅灰蓝、行高 36、隔行浅底、悬停高亮，单元格左右留白 16 像素。 */
    public static void styleTable(JTable table) {
        table.setRowHeight(36);
        table.setBackground(CARD);
        table.setForeground(TEXT);
        table.setGridColor(new Color(0xEEF2F7));
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(PRIMARY_LIGHT);
        table.setSelectionForeground(TEXT);
        table.setFont(font(Font.PLAIN, 13));
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(0, 38));
        header.setBackground(HEADER_BG);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));
        header.setDefaultRenderer(new HeaderRenderer());

        table.setDefaultRenderer(Object.class, new ZebraRenderer(false));
        table.setDefaultRenderer(Number.class, new ZebraRenderer(false));
        installRowHover(table);
    }

    /** 鼠标移动时高亮所在行，让表格有跟随感。 */
    private static void installRowHover(JTable table) {
        table.putClientProperty(ROW_HOVER_KEY, -1);
        table.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                Object old = table.getClientProperty(ROW_HOVER_KEY);
                if (!(old instanceof Integer) || (Integer) old != row) {
                    table.putClientProperty(ROW_HOVER_KEY, row);
                    table.repaint();
                }
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                table.putClientProperty(ROW_HOVER_KEY, -1);
                table.repaint();
            }
        });
    }

    private static final String ROW_HOVER_KEY = "greenloop.hoverRow";

    /** 批量设置列宽，并给出合理的最小宽度，避免文字被压成省略号。 */
    public static void columnWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length; i++) {
            if (i >= table.getColumnModel().getColumnCount()) {
                break;
            }
            javax.swing.table.TableColumn column = table.getColumnModel().getColumn(i);
            column.setPreferredWidth(widths[i]);
            column.setMinWidth(Math.max(40, widths[i] - 20));
        }
    }

    /** 表头渲染：浅底、左对齐、加大左右留白。 */
    private static final class HeaderRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, selected,
                    focused, row, column);
            label.setOpaque(true);
            label.setBackground(HEADER_BG);
            label.setForeground(new Color(0x5A6874));
            label.setFont(font(Font.BOLD, 12));
            label.setBorder(new EmptyBorder(0, 16, 0, 16));
            label.setHorizontalAlignment(SwingConstants.LEFT);
            return label;
        }
    }

    /** 数据行渲染：隔行底色 + 悬停底色 + 选中底色，可选按业务状态着色。 */
    private static final class ZebraRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final boolean highlightStatus;

        ZebraRenderer(boolean highlightStatus) {
            this.highlightStatus = highlightStatus;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, selected,
                    focused, row, column);
            label.setOpaque(true);
            int modelRow = table.convertRowIndexToModel(row);
            Object hover = table.getClientProperty(ROW_HOVER_KEY);
            boolean hovered = hover instanceof Integer && (Integer) hover == row;
            if (selected) {
                label.setBackground(PRIMARY_LIGHT);
            } else if (hovered) {
                label.setBackground(ROW_HOVER);
            } else {
                label.setBackground(modelRow % 2 == 0 ? CARD : ZEBRA);
            }
            String text = value == null ? "" : value.toString();
            if (highlightStatus) {
                label.setForeground(statusColor(text));
                label.setFont(font(Font.BOLD, 12));
            } else {
                label.setForeground(TEXT);
                label.setFont(font(Font.PLAIN, 13));
            }
            label.setBorder(new EmptyBorder(0, 16, 0, 16));
            return label;
        }
    }

    /** 依据业务状态文字取颜色。 */
    public static Color statusColor(String label) {        if (label == null) {
            return MUTED;
        }
        if (label.contains("在架") || label.contains("已完成") || label.contains("ACTIVE")) {
            return SUCCESS;
        }
        if (label.contains("锁定") || label.contains("已同意") || label.contains("待回应")) {
            return WARN;
        }
        if (label.contains("下架") || label.contains("拒绝") || label.contains("撤回")
                || label.contains("停用") || label.contains("过期")) {
            return DANGER;
        }
        return PRIMARY_DARK;
    }

    /** 状态列专用渲染器：在隔行底色基础上按状态着色并加粗。 */
    public static javax.swing.table.TableCellRenderer statusRenderer() {
        return new ZebraRenderer(true);
    }

    /** 圆角背景容器。 */
    public static class RoundedPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final int radius;
        private final Color fill;

        public RoundedPanel(int radius, Color fill) {
            this.radius = radius;
            this.fill = fill;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            g2.setColor(BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 无边框圆角按钮，带悬停色。填充色以 fill 为准，不受外观默认背景色干扰。 */
    public static class RoundButton extends JButton {
        private static final long serialVersionUID = 1L;
        private Color fill;
        private final Color hover;
        private final int radius = 10;
        private boolean hovered;

        public RoundButton(String text, Color fill, Color foreground, Color hover) {
            super(text);
            this.fill = fill;
            this.hover = hover;
            setForeground(foreground);
            setFont(font(Font.PLAIN, 13));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(8, 16, 8, 16));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        /** 切换填充色（分段选择器等场景用于表达选中态）。 */
        public void setFill(Color color) {
            this.fill = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg;
            if (!isEnabled()) {
                bg = new Color(0xEDF0F4);
            } else if (hovered && hover != null) {
                bg = hover;
            } else {
                bg = fill == null ? new Color(0xEDF1F6) : fill;
            }
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
            if (!isEnabled()) {
                g2.setStroke(new BasicStroke(1f));
                g2.setColor(BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 圆角文字徽标。 */
    public static class PillLabel extends JLabel {
        private static final long serialVersionUID = 1L;
        private final Color bg;

        public PillLabel(String text, Color fg, Color bg) {
            super(text, SwingConstants.CENTER);
            this.bg = bg;
            setForeground(fg);
            setFont(font(Font.BOLD, 12));
            setBorder(new EmptyBorder(3, 10, 3, 10));
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 统一的字段行：上方说明文字，下方输入控件。 */
    public static JPanel field(String caption, JComponent input) {
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.setOpaque(false);
        JLabel label = new JLabel(caption);
        label.setFont(font(Font.PLAIN, 12));
        label.setForeground(MUTED);
        panel.add(label, BorderLayout.NORTH);
        panel.add(input, BorderLayout.CENTER);
        return panel;
    }

    /** 只读信息行：左侧说明，右侧值。按字体度量给出足够宽度，避免长文本被截断。 */
    public static JPanel infoRow(String caption, String value) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(4, 0, 4, 0));
        panel.add(muted(caption), BorderLayout.WEST);
        JLabel valueLabel = body(value);
        valueLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        // 右侧留 6px：右对齐时末位字符的字形会略微超出字符步进宽度，
        // 贴边绘制会被组件边界裁掉半个字，留出内边距后即可完整显示。
        valueLabel.setBorder(new EmptyBorder(0, 0, 0, 6));
        // 放在 CENTER 而不是 EAST：让标签占满剩余宽度再右对齐，
        // 既不会因首选宽度估算不足被截断，也不会顶出卡片边界。
        panel.add(valueLabel, BorderLayout.CENTER);
        return panel;
    }
}
