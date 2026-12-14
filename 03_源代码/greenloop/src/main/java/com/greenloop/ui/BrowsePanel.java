package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.greenloop.model.Category;
import com.greenloop.model.Item;
import com.greenloop.model.SearchCondition;
import com.greenloop.util.Result;

/** 物品检索页：分类 + 关键词 + 价格区间筛选，支持收藏与发起流转申请。 */
public class BrowsePanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final JComboBox<String> categoryBox = new JComboBox<>();
    private final JTextField keywordField = Theme.textField(14);
    private final JTextField minPriceField = Theme.textField(5);
    private final JTextField maxPriceField = Theme.textField(5);
    private final JLabel countLabel = Theme.muted("共 0 件");
    private final JButton favoriteButton = Theme.secondary("收藏");
    private final JButton applyButton = Theme.primary("发起申请");
    private final DefaultTableModel model;
    private final JTable table;

    private final List<Item> items = new ArrayList<>();
    private final List<Long> categoryIds = new ArrayList<>();
    private final Map<Long, String> categoryNames = new HashMap<>();
    /** 重建分类下拉期间为 true，避免触发下拉监听里的搜索。 */
    private boolean loadingCategories;

    public BrowsePanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(new EmptyBorder(0, 14, 0, 0));

        String[] columns = {"编号", "标题", "分类", "价格", "成色", "材料", "预估减排", "发布者",
                "状态", "发布时间"};
        model = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        Theme.columnWidths(table, 54, 175, 100, 95, 55, 70, 85, 70, 60, 180);
        table.getColumnModel().getColumn(8).setCellRenderer(Theme.statusRenderer());

        add(buildFilterCard(), BorderLayout.NORTH);
        add(buildListCard(), BorderLayout.CENTER);

        // 切换分类即过滤，不必再点“搜索”；loadCategories 重建下拉时用标志位避免误触发。
        categoryBox.addActionListener(e -> {
            if (!loadingCategories) {
                search();
            }
        });
        minPriceField.addActionListener(e -> search());
        maxPriceField.addActionListener(e -> search());

        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && selectedItem() != null) {
                    openDetail();
                }
            }
        });
        updateButtons();
        refreshData();
    }

    private JPanel buildFilterCard() {
        JPanel card = Theme.card(new BorderLayout(0, 10));
        card.add(Theme.sectionTitle("检索闲置物品"), BorderLayout.NORTH);

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        row.setOpaque(false);

        categoryBox.setPreferredSize(new Dimension(130, 34));
        keywordField.setPreferredSize(new Dimension(180, 34));
        minPriceField.setPreferredSize(new Dimension(70, 34));
        maxPriceField.setPreferredSize(new Dimension(70, 34));

        JButton searchButton = Theme.primary("搜 索");
        JButton resetButton = Theme.ghost("重置");

        row.add(Theme.body("分类"));
        row.add(categoryBox);
        row.add(Box.createHorizontalStrut(6));
        row.add(Theme.body("关键词"));
        row.add(keywordField);
        row.add(Box.createHorizontalStrut(6));
        row.add(Theme.body("价格"));
        row.add(minPriceField);
        row.add(Theme.muted("至"));
        row.add(maxPriceField);
        row.add(Theme.muted("元"));
        row.add(Box.createHorizontalStrut(8));
        row.add(searchButton);
        row.add(resetButton);

        searchButton.addActionListener(e -> search());
        resetButton.addActionListener(e -> {
            categoryBox.setSelectedIndex(0);
            keywordField.setText("");
            minPriceField.setText("");
            maxPriceField.setText("");
            search();
        });
        keywordField.addActionListener(e -> search());

        card.add(row, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildListCard() {
        JPanel card = Theme.card(new BorderLayout(0, 10));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(Theme.sectionTitle("在架物品"));
        left.add(Box.createHorizontalStrut(10));
        left.add(countLabel);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton detailButton = Theme.ghost("查看详情");
        detailButton.addActionListener(e -> openDetail());
        favoriteButton.addActionListener(e -> toggleFavorite());
        applyButton.addActionListener(e -> applySelected());
        actions.add(detailButton);
        actions.add(favoriteButton);
        actions.add(applyButton);

        head.add(left, BorderLayout.WEST);
        head.add(actions, BorderLayout.EAST);

        JScrollPane scroll = UiUtil.scroll(table);
        scroll.setPreferredSize(new Dimension(0, 300));

        card.add(head, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void refreshData() {
        loadCategories();
        search();
    }

    private void loadCategories() {
        String previous = (String) categoryBox.getSelectedItem();
        loadingCategories = true;
        try {
            categoryBox.removeAllItems();
            categoryIds.clear();
            categoryNames.clear();
            categoryBox.addItem("全部分类");
            for (Category category : context.categories()) {
                categoryBox.addItem(category.getName());
                categoryIds.add(category.getId());
                categoryNames.put(category.getId(), category.getName());
            }
            if (previous != null) {
                categoryBox.setSelectedItem(previous);
            }
            if (categoryBox.getSelectedIndex() < 0 && categoryBox.getItemCount() > 0) {
                categoryBox.setSelectedIndex(0);
            }
        } finally {
            loadingCategories = false;
        }
    }

    private void search() {
        long categoryId = 0L;
        int index = categoryBox.getSelectedIndex();
        if (index > 0 && index - 1 < categoryIds.size()) {
            categoryId = categoryIds.get(index - 1);
        }
        long min;
        long max;
        try {
            min = minPriceField.getText().trim().isEmpty() ? 0L
                    : UiUtil.toCents(minPriceField.getText());
            max = maxPriceField.getText().trim().isEmpty() ? Long.MAX_VALUE
                    : UiUtil.toCents(maxPriceField.getText());
        } catch (NumberFormatException e) {
            UiUtil.error(this, "价格请填写数字，例如 10 或 25.5");
            return;
        }
        if (max < min) {
            UiUtil.error(this, "最高价不能低于最低价");
            return;
        }
        SearchCondition condition = new SearchCondition(categoryId, keywordField.getText(), min, max);
        items.clear();
        items.addAll(context.items().search(condition));
        model.setRowCount(0);
        for (Item item : items) {
            model.addRow(new Object[]{
                    item.getId(),
                    item.getTitle(),
                    categoryNames.getOrDefault(item.getCategoryId(), "分类#" + item.getCategoryId()),
                    item.displayPrice(),
                    item.getConditionLevel() + " 成",
                    item.getMaterial().label(),
                    item.displayCarbonSavedKg() + " kg",
                    context.nickOf(item.getOwnerId()),
                    item.getStatus().label(),
                    UiUtil.time(item.getPublishAt())
            });
        }
        countLabel.setText("共 " + items.size() + " 件");
        updateButtons();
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
        boolean has = item != null;
        boolean mine = has && item.getOwnerId() == context.userId();
        favoriteButton.setEnabled(has);
        applyButton.setEnabled(has && !mine && item.isOnSale());
        if (has) {
            boolean favorited = context.favorites().isFavorited(context.userId(), item.getId());
            favoriteButton.setText(favorited ? "取消收藏" : "收藏");
        } else {
            favoriteButton.setText("收藏");
        }
    }

    private void toggleFavorite() {
        Item item = selectedItem();
        if (item == null) {
            return;
        }
        try {
            Result<Boolean> result = context.favorites().toggle(context.userId(), item.getId());
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            updateButtons();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void applySelected() {
        Item item = selectedItem();
        if (item == null) {
            return;
        }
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
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void openDetail() {
        Item item = selectedItem();
        if (item == null) {
            return;
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        new ItemDetailDialog(owner, context, item).open();
        refreshData();
    }
}
