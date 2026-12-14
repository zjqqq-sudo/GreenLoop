package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import com.greenloop.model.Category;
import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.Material;

/** 发布/修改物品弹窗：构造即校验，非法输入不会关闭窗口。 */
public class ItemEditorDialog extends PopupDialog {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final Item existing;

    private final JTextField titleField = Theme.textField(18);
    private final JComboBox<Category> categoryBox = new JComboBox<>();
    private final JTextField priceField = Theme.textField(8);
    private final JComboBox<Integer> conditionBox = new JComboBox<>(new Integer[]{1, 2, 3, 4, 5});
    private final JTextField weightField = Theme.textField(8);
    private final JComboBox<Material> materialBox = new JComboBox<>(Material.values());
    private final JTextField tagsField = Theme.textField(18);
    private final JTextArea descArea = UiUtil.textArea(4);

    private ItemForm result;

    public ItemEditorDialog(Window owner, AppContext context, Item existing) {
        super(owner, existing == null ? "发布闲置物品" : "修改物品", 600, 620);
        this.context = context;
        this.existing = existing;

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setOpaque(false);
        root.setBorder(new EmptyBorder(2, 20, 18, 20));

        for (Category category : context.categories()) {
            categoryBox.addItem(category);
        }
        categoryBox.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                                                                   int index, boolean selected,
                                                                   boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                if (value instanceof Category) {
                    setText(((Category) value).getName());
                }
                return this;
            }
        });
        materialBox.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                                                                   int index, boolean selected,
                                                                   boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                if (value instanceof Material) {
                    Material material = (Material) value;
                    setText(material.label() + "（因子 " + material.factor() + "）");
                }
                return this;
            }
        });
        conditionBox.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                                                                   int index, boolean selected,
                                                                   boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                setText(value + " 成");
                return this;
            }
        });

        JPanel grid = new JPanel(new GridLayout(0, 2, 18, 14));
        grid.setOpaque(false);
        grid.add(Theme.field("物品名称 *", titleField));
        grid.add(Theme.field("分类 *", categoryBox));
        grid.add(Theme.field("期望价格（元）", priceField));
        grid.add(Theme.field("成色", conditionBox));
        grid.add(Theme.field("重量（克）*", weightField));
        grid.add(Theme.field("材料 *", materialBox));
        grid.add(Theme.field("标签（逗号分隔，最多 5 个）", tagsField));
        grid.add(Theme.field("说明", Theme.muted("材料影响减排估算")));

        JPanel descWrap = new JPanel(new BorderLayout(0, 6));
        descWrap.setOpaque(false);
        descWrap.add(Theme.muted("物品描述（不超过 500 字）"), BorderLayout.NORTH);
        JScrollPane descScroll = UiUtil.scroll(descArea);
        descScroll.setPreferredSize(new Dimension(0, 96));
        descWrap.add(descScroll, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 15));
        center.setOpaque(false);
        center.add(grid, BorderLayout.NORTH);
        center.add(descWrap, BorderLayout.CENTER);

        JPanel card = Theme.card(new BorderLayout());
        card.add(center, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancel = Theme.ghost("取消");
        cancel.addActionListener(e -> closeSmooth());
        JButton ok = Theme.primary(existing == null ? "确认发布" : "保存修改");
        ok.setFont(Theme.font(Font.BOLD, 13));
        ok.addActionListener(e -> submit());
        footer.add(cancel);
        footer.add(ok);

        root.add(card, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        content().add(root, BorderLayout.CENTER);

        getRootPane().setDefaultButton(ok);
        prefill();
    }

    private void prefill() {
        if (existing == null) {
            priceField.setText("0");
            weightField.setText("500");
            conditionBox.setSelectedItem(4);
            materialBox.setSelectedItem(Material.PAPER);
            return;
        }
        titleField.setText(existing.getTitle());
        priceField.setText(String.format("%.2f", existing.getPriceCents() / 100.0));
        weightField.setText(String.valueOf(existing.getWeightG()));
        conditionBox.setSelectedItem(existing.getConditionLevel());
        materialBox.setSelectedItem(existing.getMaterial());
        tagsField.setText(String.join(",", existing.getTags()));
        descArea.setText(existing.getDescription());
        for (int i = 0; i < categoryBox.getItemCount(); i++) {
            if (categoryBox.getItemAt(i).getId() == existing.getCategoryId()) {
                categoryBox.setSelectedIndex(i);
                break;
            }
        }
    }

    /** 弹出对话框，确认后返回表单；取消返回 null。 */
    public static ItemForm open(Window owner, AppContext context, Item existing) {
        ItemEditorDialog dialog = new ItemEditorDialog(owner, context, existing);
        dialog.open();
        return dialog.result;
    }

    private void submit() {
        Category category = (Category) categoryBox.getSelectedItem();
        if (category == null) {
            UiUtil.error(this, "请先选择物品分类");
            return;
        }
        try {
            long priceCents = UiUtil.toCents(priceField.getText());
            int weight = Integer.parseInt(weightField.getText().trim());
            List<String> tags = new ArrayList<>();
            for (String tag : tagsField.getText().split("[,，]")) {
                if (!tag.trim().isEmpty()) {
                    tags.add(tag.trim());
                }
            }
            Material material = (Material) materialBox.getSelectedItem();
            result = new ItemForm(category.getId(), titleField.getText(), descArea.getText(),
                    priceCents, (Integer) conditionBox.getSelectedItem(), weight, material, tags,
                    existing == null ? null : existing.getImagePath());
            dispose();
        } catch (NumberFormatException e) {
            UiUtil.error(this, "价格与重量必须是数字");
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    /** 供截图工具使用：直接填充示例内容，不触发任何写操作。 */
    public void fillForPreview() {
        titleField.setText("高等数学（第七版）上册");
        priceField.setText("15.00");
        weightField.setText("450");
        conditionBox.setSelectedItem(4);
        materialBox.setSelectedItem(Material.PAPER);
        tagsField.setText("教材,考研");
        descArea.setText("笔记完整，无缺页，适合大一下学期使用。");
        if (categoryBox.getItemCount() > 0) {
            categoryBox.setSelectedIndex(0);
        }
    }
}
