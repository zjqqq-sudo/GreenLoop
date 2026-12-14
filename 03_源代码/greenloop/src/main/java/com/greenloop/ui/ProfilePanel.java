package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.greenloop.model.Review;
import com.greenloop.model.UserSnapshot;

/** 我的信用页：信用分、评价统计与收到的评价明细。 */
public class ProfilePanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final JPanel metrics = new JPanel(new GridLayout(1, 4, 14, 0));
    private final DefaultTableModel model;
    private final JTable table;

    public ProfilePanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setOpaque(false);
        setBorder(new EmptyBorder(0, 14, 0, 0));

        metrics.setOpaque(false);
        String[] columns = {"评价号", "流转号", "来自", "方向", "评分", "评价内容", "时间"};
        model = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 70, 80, 90, 150, 110, 280, 150);

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(metrics, BorderLayout.NORTH);

        JPanel card = Theme.card(new BorderLayout(0, 10));
        card.add(Theme.sectionTitle("我收到的评价"), BorderLayout.NORTH);
        JScrollPane scroll = UiUtil.scroll(table);
        scroll.setPreferredSize(new Dimension(0, 300));
        card.add(scroll, BorderLayout.CENTER);

        add(head, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        context.reloadCurrentUser();
        UserSnapshot user = context.getCurrentUser();
        int credit = user == null ? 100 : user.getCreditScore();
        int reviewCount = context.reviews().countReceived(context.userId());
        double average = context.reviews().averageScore(context.userId());
        int favorites = context.favorites().count(context.userId());

        metrics.removeAll();
        metrics.add(Theme.metric(String.valueOf(credit), "当前信用分"));
        metrics.add(Theme.metric(String.valueOf(reviewCount), "收到评价数"));
        metrics.add(Theme.metric(String.format("%.2f", average), "平均评分（5 分制）"));
        metrics.add(Theme.metric(String.valueOf(favorites), "我的收藏数"));
        metrics.revalidate();
        metrics.repaint();

        List<Review> reviews = context.reviews().listReceived(context.userId());
        model.setRowCount(0);
        for (Review review : reviews) {
            model.addRow(new Object[]{
                    review.getId(),
                    review.getRequestId(),
                    context.nickOf(review.getFromUserId()),
                    review.getDirection().label(),
                    review.displayStars(),
                    review.getContent().isEmpty() ? "-" : review.getContent(),
                    UiUtil.time(review.getCreatedAt())
            });
        }
    }
}
