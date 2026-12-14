package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * 统一风格的弹出窗口：自绘圆角卡片 + 投影 + 淡入上浮动画。
 *
 * <p>放弃系统标题栏，是为了让对话框与主界面的莫兰迪配色一致；
 * 动画通过 {@link Window#setOpacity(float)} 实现，仅在支持逐像素透明的设备上启用，
 * 不支持时退化为普通弹出，功能不受影响。</p>
 */
public abstract class PopupDialog extends JDialog {

    private static final long serialVersionUID = 1L;
    private static final int SHADOW = 16;

    private final JPanel content = new JPanel(new BorderLayout());
    private final boolean translucent = supportsTranslucency();
    private float opacity;
    private Timer animation;

    protected PopupDialog(Window owner, String title, int width, int height) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        setUndecorated(true);
        if (translucent) {
            setBackground(new Color(0, 0, 0, 0));
        }
        setSize(width + SHADOW * 2, height + SHADOW * 2);

        JPanel root = new ShadowPanel();
        root.setLayout(new BorderLayout());
        root.setBorder(new EmptyBorder(SHADOW, SHADOW, SHADOW, SHADOW));

        JPanel shell = new JPanel(new BorderLayout());
        shell.setOpaque(false);
        shell.add(buildTitleBar(title), BorderLayout.NORTH);
        content.setOpaque(false);
        shell.add(content, BorderLayout.CENTER);

        root.add(shell, BorderLayout.CENTER);
        setContentPane(root);

        installDrag(root);
        installEscape();
        setLocationRelativeTo(owner);
    }

    /** 子类把内容加到此处。 */
    protected JPanel content() {
        return content;
    }

    /** 带淡入与上浮动画地打开窗口；模态对话框会在关闭后返回。 */
    public void open() {
        if (!translucent) {
            setVisible(true);
            return;
        }
        try {
            addNotify();
            setOpacity(0f);
        } catch (RuntimeException e) {
            setVisible(true);
            return;
        }
        final Point target = getLocation();
        setLocation(target.x, target.y + 16);
        animation = new Timer(16, e -> {
            opacity = Math.min(1f, opacity + 0.12f);
            applyOpacity(opacity);
            setLocation(target.x, (int) Math.round(target.y + 16 * (1 - opacity)));
            if (opacity >= 1f && animation != null) {
                animation.stop();
            }
        });
        animation.start();
        setVisible(true);
    }

    /** 不做动画直接显示，供截图与自动化使用。 */
    public void showImmediately() {
        if (translucent) {
            applyOpacity(1f);
        }
        setVisible(true);
    }

    /** 淡出后释放窗口。 */
    public void closeSmooth() {
        if (!translucent || !isShowing()) {
            dispose();
            return;
        }
        if (animation != null) {
            animation.stop();
        }
        Timer timer = new Timer(16, null);
        timer.addActionListener(e -> {
            opacity = Math.max(0f, opacity - 0.16f);
            applyOpacity(opacity);
            if (opacity <= 0f) {
                timer.stop();
                dispose();
            }
        });
        timer.start();
    }

    private void applyOpacity(float value) {
        try {
            setOpacity(value);
        } catch (RuntimeException ignored) {
            // 个别设备不支持透明度，忽略即可
        }
    }

    private JPanel buildTitleBar(String title) {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(14, 20, 6, 12));

        JLabel titleLabel = Theme.title(title, 17);
        bar.add(titleLabel, BorderLayout.WEST);

        JButton close = new Theme.RoundButton("×", new Color(0, 0, 0, 0), Theme.MUTED,
                new Color(0xEDF1F6));
        close.setFont(Theme.font(Font.PLAIN, 16));
        close.setBorder(new EmptyBorder(2, 10, 4, 10));
        close.setToolTipText("关闭（Esc）");
        close.addActionListener(e -> closeSmooth());
        bar.add(close, BorderLayout.EAST);

        bar.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        return bar;
    }

    /** 拖动标题区可移动窗口。 */
    private void installDrag(JComponent handle) {
        MouseAdapter drag = new MouseAdapter() {
            private Point windowOrigin;
            private Point pressPoint;

            @Override
            public void mousePressed(MouseEvent e) {
                windowOrigin = getLocation();
                pressPoint = e.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (windowOrigin == null || pressPoint == null) {
                    return;
                }
                setLocation(windowOrigin.x + e.getX() - pressPoint.x,
                        windowOrigin.y + e.getY() - pressPoint.y);
            }
        };
        handle.addMouseListener(drag);
        handle.addMouseMotionListener(drag);
    }

    private void installEscape() {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "greenloop.close");
        getRootPane().getActionMap().put("greenloop.close", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                closeSmooth();
            }
        });
    }

    private static boolean supportsTranslucency() {
        try {
            GraphicsDevice device = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice();
            return device.isWindowTranslucencySupported(
                    GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** 投影 + 圆角白卡背景。 */
    private static final class ShadowPanel extends JPanel {
        private static final long serialVersionUID = 1L;

        ShadowPanel() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int cardW = w - SHADOW * 2;
            int cardH = h - SHADOW * 2;
            for (int i = 7; i >= 1; i--) {
                g2.setColor(new Color(46, 66, 92, 5));
                g2.fillRoundRect(SHADOW - i, SHADOW - i + 4, cardW + i * 2, cardH + i * 2, 26, 26);
            }
            g2.setColor(Theme.BG);
            g2.fillRoundRect(SHADOW, SHADOW, cardW, cardH, 20, 20);
            g2.setColor(Theme.BORDER);
            g2.drawRoundRect(SHADOW, SHADOW, cardW - 1, cardH - 1, 20, 20);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
