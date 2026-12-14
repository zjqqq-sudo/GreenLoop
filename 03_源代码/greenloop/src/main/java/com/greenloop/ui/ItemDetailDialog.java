package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

import com.greenloop.model.Item;
import com.greenloop.util.Result;

/** 物品详情弹窗：只读展示全部字段，并可直接收藏或发起申请。 */
public class ItemDetailDialog extends PopupDialog {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final Item item;
    private final JButton favoriteButton;

    public ItemDetailDialog(Window owner, AppContext context, Item item) {
        super(owner, "物品详情", 600, 610);
        this.context = context;
        this.item = item;

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setOpaque(false);
        root.setBorder(new EmptyBorder(2, 20, 16, 20));

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel title = Theme.title(item.getTitle(), 19);
        title.setAlignmentX(LEFT_ALIGNMENT);
        JPanel badgeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 6));
        badgeRow.setOpaque(false);
        badgeRow.setAlignmentX(LEFT_ALIGNMENT);
        badgeRow.add(Theme.pill(item.getStatus().label(), Theme.statusColor(item.getStatus().label()),
                Theme.PRIMARY_LIGHT));
        badgeRow.add(Box.createHorizontalStrut(8));
        badgeRow.add(Theme.muted("编号 #" + item.getId()));
        head.add(title);
        head.add(badgeRow);

        JPanel card = Theme.card(new BorderLayout(0, 12));
        JPanel info = new JPanel(new GridLayout(0, 2, 22, 6));
        info.setOpaque(false);
        info.add(Theme.infoRow("分类", context.categoryName(item.getCategoryId())));
        info.add(Theme.infoRow("价格", item.displayPrice()));
        info.add(Theme.infoRow("成色", item.getConditionLevel() + " 成"));
        info.add(Theme.infoRow("重量", item.getWeightG() + " 克"));
        info.add(Theme.infoRow("材料", item.getMaterial().label()));
        info.add(Theme.infoRow("预估减排", item.displayCarbonSavedKg() + " kg"));
        info.add(Theme.infoRow("发布者", context.nickOf(item.getOwnerId())));
        info.add(Theme.infoRow("流转次数", String.valueOf(item.getTradeCount())));

        JPanel timeRows = new JPanel(new BorderLayout(0, 2));
        timeRows.setOpaque(false);
        timeRows.add(Theme.infoRow("发布时间", UiUtil.time(item.getPublishAt())), BorderLayout.NORTH);
        timeRows.add(Theme.infoRow("更新时间", UiUtil.time(item.getUpdateAt())),
                BorderLayout.CENTER);

        JPanel tagsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tagsRow.setOpaque(false);
        tagsRow.add(Theme.muted("标签"));
        if (item.getTags().isEmpty()) {
            tagsRow.add(Theme.body("无"));
        } else {
            for (String tag : item.getTags()) {
                tagsRow.add(Theme.pill(tag, Theme.PRIMARY_DARK, Theme.PRIMARY_LIGHT));
            }
        }

        JTextArea desc = UiUtil.textArea(5);
        desc.setText(item.getDescription().isEmpty() ? "发布者未填写描述" : item.getDescription());
        desc.setEditable(false);
        desc.setBackground(new java.awt.Color(0xF8FAFC));

        JPanel descWrap = new JPanel(new BorderLayout(0, 6));
        descWrap.setOpaque(false);
        descWrap.add(Theme.muted("物品描述"), BorderLayout.NORTH);
        JScrollPane descScroll = UiUtil.scroll(desc);
        descScroll.setPreferredSize(new Dimension(0, 108));
        descWrap.add(descScroll, BorderLayout.CENTER);

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        info.setAlignmentX(LEFT_ALIGNMENT);
        timeRows.setAlignmentX(LEFT_ALIGNMENT);
        tagsRow.setAlignmentX(LEFT_ALIGNMENT);
        descWrap.setAlignmentX(LEFT_ALIGNMENT);
        center.add(info);
        center.add(Box.createVerticalStrut(6));
        center.add(timeRows);
        center.add(Box.createVerticalStrut(10));
        center.add(tagsRow);
        center.add(Box.createVerticalStrut(14));
        center.add(descWrap);
        card.add(center, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        boolean mine = item.getOwnerId() == context.userId();
        boolean favorited = context.favorites().isFavorited(context.userId(), item.getId());
        favoriteButton = Theme.secondary(favorited ? "取消收藏" : "收藏");
        favoriteButton.addActionListener(e -> toggleFavorite());

        JButton applyButton = Theme.primary("发起申请");
        applyButton.setEnabled(!mine && item.isOnSale());
        applyButton.addActionListener(e -> apply());

        JButton close = Theme.ghost("关闭");
        close.addActionListener(e -> closeSmooth());

        footer.add(favoriteButton);
        footer.add(applyButton);
        footer.add(close);

        root.add(head, BorderLayout.NORTH);
        root.add(card, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        content().add(root, BorderLayout.CENTER);
    }

    private void toggleFavorite() {
        try {
            Result<Boolean> result = context.favorites().toggle(context.userId(), item.getId());
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            favoriteButton.setText(Boolean.TRUE.equals(result.getData()) ? "取消收藏" : "收藏");
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void apply() {
        String message = UiUtil.ask(this, "发起流转申请",
                "给发布者留言（可留空，最多 100 字）：");
        if (message == null) {
            return;
        }
        try {
            Result<Long> result = context.flows().apply(item.getId(), context.userId(), message);
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            UiUtil.info(this, "申请已提交，可在「流转管理」查看进展");
            dispose();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }
}
