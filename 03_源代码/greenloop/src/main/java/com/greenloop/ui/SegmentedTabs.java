package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * 分段选择器 + 卡片内容区。
 *
 * <p>用于替代 JTabbedPane：默认选项卡外观与莫兰迪主题差异过大，
 * 自绘分段按钮既统一风格，也让选中态更明确。</p>
 */
public class SegmentedTabs extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color IDLE_BG = new Color(0xF0F3F8);
    private static final Color IDLE_FG = new Color(0x51606E);

    private final JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    private final CardLayout cards = new CardLayout();
    private final JPanel host = new JPanel(cards);
    private final Map<String, JButton> buttons = new LinkedHashMap<>();

    private Runnable onChange;
    private String current;

    public SegmentedTabs() {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        bar.setOpaque(false);
        host.setOpaque(false);
        add(bar, BorderLayout.NORTH);
        add(host, BorderLayout.CENTER);
    }

    /** 注册一个分段与其内容视图，第一个注册项自动选中。 */
    public void addTab(String key, String label, JComponent view) {
        Theme.RoundButton button = new Theme.RoundButton(label, IDLE_BG, IDLE_FG, Theme.PRIMARY_LIGHT);
        button.addActionListener(e -> select(key));
        buttons.put(key, button);
        bar.add(button);
        view.setName(key);
        host.add(view, key);
        if (current == null) {
            select(key);
        }
    }

    /** 切换分段后的回调，用于加载该页数据。 */
    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    public void select(String key) {
        if (!buttons.containsKey(key)) {
            return;
        }
        current = key;
        for (Map.Entry<String, JButton> entry : buttons.entrySet()) {
            boolean active = entry.getKey().equals(key);
            JButton button = entry.getValue();
            ((Theme.RoundButton) button).setFill(active ? Theme.PRIMARY : IDLE_BG);
            button.setForeground(active ? Color.WHITE : IDLE_FG);
            button.setFont(Theme.font(active ? Font.BOLD : Font.PLAIN, 13));
        }
        // 显式控制互斥：CardLayout.show 只在目标原本不可见时才隐藏其余卡片，
        // 若先手动把所有卡片设为可见，会退化成“全部叠在一起绘制”。
        for (java.awt.Component component : host.getComponents()) {
            component.setVisible(key.equals(component.getName()));
        }
        cards.show(host, key);
        host.revalidate();
        host.repaint();
        bar.revalidate();
        bar.repaint();
        if (onChange != null) {
            onChange.run();
        }
    }

    /** 当前可见的卡片数量，正常应为 1；测试与自检用。 */
    public int visibleCardCount() {
        int count = 0;
        for (java.awt.Component component : host.getComponents()) {
            if (component.isVisible()) {
                count++;
            }
        }
        return count;
    }

    public String getCurrent() {
        return current;
    }
}
