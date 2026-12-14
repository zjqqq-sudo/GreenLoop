package com.greenloop.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

import com.greenloop.model.CirculationRequest;
import com.greenloop.model.FlowStatus;
import com.greenloop.model.Item;
import com.greenloop.util.Result;

/** 流转管理页：我发起的与我收到的两条流程线，覆盖同意/拒绝/撤回/交付/评价全闭环。 */
public class FlowPanel extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final AppContext context;
    private final SegmentedTabs tabs = new SegmentedTabs();

    private final DefaultTableModel outModel;
    private final JTable outTable;
    private final List<CirculationRequest> outRequests = new ArrayList<>();
    private final JLabel outCount = Theme.muted("共 0 条");
    private final JButton cancelButton = Theme.danger("撤回申请");
    private final JButton reviewOutButton = Theme.secondary("评价对方");

    private final DefaultTableModel inModel;
    private final JTable inTable;
    private final List<CirculationRequest> inRequests = new ArrayList<>();
    private final JLabel inCount = Theme.muted("共 0 条");
    private final JButton acceptButton = Theme.primary("同意申请");
    private final JButton rejectButton = Theme.danger("拒绝");
    private final JButton completeButton = Theme.success("确认交付");
    private final JButton reviewInButton = Theme.secondary("评价对方");

    private final Map<Long, String> itemTitles = new HashMap<>();

    public FlowPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(0, 14, 0, 0));

        String[] outColumns = {"申请号", "物品", "物品编号", "发布者", "我方留言", "状态", "申请时间",
                "响应时间"};
        outModel = readOnlyModel(outColumns);
        outTable = new JTable(outModel);
        Theme.styleTable(outTable);
        Theme.columnWidths(outTable, 70, 200, 90, 80, 180, 80, 150, 150);
        outTable.getColumnModel().getColumn(5).setCellRenderer(Theme.statusRenderer());

        String[] inColumns = {"申请号", "物品", "申请人", "对方留言", "状态", "申请时间", "响应时间"};
        inModel = readOnlyModel(inColumns);
        inTable = new JTable(inModel);
        Theme.styleTable(inTable);
        Theme.columnWidths(inTable, 70, 200, 90, 200, 80, 150, 150);
        inTable.getColumnModel().getColumn(4).setCellRenderer(Theme.statusRenderer());

        tabs.addTab("out", "我发起的申请", buildOutgoingTab());
        tabs.addTab("in", "我收到的申请", buildIncomingTab());
        tabs.setOnChange(this::refreshData);
        add(tabs, BorderLayout.CENTER);

        outTable.getSelectionModel().addListSelectionListener(e -> updateOutButtons());
        inTable.getSelectionModel().addListSelectionListener(e -> updateInButtons());
        updateOutButtons();
        updateInButtons();
    }

    private DefaultTableModel readOnlyModel(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JPanel buildOutgoingTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(14, 0, 0, 0));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(Theme.sectionTitle("我发起的申请"));
        left.add(Box.createHorizontalStrut(10));
        left.add(outCount);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        cancelButton.addActionListener(e -> cancelOutgoing());
        reviewOutButton.addActionListener(e -> reviewOutgoing());
        actions.add(reviewOutButton);
        actions.add(cancelButton);

        head.add(left, BorderLayout.WEST);
        head.add(actions, BorderLayout.EAST);

        JPanel card = Theme.card(new BorderLayout());
        JScrollPane scroll = UiUtil.scroll(outTable);
        scroll.setPreferredSize(new Dimension(0, 320));
        card.add(scroll, BorderLayout.CENTER);

        panel.add(head, BorderLayout.NORTH);
        panel.add(card, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildIncomingTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(14, 0, 0, 0));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(Theme.sectionTitle("我收到的申请"));
        left.add(Box.createHorizontalStrut(10));
        left.add(inCount);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        acceptButton.addActionListener(e -> acceptIncoming());
        rejectButton.addActionListener(e -> rejectIncoming());
        completeButton.addActionListener(e -> completeIncoming());
        reviewInButton.addActionListener(e -> reviewIncoming());
        actions.add(reviewInButton);
        actions.add(completeButton);
        actions.add(rejectButton);
        actions.add(acceptButton);

        head.add(left, BorderLayout.WEST);
        head.add(actions, BorderLayout.EAST);

        JPanel card = Theme.card(new BorderLayout());
        JScrollPane scroll = UiUtil.scroll(inTable);
        scroll.setPreferredSize(new Dimension(0, 320));
        card.add(scroll, BorderLayout.CENTER);

        panel.add(head, BorderLayout.NORTH);
        panel.add(card, BorderLayout.CENTER);
        return panel;
    }

    @Override
    public void refreshData() {
        itemTitles.clear();
        loadOutgoing();
        loadIncoming();
    }

    private void loadOutgoing() {
        outRequests.clear();
        outRequests.addAll(context.flows().listMine(context.userId()));
        outModel.setRowCount(0);
        for (CirculationRequest request : outRequests) {
            outModel.addRow(new Object[]{
                    request.getId(),
                    itemTitle(request.getItemId()),
                    request.getItemId(),
                    context.nickOf(request.getOwnerId()),
                    display(request.getMessage()),
                    request.getStatus().label(),
                    UiUtil.time(request.getCreatedAt()),
                    UiUtil.time(request.getRespondAt())
            });
        }
        outCount.setText("共 " + outRequests.size() + " 条");
        updateOutButtons();
    }

    private void loadIncoming() {
        inRequests.clear();
        inRequests.addAll(context.flows().listIncoming(context.userId()));
        inModel.setRowCount(0);
        for (CirculationRequest request : inRequests) {
            inModel.addRow(new Object[]{
                    request.getId(),
                    itemTitle(request.getItemId()),
                    context.nickOf(request.getRequesterId()),
                    display(request.getMessage()),
                    request.getStatus().label(),
                    UiUtil.time(request.getCreatedAt()),
                    UiUtil.time(request.getRespondAt())
            });
        }
        inCount.setText("共 " + inRequests.size() + " 条");
        updateInButtons();
    }

    private String itemTitle(long itemId) {
        String cached = itemTitles.get(itemId);
        if (cached != null) {
            return cached;
        }
        String title = "物品#" + itemId;
        Result<Item> result = context.items().getById(itemId);
        if (result.isOk() && result.getData() != null) {
            title = result.getData().getTitle();
        }
        itemTitles.put(itemId, title);
        return title;
    }

    private String display(String text) {
        return text == null || text.trim().isEmpty() ? "-" : text;
    }

    private CirculationRequest selectedOut() {
        int row = outTable.getSelectedRow();
        if (row < 0 || row >= outRequests.size()) {
            return null;
        }
        return outRequests.get(outTable.convertRowIndexToModel(row));
    }

    private CirculationRequest selectedIn() {
        int row = inTable.getSelectedRow();
        if (row < 0 || row >= inRequests.size()) {
            return null;
        }
        return inRequests.get(inTable.convertRowIndexToModel(row));
    }

    private void updateOutButtons() {
        CirculationRequest request = selectedOut();
        cancelButton.setEnabled(request != null && request.getStatus() == FlowStatus.PENDING);
        reviewOutButton.setEnabled(request != null && canReview(request));
    }

    private void updateInButtons() {
        CirculationRequest request = selectedIn();
        boolean pending = request != null && request.getStatus() == FlowStatus.PENDING;
        acceptButton.setEnabled(pending);
        rejectButton.setEnabled(pending);
        completeButton.setEnabled(request != null && request.getStatus() == FlowStatus.ACCEPTED);
        reviewInButton.setEnabled(request != null && canReview(request));
    }

    private boolean canReview(CirculationRequest request) {
        return request.canReview(context.userId())
                && !context.reviews().hasReviewed(request.getId(), context.userId());
    }

    private void cancelOutgoing() {
        CirculationRequest request = selectedOut();
        if (request == null || !UiUtil.confirm(this, "确定撤回这条申请吗？")) {
            return;
        }
        try {
            Result<Void> result = context.flows().cancel(request.getId(), context.userId());
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void reviewOutgoing() {
        CirculationRequest request = selectedOut();
        if (request == null) {
            return;
        }
        openReview(request);
    }

    private void acceptIncoming() {
        CirculationRequest request = selectedIn();
        if (request == null) {
            return;
        }
        if (!UiUtil.confirm(this, "同意后物品将锁定给对方，其余待回应申请会被自动拒绝。继续吗？")) {
            return;
        }
        try {
            Result<Void> result = context.flows().accept(request.getId(), context.userId());
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            UiUtil.info(this, "已同意，等待线下交付后确认完成");
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void rejectIncoming() {
        CirculationRequest request = selectedIn();
        if (request == null) {
            return;
        }
        String reason = UiUtil.ask(this, "拒绝申请", "填写拒绝理由（可留空）：");
        if (reason == null) {
            return;
        }
        try {
            Result<Void> result = context.flows().reject(request.getId(), context.userId(), reason);
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void completeIncoming() {
        CirculationRequest request = selectedIn();
        if (request == null) {
            return;
        }
        if (!UiUtil.confirm(this, "确认已完成线下交付？确认后物品置为已流转并写入减排记录。")) {
            return;
        }
        try {
            Result<Void> result = context.flows().complete(request.getId(), context.userId());
            if (!result.isOk()) {
                UiUtil.error(this, result.getMessage());
                return;
            }
            UiUtil.info(this, "流转完成，可以互相评价了");
            refreshData();
        } catch (RuntimeException e) {
            UiUtil.handle(this, e);
        }
    }

    private void reviewIncoming() {
        CirculationRequest request = selectedIn();
        if (request == null) {
            return;
        }
        openReview(request);
    }

    private void openReview(CirculationRequest request) {
        long counterpart = request.counterpartOf(context.userId());
        ReviewDialog dialog = new ReviewDialog(SwingUtilities.getWindowAncestor(this), context,
                request.getId(), context.nickOf(counterpart));
        dialog.open();
        refreshData();
    }
}
