package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;

import com.greenloop.model.UserSnapshot;

/** 主窗口：顶部用户区 + 左侧导航 + 中部内容区 + 底部状态栏。 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final JPanel content = new JPanel(new java.awt.CardLayout());
    private final Map<String, JComponent> pages = new LinkedHashMap<>();
    private final Map<String, NavButton> navButtons = new LinkedHashMap<>();
    private final JLabel statusLabel = Theme.muted(" ");
    private final JLabel pageHint = Theme.muted(" ");

    /** 每个页面右下角的操作提示，只写该页真正支持的操作，避免误导。 */
    private static final Map<String, String> PAGE_HINTS = Map.of(
            "browse", "双击列表行可查看详情",
            "mine", "双击列表行可查看详情 · 选中后可修改或下架",
            "favorite", "双击列表行可查看详情",
            "flow", "选中一行后可同意 / 拒绝 / 撤回 / 确认交付 / 评价",
            "profile", "信用分由双方互评累计，5 星 +4、4 星 +2、1 星 -4",
            "stats", "点右上角可导出 CSV 报表",
            "admin", "选中一行后再执行停用 / 启用 / 强制下架");

    public MainFrame(AppContext context) {
        super("GreenLoop 低碳校园资源循环流转系统");
        this.context = context;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1280, 800);
        setMinimumSize(new Dimension(1120, 720));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Theme.BG);

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildNav(), BorderLayout.WEST);
        add(buildContent(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        showPage("browse");
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.CARD);
        bar.setBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER));
        bar.setBorder(new EmptyBorder(14, 24, 14, 24));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        JLabel brand = new JLabel("GreenLoop");
        brand.setFont(Theme.font(Font.BOLD, 20));
        brand.setForeground(Theme.PRIMARY_DARK);
        JLabel sub = Theme.muted("低碳校园资源循环流转系统 · 完整版");
        sub.setBorder(new EmptyBorder(4, 12, 0, 0));
        left.add(brand);
        left.add(sub);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        UserSnapshot user = context.getCurrentUser();
        JLabel name = new JLabel(user == null ? "" : user.getNickName());
        name.setFont(Theme.font(Font.BOLD, 13));
        name.setForeground(Theme.TEXT);
        JLabel role = user != null && user.isAdmin()
                ? Theme.pill("管理员", Theme.PRIMARY_DARK, Theme.PRIMARY_LIGHT)
                : Theme.pill("学生", new Color(0x5F7F76), new Color(0xE6F0EC));
        JLabel credit = Theme.muted("信用 " + (user == null ? 100 : user.getCreditScore()));
        JButton logout = Theme.ghost("退出登录");
        logout.addActionListener(e -> doLogout());

        right.add(name);
        right.add(Box.createHorizontalStrut(10));
        right.add(role);
        right.add(Box.createHorizontalStrut(14));
        right.add(credit);
        right.add(Box.createHorizontalStrut(18));
        right.add(logout);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildNav() {
        JPanel nav = new JPanel();
        nav.setBackground(Theme.BG);
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setBorder(new EmptyBorder(20, 14, 20, 10));
        nav.setPreferredSize(new Dimension(206, 0));

        addNav(nav, "browse", "物品检索");
        addNav(nav, "mine", "我的物品");
        addNav(nav, "favorite", "我的收藏");
        addNav(nav, "flow", "流转管理");
        addNav(nav, "profile", "我的信用");
        addNav(nav, "stats", "数据统计");
        if (context.isAdmin()) {
            addNav(nav, "admin", "管理后台");
        }
        nav.add(Box.createVerticalGlue());

        JLabel version = Theme.muted("版本 1.0.0");
        version.setAlignmentX(Component.LEFT_ALIGNMENT);
        version.setBorder(new EmptyBorder(8, 12, 0, 0));
        nav.add(version);
        return nav;
    }

    private void addNav(JPanel nav, String key, String text) {
        NavButton button = new NavButton(text);
        button.addActionListener(e -> showPage(key));
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        nav.add(button);
        nav.add(Box.createVerticalStrut(4));
        navButtons.put(key, button);
    }

    private JPanel buildContent() {
        content.setBackground(Theme.BG);
        content.setBorder(new EmptyBorder(18, 6, 18, 20));

        pages.put("browse", new BrowsePanel(context));
        pages.put("mine", new MyItemsPanel(context));
        pages.put("favorite", new FavoritesPanel(context));
        pages.put("flow", new FlowPanel(context));
        pages.put("profile", new ProfilePanel(context));
        pages.put("stats", new StatsPanel(context));
        if (context.isAdmin()) {
            pages.put("admin", new AdminPanel(context));
        }
        for (Map.Entry<String, JComponent> entry : pages.entrySet()) {
            content.add(entry.getValue(), entry.getKey());
        }
        return content;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.CARD);
        bar.setBorder(new MatteBorder(1, 0, 0, 0, Theme.BORDER));
        bar.setBorder(new EmptyBorder(8, 24, 8, 24));
        UserSnapshot user = context.getCurrentUser();
        statusLabel.setText("数据库：data/greenloop.db    ·    当前用户："
                + (user == null ? "-" : user.getNickName() + "（" + user.getLoginName() + "）"));
        bar.add(statusLabel, BorderLayout.WEST);
        bar.add(pageHint, BorderLayout.EAST);
        return bar;
    }

    /** 切换内容页并刷新数据。 */
    public void showPage(String key) {
        JComponent page = pages.get(key);
        if (page == null) {
            return;
        }
        ((java.awt.CardLayout) content.getLayout()).show(content, key);
        for (Map.Entry<String, NavButton> entry : navButtons.entrySet()) {
            entry.getValue().setActive(entry.getKey().equals(key));
        }
        if (page instanceof Refreshable) {
            ((Refreshable) page).refreshData();
        }
        pageHint.setText(PAGE_HINTS.getOrDefault(key, " "));
    }

    /** 供截图工具直接跳转到指定页面。 */
    public void selectPage(String key) {
        showPage(key);
    }

    /** 取指定页面的组件，供截图与自测工具定位页内控件。 */
    public JComponent page(String key) {
        return pages.get(key);
    }

    private void doLogout() {
        if (!UiUtil.confirm(this, "确定退出当前账号吗？")) {
            return;
        }
        context.setCurrentUser(null);
        new LoginFrame(context).setVisible(true);
        dispose();
    }

    /** 左侧导航按钮：选中态为浅蓝底 + 深蓝字。 */
    private static class NavButton extends JButton {
        private static final long serialVersionUID = 1L;
        private boolean selected;

        NavButton(String text) {
            super(text);
            setHorizontalAlignment(LEFT);
            setFont(Theme.font(Font.PLAIN, 14));
            setForeground(new Color(0x51606E));
            setBorder(new EmptyBorder(10, 16, 10, 12));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setActive(boolean value) {
            this.selected = value;
            setForeground(value ? Theme.PRIMARY_DARK : new Color(0x51606E));
            setFont(Theme.font(value ? Font.BOLD : Font.PLAIN, 14));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (selected) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.PRIMARY_LIGHT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(Theme.PRIMARY);
                g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
