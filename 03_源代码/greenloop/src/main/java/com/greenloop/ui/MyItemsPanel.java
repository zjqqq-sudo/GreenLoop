package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.util.Result;

/** 我的物品页：发布、修改、上下架与查看详情。 */
public class MyItemsPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final JComboBox<String> statusBox = new JComboBox<>(
            new String[]{"全部状态", "在架", "已锁定", "已流转", "已下架"});
    private final JLabel countLabel = Theme.muted("共 0 件");
    private final DefaultTableModel model;
    private final JTable table;
    private final JButton editButton = Theme.secondary("修改");
    private final JButton offShelfButton = Theme.danger("下架");
    private final JButton onSaleButton = Theme.success("重新上架");

    private final List<Item> items = new ArrayList<>();

    public MyItemsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(new EmptyBorder(0, 14, 0, 0));

        String[] columns = {"编号", "标题", "分类", "价格", "成色", "状态", "流转次数", "发布时间"};
        model = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 54, 240, 110, 100, 60, 80, 80, 140);
        table.getColumnModel().getColumn(5).setCellRenderer(Theme.statusRenderer());

        add(buildHead(), BorderLayout.NORTH);
        add(buildList(), BorderLayout.CENTER);
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && selectedItem() != null) {
                    openDetail();
                }
            }
        });
        updateButtons();
    }

    private JPanel buildHead() {
        JPanel card = Theme.card(new BorderLayout(0, 10));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(Theme.sectionTitle("我发布的物品"));
        left.add(Box.createHorizontalStrut(10));
        left.add(countLabel);
        left.add(Box.createHorizontalStrut(16));
        statusBox.setPreferredSize(new Dimension(120, 32));
        left.add(Theme.muted("筛选"));
        left.add(Box.createHorizontalStrut(6));
        left.add(statusBox);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton publishButton = Theme.primary("发布新物品");
        publishButton.addActionListener(e -> publish());
        JButton detailButton = Theme.ghost("查看详情");
        detailButton.addActionListener(e -> openDetail());
        editButton.addActionListener(e -> edit());
        offShelfButton.addActionListener(e -> offShelf());
        onSaleButton.addActionListener(e -> reOnSale());
        actions.add(detailButton);
        actions.add(editButton);
        actions.add(offShelfButton);
        actions.add(onSaleButton);
        actions.add(publishButton);

        statusBox.addActionListener(e -> refreshData());

        card.add(left, BorderLayout.WEST);
        card.add(actions, BorderLayout.EAST);
        return card;
    }

    private JPanel buildList() {
        JPanel card = Theme.card(new BorderLayout());
        JScrollPane scroll = UiUtil.scroll(table);
        scroll.setPreferredSize(new Dimension(0, 320));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void refreshData() {
        ItemStatus filter = statusFilter();
        items.clear();
        items.addAll(context.items().listMine(context.userId(), filter));
        model.setRowCount(0);
        for (Item item : items) {
            model.addRow(new Object[]{
                    item.getId(),
                    item.getTitle(),
                    context.categoryName(item.getCategoryId()),
                    item.displayPrice(),
                    item.getConditionLevel() + " 成",
                    item.getStatus().label(),
                    item.getTradeCount(),
                    UiUtil.time(item.getPublishAt())
            });
        }
        countLabel.setText("共 " + items.size() + " 件");
        updateButtons();
    }

    private ItemStatus statusFilter() {
        int index = statusBox.getSelectedIndex();
        if (index <= 0) {
            return null;
        }
        return ItemStatus.valueOf(new String[]{"ON_SALE", "LOCKED", "TRADED", "OFF_SHELF"}[index - 1]);
    }

    private Item selectedItem() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= items.size()) {
            return null;
        }
        return items.get(table.convertRowIndexToModel(row));
    }

    private void updateButtons() {
        Item item = selectedItem();
        offShelfButton.setEnabled(item != null && item.isOnSale());
        onSaleButton.setEnabled(item != null && item.isOffShelf());
        editButton.setEnabled(item != null && item.canEdit());
    }

    private void publish() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        ItemForm form = ItemEditorDialog.open(owner, context, null);
        if (form == null) {
            return;
        }
        try {
            Result<Long> result = context.items().publish(context.userId(), form);
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            UiUtil.info(this, "发布成功，物品已上架");
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void edit() {
        Item item = selectedItem();
        if (item == null) {
            return;
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        ItemForm form = ItemEditorDialog.open(owner, context, item);
        if (form == null) {
            return;
        }
        try {
            Result<Void> result = context.items().update(item.getId(), context.userId(), form);
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            UiUtil.info(this, "修改已保存");
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void offShelf() {
        Item item = selectedItem();
        if (item == null || !UiUtil.confirm(this, "确定下架「" + item.getTitle() + "」吗？")) {
            return;
        }
        try {
            Result<Void> result = context.items().offShelf(item.getId(), context.userId());
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void reOnSale() {
        Item item = selectedItem();
        if (item == null) {
            return;
        }
        try {
            Result<Void> result = context.items().reOnSale(item.getId(), context.userId());
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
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
