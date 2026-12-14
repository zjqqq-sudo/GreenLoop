package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.greenloop.model.Category;
import com.greenloop.model.Item;
import com.greenloop.model.SearchCondition;
import com.greenloop.model.StatsRow;
import com.greenloop.model.StatsSummary;

/** 数据统计页：平台指标 + 分类/材料报表 + CSV 导出。 */
public class StatsPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final JPanel metrics = new JPanel(new GridLayout(1, 4, 14, 0));
    private final DefaultTableModel categoryModel;
    private final DefaultTableModel materialModel;
    private final JLabel exportHint = Theme.muted(" ");

    public StatsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setOpaque(false);
        setBorder(new EmptyBorder(0, 14, 0, 0));

        metrics.setOpaque(false);

        String[] columns = {"分组", "在架件数", "流转完成件数", "减排量（kg）"};
        String[] materialColumns = {"分组", "流转完成件数", "减排量（kg）"};
        categoryModel = readOnly(columns);
        materialModel = readOnly(materialColumns);
        JTable categoryTable = new JTable(categoryModel);
        JTable materialTable = new JTable(materialModel);
        Theme.styleTable(categoryTable);
        Theme.styleTable(materialTable);
        Theme.columnWidths(categoryTable, 170, 110, 130, 130);
        Theme.columnWidths(materialTable, 170, 130, 130);

        SegmentedTabs tabs = new SegmentedTabs();
        tabs.addTab("category", "按分类统计", wrap(categoryTable));
        tabs.addTab("material", "按材料统计", wrap(materialTable));

        JPanel head = Theme.card(new BorderLayout());
        JPanel left = new JPanel(new BorderLayout(0, 6));
        left.setOpaque(false);
        left.add(Theme.sectionTitle("全平台流转与减排统计"), BorderLayout.NORTH);
        left.add(Theme.muted("减排量 = 重量 × 材料排放因子 × 复用系数 0.90，按流转完成记录累加"),
                BorderLayout.SOUTH);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        JButton refresh = Theme.ghost("刷新数据");
        refresh.addActionListener(e -> refreshData());
        JButton export = Theme.primary("导出 CSV");
        export.addActionListener(e -> exportCsv());
        actions.add(refresh);
        actions.add(export);

        head.add(left, BorderLayout.WEST);
        head.add(actions, BorderLayout.EAST);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(metrics, BorderLayout.NORTH);
        body.add(tabs, BorderLayout.CENTER);

        add(head, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        add(exportHint, BorderLayout.SOUTH);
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

    private JPanel wrap(JTable table) {
        JPanel card = Theme.card(new BorderLayout());
        JScrollPane scroll = UiUtil.scroll(table);
        scroll.setPreferredSize(new Dimension(0, 280));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void refreshData() {
        StatsSummary summary = context.stats().summary();
        metrics.removeAll();
        metrics.add(Theme.metric(String.valueOf(summary.getTotalItems()), "物品总数"));
        metrics.add(Theme.metric(String.valueOf(summary.getCompletedRequests()), "已完成流转"));
        metrics.add(Theme.metric(summary.displayCarbonKg(), "累计减排（kg）"));
        metrics.add(Theme.metric(String.valueOf(summary.getTotalFavorites()), "收藏总数"));
        metrics.revalidate();
        metrics.repaint();

        // 在架件数按分类实时检索统计，避免“新增物品后分类表没变化”的观感
        Map<Long, Integer> onSaleByCategory = new HashMap<>();
        for (Item item : context.items().search(SearchCondition.any())) {
            onSaleByCategory.merge(item.getCategoryId(), 1, Integer::sum);
        }
        Map<String, StatsRow> tradedByName = new HashMap<>();
        for (StatsRow row : context.stats().byCategory()) {
            tradedByName.put(row.getLabel(), row);
        }
        categoryModel.setRowCount(0);
        for (Category category : context.allCategories()) {
            StatsRow traded = tradedByName.get(category.getName());
            categoryModel.addRow(new Object[]{
                    category.getName() + (category.isEnabled() ? "" : "（已停用）"),
                    onSaleByCategory.getOrDefault(category.getId(), 0),
                    traded == null ? 0 : traded.getTradedCount(),
                    traded == null ? "0.00" : traded.displayCarbonKg()
            });
        }
        materialModel.setRowCount(0);
        for (StatsRow row : context.stats().byMaterial()) {
            materialModel.addRow(new Object[]{row.getLabel(), row.getTradedCount(),
                    row.displayCarbonKg()});
        }
    }

    private void exportCsv() {
        try {
            Path directory = Paths.get("data", "export");
            Path file = context.stats().exportCsv(directory);
            exportHint.setText("已导出：" + file.toAbsolutePath());
            UiUtil.info(this, "报表已导出到：\n" + file.toAbsolutePath());
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }
}
