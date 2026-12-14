package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.greenloop.model.Item;

/** 我的收藏页：收藏列表可取消收藏、查看详情并直接申请。 */
public class FavoritesPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final JLabel countLabel = Theme.muted("共 0 件");
    private final DefaultTableModel model;
    private final JTable table;
    private final List<Item> items = new ArrayList<>();

    public FavoritesPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(new EmptyBorder(0, 14, 0, 0));

        String[] columns = {"编号", "标题", "分类", "价格", "状态", "发布者", "预估减排"};
        model = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 54, 260, 110, 100, 80, 100, 100);
        table.getColumnModel().getColumn(4).setCellRenderer(Theme.statusRenderer());

        JPanel head = Theme.card(new BorderLayout());
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(Theme.sectionTitle("我收藏的物品"));
        left.add(Box.createHorizontalStrut(10));
        left.add(countLabel);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton removeButton = Theme.danger("取消收藏");
        removeButton.addActionListener(e -> removeFavorite());
        JButton detailButton = Theme.ghost("查看详情");
        detailButton.addActionListener(e -> openDetail());
        actions.add(detailButton);
        actions.add(removeButton);

        head.add(left, BorderLayout.WEST);
        head.add(actions, BorderLayout.EAST);

        JPanel list = Theme.card(new BorderLayout());
        JScrollPane scroll = UiUtil.scroll(table);
        scroll.setPreferredSize(new Dimension(0, 340));
        list.add(scroll, BorderLayout.CENTER);

        add(head, BorderLayout.NORTH);
        add(list, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(e -> removeButton.setEnabled(
                table.getSelectedRow() >= 0));
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && selectedItem() != null) {
                    openDetail();
                }
            }
        });
        removeButton.setEnabled(false);
    }

    @Override
    public void refreshData() {
        items.clear();
        items.addAll(context.favorites().listMine(context.userId()));
        model.setRowCount(0);
        for (Item item : items) {
            model.addRow(new Object[]{
                    item.getId(),
                    item.getTitle(),
                    context.categoryName(item.getCategoryId()),
                    item.displayPrice(),
                    item.getStatus().label(),
                    context.nickOf(item.getOwnerId()),
                    item.displayCarbonSavedKg() + " kg"
            });
        }
        countLabel.setText("共 " + items.size() + " 件");
    }

    private Item selectedItem() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= items.size()) {
            return null;
        }
        return items.get(table.convertRowIndexToModel(row));
    }

    private void removeFavorite() {
        Item item = selectedItem();
        if (item == null) {
            return;
        }
        try {
            context.favorites().remove(context.userId(), item.getId());
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void openDetail() {
        Item item = selectedItem();
        if (item == null) {
            return;
        }
        new ItemDetailDialog(SwingUtilities.getWindowAncestor(this), context, item).open();
        refreshData();
    }
}
