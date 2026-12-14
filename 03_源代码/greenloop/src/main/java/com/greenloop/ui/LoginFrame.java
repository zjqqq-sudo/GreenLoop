package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import com.greenloop.model.UserSnapshot;
import com.greenloop.util.Result;

/** 登录与注册窗口：左侧品牌区，右侧卡片式表单。 */
public class LoginFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private final AppContext context;

    private final JTextField loginNameField = Theme.textField(18);
    private final JPasswordField passwordField = Theme.passwordField(18);
    private final JLabel loginHint = Theme.muted(" ");

    private final JTextField regLoginField = Theme.textField(18);
    private final JTextField regNickField = Theme.textField(18);
    private final JPasswordField regPasswordField = Theme.passwordField(18);
    private final JPasswordField regConfirmField = Theme.passwordField(18);
    private final JLabel regHint = Theme.muted(" ");

    private final JPanel formHost = new JPanel(new java.awt.CardLayout());
    private static final String CARD_LOGIN = "login";
    private static final String CARD_REGISTER = "register";

    /** 演示账号：{显示名, 登录名, 密码}，供登录页一键登录与自测读取。 */
    private static final String[][] DEMO_ACCOUNTS = {
            {"管理员", "admin", "Admin@123456"},
            {"张佳淇", "zhangjiaqi", "Passw0rd2026"},
            {"李小雨", "lixiaoyu", "Passw0rd2026"},
            {"王哲", "wangzhe", "Passw0rd2026"},
            {"陈墨", "chenmo", "Passw0rd2026"},
            {"赵云舒", "zhaoyunshu", "Passw0rd2026"},
    };

    public LoginFrame(AppContext context) {
        super("GreenLoop 低碳校园资源循环流转系统");
        this.context = context;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(980, 640);
        setMinimumSize(new Dimension(880, 600));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        add(buildBrandPanel(), BorderLayout.WEST);
        add(buildFormPanel(), BorderLayout.CENTER);

        java.awt.CardLayout layout = (java.awt.CardLayout) formHost.getLayout();
        layout.show(formHost, CARD_LOGIN);
    }

    private JPanel buildBrandPanel() {
        JPanel brand = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, Theme.PRIMARY_DARK, 0, getHeight(),
                        new Color(0x87A9C6)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        brand.setPreferredSize(new Dimension(420, 0));
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setBorder(new EmptyBorder(56, 44, 40, 44));

        JLabel logo = new JLabel("GreenLoop");
        logo.setFont(Theme.font(Font.BOLD, 34));
        logo.setForeground(Color.WHITE);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel slogan = new JLabel("低碳校园资源循环流转桌面系统");
        slogan.setFont(Theme.font(Font.PLAIN, 15));
        slogan.setForeground(new Color(0xE4EDF6));
        slogan.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel features = new JPanel();
        features.setOpaque(false);
        features.setLayout(new BoxLayout(features, BoxLayout.Y_AXIS));
        features.setAlignmentX(Component.LEFT_ALIGNMENT);
        String[] lines = {"闲置物品发布与分类检索", "供需意向沟通与流转记录",
                "双向信用评价与信用分维护", "低碳减排统计与报表导出"};
        for (String line : lines) {
            JLabel item = new JLabel("· " + line);
            item.setFont(Theme.font(Font.PLAIN, 13));
            item.setForeground(new Color(0xDCE8F3));
            item.setBorder(new EmptyBorder(6, 0, 0, 0));
            item.setAlignmentX(Component.LEFT_ALIGNMENT);
            features.add(item);
        }

        JLabel footer = new JLabel("软件构造课程分组实验 · 完整版 v1.0.0");
        footer.setFont(Theme.font(Font.PLAIN, 11));
        footer.setForeground(new Color(0xC9D9E8));
        footer.setAlignmentX(Component.LEFT_ALIGNMENT);

        brand.add(logo);
        brand.add(Box.createVerticalStrut(10));
        brand.add(slogan);
        brand.add(Box.createVerticalStrut(44));
        brand.add(features);
        brand.add(Box.createVerticalGlue());
        brand.add(footer);
        return brand;
    }

    private JPanel buildFormPanel() {
        JPanel host = new JPanel(new java.awt.GridBagLayout());
        host.setBackground(Theme.BG);
        host.setBorder(new EmptyBorder(32, 24, 32, 24));

        formHost.setOpaque(false);
        formHost.add(buildLoginCard(), CARD_LOGIN);
        formHost.add(buildRegisterCard(), CARD_REGISTER);
        host.add(formHost);
        return host;
    }

    private JPanel buildLoginCard() {
        JPanel card = Theme.card(new BorderLayout(0, 12));
        card.setPreferredSize(new Dimension(392, 500));

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel title = Theme.title("欢迎回来", 22);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel subtitle = Theme.muted("登录后即可发布与流转闲置物品");
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(title);
        head.add(Box.createVerticalStrut(6));
        head.add(subtitle);

        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 10));
        fields.setOpaque(false);
        fields.add(Theme.field("登录名", loginNameField));
        fields.add(Theme.field("密码", passwordField));

        JPanel quick = buildQuickLogin();

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        fields.setAlignmentX(Component.LEFT_ALIGNMENT);
        loginHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        quick.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(fields);
        body.add(Box.createVerticalStrut(6));
        body.add(loginHint);
        body.add(Box.createVerticalStrut(12));
        body.add(quick);

        JButton loginButton = Theme.primary("登 录");
        loginButton.setFont(Theme.font(Font.BOLD, 14));
        loginButton.setPreferredSize(new Dimension(320, 42));
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        loginButton.addActionListener(e -> doLogin());
        getRootPane().setDefaultButton(loginButton);

        JButton toRegister = Theme.ghost("还没有账号？立即注册");
        toRegister.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        toRegister.addActionListener(e ->
                ((java.awt.CardLayout) formHost.getLayout()).show(formHost, CARD_REGISTER));

        JLabel hint1 = Theme.muted("演示密码：学生统一 Passw0rd2026");
        JLabel hint2 = Theme.muted("管理员 admin / Admin@123456");

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        loginButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        toRegister.setAlignmentX(Component.CENTER_ALIGNMENT);
        actions.add(loginButton);
        actions.add(Box.createVerticalStrut(2));
        actions.add(toRegister);

        JPanel south = new JPanel();
        south.setOpaque(false);
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        actions.setAlignmentX(Component.CENTER_ALIGNMENT);
        hint1.setAlignmentX(Component.CENTER_ALIGNMENT);
        hint2.setAlignmentX(Component.CENTER_ALIGNMENT);
        south.add(actions);
        south.add(Box.createVerticalStrut(8));
        south.add(hint1);
        south.add(hint2);

        card.add(head, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    /** 演示账号快捷入口：点一下就填好账号密码并直接登录。 */
    private JPanel buildQuickLogin() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setOpaque(false);
        panel.setName("quickLoginPanel");

        JLabel caption = Theme.muted("演示账号 · 点一下直接登录");
        JPanel grid = new JPanel(new GridLayout(2, 3, 6, 6));
        grid.setOpaque(false);
        for (String[] account : DEMO_ACCOUNTS) {
            JButton chip = Theme.secondary(account[0]);
            chip.setFont(Theme.font(Font.PLAIN, 12));
            chip.setName("quick:" + account[1]);
            chip.setToolTipText("以 " + account[1] + " 身份一键登录");
            chip.setPreferredSize(new Dimension(0, 30));
            chip.addActionListener(e -> quickLogin(account[1], account[2]));
            grid.add(chip);
        }
        panel.add(caption, BorderLayout.NORTH);
        panel.add(grid, BorderLayout.CENTER);
        return panel;
    }

    private void quickLogin(String loginName, String password) {
        loginNameField.setText(loginName);
        passwordField.setText(password);
        doLogin();
    }

    /** 供自测与截图使用：返回演示账号清单副本。 */
    public static String[][] demoAccounts() {
        return DEMO_ACCOUNTS.clone();
    }

    private JPanel buildRegisterCard() {
        JPanel card = Theme.card(new BorderLayout(0, 12));
        card.setPreferredSize(new Dimension(392, 470));

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel title = Theme.title("创建账号", 22);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel subtitle = Theme.muted("登录名 4-20 位，密码 8-32 位且含字母与数字");
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(title);
        head.add(Box.createVerticalStrut(6));
        head.add(subtitle);

        JPanel fields = new JPanel();
        fields.setOpaque(false);
        fields.setLayout(new GridLayout(0, 1, 0, 10));
        fields.add(Theme.field("登录名", regLoginField));
        fields.add(Theme.field("昵称", regNickField));
        fields.add(Theme.field("密码", regPasswordField));
        fields.add(Theme.field("确认密码", regConfirmField));
        fields.add(regHint);

        JButton registerButton = Theme.primary("注 册");
        registerButton.setFont(Theme.font(Font.BOLD, 14));
        registerButton.setPreferredSize(new Dimension(0, 42));
        registerButton.addActionListener(e -> doRegister());

        JButton back = Theme.ghost("已有账号？返回登录");
        back.addActionListener(e ->
                ((java.awt.CardLayout) formHost.getLayout()).show(formHost, CARD_LOGIN));

        JPanel actions = new JPanel(new BorderLayout(0, 6));
        actions.setOpaque(false);
        actions.add(registerButton, BorderLayout.NORTH);
        actions.add(back, BorderLayout.SOUTH);

        card.add(head, BorderLayout.NORTH);
        card.add(fields, BorderLayout.CENTER);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private void doLogin() {
        loginHint.setForeground(Theme.MUTED);
        loginHint.setText(" ");
        String name = loginNameField.getText();
        String password = new String(passwordField.getPassword());
        if (name.trim().isEmpty() || password.isEmpty()) {
            loginHint.setForeground(Theme.DANGER);
            loginHint.setText("请输入登录名与密码");
            return;
        }
        try {
            Result<UserSnapshot> result = context.auth().login(name, password);
            if (!result.isOk()) {
                loginHint.setForeground(Theme.DANGER);
                loginHint.setText(result.getMessage());
                return;
            }
            context.setCurrentUser(result.getData());
            context.refreshUsers();
            openMain();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void doRegister() {
        regHint.setForeground(Theme.MUTED);
        regHint.setText(" ");
        String name = regLoginField.getText();
        String nick = regNickField.getText();
        String password = new String(regPasswordField.getPassword());
        String confirm = new String(regConfirmField.getPassword());
        if (!password.equals(confirm)) {
            regHint.setForeground(Theme.DANGER);
            regHint.setText("两次输入的密码不一致");
            return;
        }
        try {
            Result<Long> result = context.auth().register(name, password, nick);
            if (!result.isOk()) {
                regHint.setForeground(Theme.DANGER);
                regHint.setText(result.getMessage());
                return;
            }
            UiUtil.info(this, "注册成功，请使用新账号登录");
            loginNameField.setText(name.trim());
            passwordField.setText("");
            regLoginField.setText("");
            regNickField.setText("");
            regPasswordField.setText("");
            regConfirmField.setText("");
            ((java.awt.CardLayout) formHost.getLayout()).show(formHost, CARD_LOGIN);
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void openMain() {
        MainFrame frame = new MainFrame(context);
        frame.setVisible(true);
        dispose();
    }

    /** 供调试与截图使用：跳过登录直接以指定账号进入主界面。 */
    public void loginAs(String loginName, String password) {
        Result<UserSnapshot> result = context.auth().login(loginName, password);
        if (!result.isOk()) {
            throw new IllegalStateException(result.getMessage());
        }
        context.setCurrentUser(result.getData());
        context.refreshUsers();
        openMain();
    }
}
