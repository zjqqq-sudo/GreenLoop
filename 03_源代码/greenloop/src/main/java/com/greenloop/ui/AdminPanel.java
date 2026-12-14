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
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.greenloop.model.Category;
import com.greenloop.model.Item;
import com.greenloop.model.UserSnapshot;
import com.greenloop.util.Result;

/** 管理员后台：用户管理、违规物品下架、分类维护。 */
public class AdminPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final AppContext context;

    private final DefaultTableModel userModel;
    private final JTable userTable;
    private final List<UserSnapshot> users = new ArrayList<>();
    private final JLabel userCount = Theme.muted("共 0 人");
    private final JButton enableUserButton = Theme.success("启用账号");
    private final JButton disableUserButton = Theme.danger("停用账号");

    private final DefaultTableModel itemModel;
    private final JTable itemTable;
    private final List<Item> items = new ArrayList<>();
    private final JLabel itemCount = Theme.muted("共 0 件");

    private final DefaultTableModel categoryModel;
    private final JTable categoryTable;
    private final List<Category> categories = new ArrayList<>();
    private final JLabel categoryCount = Theme.muted("共 0 个");
    private final JButton enableCategoryButton = Theme.success("启用分类");
    private final JButton disableCategoryButton = Theme.danger("停用分类");

    public AdminPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(0, 14, 0, 0));

        userModel = readOnly(new String[]{"编号", "登录名", "昵称", "角色", "信用分", "状态"});
        userTable = new JTable(userModel);
        Theme.styleTable(userTable);
        Theme.columnWidths(userTable, 60, 150, 150, 100, 100, 100);
        userTable.getColumnModel().getColumn(5).setCellRenderer(Theme.statusRenderer());

        itemModel = readOnly(new String[]{"编号", "标题", "发布者", "价格", "状态", "流转次数"});
        itemTable = new JTable(itemModel);
        Theme.styleTable(itemTable);
        Theme.columnWidths(itemTable, 60, 280, 110, 110, 90, 100);
        itemTable.getColumnModel().getColumn(4).setCellRenderer(Theme.statusRenderer());

        categoryModel = readOnly(new String[]{"编号", "分类名称", "排序", "状态"});
        categoryTable = new JTable(categoryModel);
        Theme.styleTable(categoryTable);
        Theme.columnWidths(categoryTable, 60, 240, 90, 100);
        categoryTable.getColumnModel().getColumn(3).setCellRenderer(Theme.statusRenderer());

        SegmentedTabs tabs = new SegmentedTabs();
        tabs.addTab("user", "用户管理", buildUserTab());
        tabs.addTab("item", "物品管理", buildItemTab());
        tabs.addTab("category", "分类维护", buildCategoryTab());
        tabs.setOnChange(this::refreshData);
        add(tabs, BorderLayout.CENTER);

        userTable.getSelectionModel().addListSelectionListener(e -> updateUserButtons());
        categoryTable.getSelectionModel().addListSelectionListener(e -> updateCategoryButtons());
        updateUserButtons();
        updateCategoryButtons();
    }

    private DefaultTableModel readOnly(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JPanel tabShell(String title, JLabel count, JPanel actions, JTable table) {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(14, 0, 0, 0));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(Theme.sectionTitle(title));
        left.add(Box.createHorizontalStrut(10));
        left.add(count);
        head.add(left, BorderLayout.WEST);
        head.add(actions, BorderLayout.EAST);

        JPanel card = Theme.card(new BorderLayout());
        JScrollPane scroll = UiUtil.scroll(table);
        scroll.setPreferredSize(new Dimension(0, 330));
        card.add(scroll, BorderLayout.CENTER);

        panel.add(head, BorderLayout.NORTH);
        panel.add(card, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildUserTab() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        enableUserButton.addActionListener(e -> setUserEnabled(true));
        disableUserButton.addActionListener(e -> setUserEnabled(false));
        actions.add(enableUserButton);
        actions.add(disableUserButton);
        return tabShell("平台用户", userCount, actions, userTable);
    }

    private JPanel buildItemTab() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton refresh = Theme.ghost("刷新");
        refresh.addActionListener(e -> refreshData());
        JButton offShelf = Theme.danger("强制下架");
        offShelf.addActionListener(e -> forceOffShelf());
        actions.add(refresh);
        actions.add(offShelf);
        return tabShell("全平台物品", itemCount, actions, itemTable);
    }

    private JPanel buildCategoryTab() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton add = Theme.primary("新增分类");
        add.addActionListener(e -> addCategory());
        enableCategoryButton.addActionListener(e -> setCategoryEnabled(true));
        disableCategoryButton.addActionListener(e -> setCategoryEnabled(false));
        actions.add(enableCategoryButton);
        actions.add(disableCategoryButton);
        actions.add(add);
        return tabShell("物品分类", categoryCount, actions, categoryTable);
    }

    @Override
    public void refreshData() {
        users.clear();
        users.addAll(context.admin().listUsers());
        userModel.setRowCount(0);
        for (UserSnapshot user : users) {
            userModel.addRow(new Object[]{
                    user.getId(),
                    user.getLoginName(),
                    user.getNickName(),
                    user.isAdmin() ? "管理员" : "学生",
                    user.getCreditScore(),
                    user.isActive() ? "正常" : "已停用"
            });
        }
        userCount.setText("共 " + users.size() + " 人");

        items.clear();
        items.addAll(context.admin().listAllItems(null));
        itemModel.setRowCount(0);
        for (Item item : items) {
            itemModel.addRow(new Object[]{
                    item.getId(),
                    item.getTitle(),
                    context.nickOf(item.getOwnerId()),
                    item.displayPrice(),
                    item.getStatus().label(),
                    item.getTradeCount()
            });
        }
        itemCount.setText("共 " + items.size() + " 件");

        categories.clear();
        categories.addAll(context.admin().listCategories());
        categoryModel.setRowCount(0);
        int enabledCount = 0;
        for (Category category : categories) {
            if (category.isEnabled()) {
                enabledCount++;
            }
            categoryModel.addRow(new Object[]{
                    category.getId(),
                    category.getName(),
                    category.getSortNo(),
                    category.isEnabled() ? "启用" : "停用"
            });
        }
        categoryCount.setText("共 " + categories.size() + " 个（启用 " + enabledCount + "）");
        updateUserButtons();
        updateCategoryButtons();
    }

    private UserSnapshot selectedUser() {
        int row = userTable.getSelectedRow();
        if (row < 0 || row >= users.size()) {
            return null;
        }
        return users.get(userTable.convertRowIndexToModel(row));
    }

    private Item selectedItem() {
        int row = itemTable.getSelectedRow();
        if (row < 0 || row >= items.size()) {
            return null;
        }
        return items.get(itemTable.convertRowIndexToModel(row));
    }

    private Category selectedCategory() {
        int row = categoryTable.getSelectedRow();
        if (row < 0 || row >= categories.size()) {
            return null;
        }
        return categories.get(categoryTable.convertRowIndexToModel(row));
    }

    private void updateUserButtons() {
        UserSnapshot user = selectedUser();
        enableUserButton.setEnabled(user != null && !user.isActive());
        disableUserButton.setEnabled(user != null && user.isActive());
    }

    private void updateCategoryButtons() {
        Category category = selectedCategory();
        enableCategoryButton.setEnabled(category != null && !category.isEnabled());
        disableCategoryButton.setEnabled(category != null && category.isEnabled());
    }

    private void setUserEnabled(boolean enabled) {
        UserSnapshot user = selectedUser();
        if (user == null) {
            return;
        }
        String action = enabled ? "启用" : "停用";
        if (!UiUtil.confirm(this, "确定" + action + "账号「" + user.getNickName() + "」吗？")) {
            return;
        }
        try {
            Result<Void> result = context.admin().setUserEnabled(context.userId(), user.getId(),
                    enabled);
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            context.refreshUsers();
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void forceOffShelf() {
        Item item = selectedItem();
        if (item == null) {
            return;
        }
        String reason = UiUtil.ask(this, "强制下架", "填写下架理由（必填，将记入操作日志）：");
        if (reason == null) {
            return;
        }
        try {
            Result<Void> result = context.admin().forceOffShelf(item.getId(), reason);
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            UiUtil.info(this, "已下架「" + item.getTitle() + "」");
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void addCategory() {
        String name = UiUtil.ask(this, "新增分类", "分类名称（2-10 字）：");
        if (name == null) {
            return;
        }
        String sortText = UiUtil.ask(this, "新增分类", "排序号（数字，越小越靠前）：");
        if (sortText == null) {
            return;
        }
        try {
            int sortNo = Integer.parseInt(sortText.trim());
            Result<Long> result = context.admin().addCategory(name, sortNo);
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            refreshData();
        } catch (NumberFormatException e) {
            UiUtil.error(this, "排序号必须是整数");
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void setCategoryEnabled(boolean enabled) {
        Category category = selectedCategory();
        if (category == null) {
            return;
        }
        try {
            Result<Void> result = context.admin().setCategoryEnabled(category.getId(), enabled);
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }
}
