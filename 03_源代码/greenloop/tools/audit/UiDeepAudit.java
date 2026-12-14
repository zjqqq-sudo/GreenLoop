package audit;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import com.greenloop.app.AppAssembly;
import com.greenloop.model.FlowStatus;
import com.greenloop.model.UserSnapshot;
import com.greenloop.ui.AppContext;
import com.greenloop.ui.FlowPanel;
import com.greenloop.ui.MainFrame;
import com.greenloop.ui.MyItemsPanel;

/**
 * 界面深度自检：盯着"按钮启用态"与"真实点击后数据是否一致"这两类最容易出问题的环节。
 *
 * <p>与 UiAudit 的分工：UiAudit 看页面/分段/对话框是否只显示一个、行数是否与服务一致；
 * 本类逐行选中表格，断言按钮启用态是否与业务状态严格对应，并真实点击一次
 * 「停用账号」「启用账号」「强制下架」，用服务层复核结果是否落库。</p>
 *
 * <p>用法：java -cp "GreenLoop-1.0.0.jar;classes" audit.UiDeepAudit &lt;演示库&gt; &lt;工作副本&gt;</p>
 */
public final class UiDeepAudit {

    private static int pass;
    private static int fail;
    private static final StringBuilder LOG = new StringBuilder();

    private static volatile boolean autoReply = true;
    private static final List<String> DIALOGS = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path source = Paths.get(args[0]);
        Path work = Paths.get(args[1]);
        Files.createDirectories(work.getParent());
        Files.copy(source, work, StandardCopyOption.REPLACE_EXISTING);

        startDialogReplier();
        startWatchdog(150);

        AppContext ctx = AppAssembly.assemble(work.toString());
        UserSnapshot zhang = ctx.auth().login("zhangjiaqi", "Passw0rd2026").getData();
        ctx.setCurrentUser(zhang);

        MainFrame[] holder = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            holder[0] = new MainFrame(ctx);
            holder[0].setSize(1280, 800);
            holder[0].setVisible(true);
        });
        MainFrame frame = holder[0];
        Thread.sleep(400);

        section("一、我的物品：三个动作按钮逐行启用态");
        SwingUtilities.invokeAndWait(() -> frame.selectPage("mine"));
        Thread.sleep(400);
        MyItemsPanel mine = (MyItemsPanel) frame.page("mine");
        JTable mineTable = field(mine, "table");
        JButton edit = field(mine, "editButton");
        JButton offShelf = field(mine, "offShelfButton");
        JButton onSale = field(mine, "onSaleButton");
        check("我的物品 4 行", mineTable.getRowCount() == 4, mineTable.getRowCount() + " 行");
        int onSaleRows = 0;
        int tradedRows = 0;
        int offRows = 0;
        for (int row = 0; row < mineTable.getRowCount(); row++) {
            final int r = row;
            SwingUtilities.invokeAndWait(() -> mineTable.setRowSelectionInterval(r, r));
            Thread.sleep(60);
            String status = String.valueOf(mineTable.getValueAt(row, 5));
            boolean editOn = onEdt(edit::isEnabled);
            boolean offOn = onEdt(offShelf::isEnabled);
            boolean backOn = onEdt(onSale::isEnabled);
            if ("在架".equals(status)) {
                onSaleRows++;
                check("第 " + (row + 1) + " 行「在架」→ 修改/下架可用、重新上架禁用",
                        editOn && offOn && !backOn,
                        "修改=" + editOn + " 下架=" + offOn + " 重新上架=" + backOn);
            } else if ("已流转".equals(status)) {
                tradedRows++;
                check("第 " + (row + 1) + " 行「已流转」→ 三个按钮全禁用",
                        !editOn && !offOn && !backOn,
                        "修改=" + editOn + " 下架=" + offOn + " 重新上架=" + backOn);
            } else if ("已下架".equals(status)) {
                offRows++;
                check("第 " + (row + 1) + " 行「已下架」→ 仅重新上架可用",
                        backOn && !offOn && !editOn,
                        "修改=" + editOn + " 下架=" + offOn + " 重新上架=" + backOn);
            }
        }
        check("4 行覆盖在架/已流转/已下架三类状态",
                onSaleRows + tradedRows + offRows == 4,
                "在架 " + onSaleRows + "、已流转 " + tradedRows + "、已下架 " + offRows);
        SwingUtilities.invokeAndWait(mineTable::clearSelection);
        Thread.sleep(60);
        check("清空选择后三个按钮全禁用",
                !onEdt(edit::isEnabled) && !onEdt(offShelf::isEnabled) && !onEdt(onSale::isEnabled), "");

        section("二、流转管理：我发起的申请");
        SwingUtilities.invokeAndWait(() -> frame.selectPage("flow"));
        Thread.sleep(400);
        FlowPanel flow = (FlowPanel) frame.page("flow");
        JTable outTable = field(flow, "outTable");
        JButton cancelButton = field(flow, "cancelButton");
        JButton reviewOut = field(flow, "reviewOutButton");
        check("我发起的申请有数据", outTable.getRowCount() > 0, outTable.getRowCount() + " 行");
        for (int row = 0; row < outTable.getRowCount(); row++) {
            final int r = row;
            SwingUtilities.invokeAndWait(() -> outTable.setRowSelectionInterval(r, r));
            Thread.sleep(60);
            String status = String.valueOf(outTable.getValueAt(row, 5));
            long reqId = Long.parseLong(String.valueOf(outTable.getValueAt(row, 0)));
            boolean cancelOn = onEdt(cancelButton::isEnabled);
            boolean expectCancel = "待回应".equals(status);
            check("申请 #" + reqId + "（" + status + "）撤回按钮" + (expectCancel ? "可用" : "禁用"),
                    cancelOn == expectCancel, "实际=" + cancelOn);
            boolean reviewOn = onEdt(reviewOut::isEnabled);
            boolean expectReview = expectCanReview(ctx, reqId, zhang.getId(), true);
            check("申请 #" + reqId + " 评价按钮启用态与服务口径一致",
                    reviewOn == expectReview, "界面=" + reviewOn + " 服务=" + expectReview);
        }

        section("三、流转管理：我收到的申请");
        Object tabsObject = field(flow, "tabs");
        com.greenloop.ui.SegmentedTabs tabs = (com.greenloop.ui.SegmentedTabs) tabsObject;
        SwingUtilities.invokeAndWait(() -> tabs.select("in"));
        Thread.sleep(250);
        JTable inTable = field(flow, "inTable");
        JButton accept = field(flow, "acceptButton");
        JButton reject = field(flow, "rejectButton");
        JButton complete = field(flow, "completeButton");
        JButton reviewIn = field(flow, "reviewInButton");
        check("我收到的申请有数据", inTable.getRowCount() > 0, inTable.getRowCount() + " 行");
        for (int row = 0; row < inTable.getRowCount(); row++) {
            final int r = row;
            SwingUtilities.invokeAndWait(() -> inTable.setRowSelectionInterval(r, r));
            Thread.sleep(60);
            String status = String.valueOf(inTable.getValueAt(row, 4));
            long reqId = Long.parseLong(String.valueOf(inTable.getValueAt(row, 0)));
            boolean pending = "待回应".equals(status);
            boolean accepted = "已同意".equals(status);
            check("申请 #" + reqId + "（" + status + "）同意/拒绝按钮" + (pending ? "可用" : "禁用"),
                    onEdt(accept::isEnabled) == pending && onEdt(reject::isEnabled) == pending,
                    "同意=" + onEdt(accept::isEnabled) + " 拒绝=" + onEdt(reject::isEnabled));
            check("申请 #" + reqId + " 确认交付按钮" + (accepted ? "可用" : "禁用"),
                    onEdt(complete::isEnabled) == accepted, "实际=" + onEdt(complete::isEnabled));
            boolean expectReview = expectCanReview(ctx, reqId, zhang.getId(), false);
            check("申请 #" + reqId + " 评价按钮启用态与服务口径一致",
                    onEdt(reviewIn::isEnabled) == expectReview,
                    "界面=" + onEdt(reviewIn::isEnabled) + " 服务=" + expectReview);
        }

        section("四、管理后台：按钮启用态与真实点击");
        UserSnapshot admin = ctx.auth().login("admin", "Admin@123456").getData();
        SwingUtilities.invokeAndWait(frame::dispose);
        ctx.setCurrentUser(admin);
        MainFrame[] adminHolder = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            adminHolder[0] = new MainFrame(ctx);
            adminHolder[0].setSize(1280, 800);
            adminHolder[0].setVisible(true);
            adminHolder[0].selectPage("admin");
        });
        MainFrame adminFrame = adminHolder[0];
        Thread.sleep(500);
        Object adminPanel = adminFrame.page("admin");
        JTable userTable = field(adminPanel, "userTable");
        JButton enableUser = field(adminPanel, "enableUserButton");
        JButton disableUser = field(adminPanel, "disableUserButton");
        JTable categoryTable = field(adminPanel, "categoryTable");
        JButton enableCategory = field(adminPanel, "enableCategoryButton");
        JButton disableCategory = field(adminPanel, "disableCategoryButton");
        JTable itemTable = field(adminPanel, "itemTable");
        JButton forceOff = buttonByText(adminFrame.page("admin"), "强制下架");

        SwingUtilities.invokeAndWait(userTable::clearSelection);
        Thread.sleep(60);
        check("未选用户时启用/停用皆禁用",
                !onEdt(enableUser::isEnabled) && !onEdt(disableUser::isEnabled), "");
        for (int row = 0; row < userTable.getRowCount(); row++) {
            final int r = row;
            SwingUtilities.invokeAndWait(() -> userTable.setRowSelectionInterval(r, r));
            Thread.sleep(50);
            boolean active = "正常".equals(String.valueOf(userTable.getValueAt(row, 5)));
            check("用户 " + userTable.getValueAt(row, 1) + (active ? "（正常）" : "（已停用）")
                            + "→ 停用/启用按钮互补",
                    onEdt(disableUser::isEnabled) == active && onEdt(enableUser::isEnabled) == !active,
                    "停用=" + onEdt(disableUser::isEnabled) + " 启用=" + onEdt(enableUser::isEnabled));
        }

        SwingUtilities.invokeAndWait(categoryTable::clearSelection);
        Thread.sleep(60);
        check("未选分类时启用/停用皆禁用",
                !onEdt(enableCategory::isEnabled) && !onEdt(disableCategory::isEnabled), "");
        int catEnabled = 0;
        for (int row = 0; row < categoryTable.getRowCount(); row++) {
            final int r = row;
            SwingUtilities.invokeAndWait(() -> categoryTable.setRowSelectionInterval(r, r));
            Thread.sleep(50);
            boolean enabled = "启用".equals(String.valueOf(categoryTable.getValueAt(row, 3)));
            if (enabled) {
                catEnabled++;
            }
            check("分类「" + categoryTable.getValueAt(row, 1) + "」" + (enabled ? "（启用）" : "（停用）")
                            + "→ 停用/启用按钮互补",
                    onEdt(disableCategory::isEnabled) == enabled
                            && onEdt(enableCategory::isEnabled) == !enabled, "");
        }
        check("分类计数与启用行数一致", catEnabled == 6, "启用 " + catEnabled + " 行");

        // 真实点击：新增一个临时账号，在界面上把它停用再启用，全程用服务复核
        ctx.auth().register("deep_probe", "Passw0rd2026", "深度自检账号");
        SwingUtilities.invokeAndWait(() -> invoke(adminPanel, "refreshData"));
        Thread.sleep(300);
        int probeRow = -1;
        for (int row = 0; row < userTable.getRowCount(); row++) {
            if ("deep_probe".equals(String.valueOf(userTable.getValueAt(row, 1)))) {
                probeRow = row;
            }
        }
        check("界面用户表出现新注册账号 deep_probe", probeRow >= 0, "行=" + (probeRow + 1));
        if (probeRow >= 0) {
            final int r = probeRow;
            SwingUtilities.invokeAndWait(() -> userTable.setRowSelectionInterval(r, r));
            Thread.sleep(80);
            SwingUtilities.invokeAndWait(disableUser::doClick);
            Thread.sleep(1200);
            boolean dbActive = ctx.admin().listUsers().stream()
                    .filter(u -> "deep_probe".equals(u.getLoginName()))
                    .findFirst().map(UserSnapshot::isActive).orElse(true);
            check("点「停用账号」后服务层确认为已停用", !dbActive, "active=" + dbActive);
            int probeRow2 = -1;
            for (int row = 0; row < userTable.getRowCount(); row++) {
                if ("deep_probe".equals(String.valueOf(userTable.getValueAt(row, 1)))) {
                    probeRow2 = row;
                }
            }
            check("停用后表格状态列显示「已停用」",
                    probeRow2 >= 0 && "已停用".equals(String.valueOf(userTable.getValueAt(probeRow2, 5))),
                    probeRow2 >= 0 ? String.valueOf(userTable.getValueAt(probeRow2, 5)) : "行丢失");
            if (probeRow2 >= 0) {
                final int rr = probeRow2;
                SwingUtilities.invokeAndWait(() -> userTable.setRowSelectionInterval(rr, rr));
                Thread.sleep(80);
                check("重新选中已停用行后「启用」可用、「停用」禁用",
                        onEdt(enableUser::isEnabled) && !onEdt(disableUser::isEnabled),
                        "启用=" + onEdt(enableUser::isEnabled) + " 停用=" + onEdt(disableUser::isEnabled));
            }
            if (probeRow2 >= 0) {
                final int r2 = probeRow2;
                SwingUtilities.invokeAndWait(() -> userTable.setRowSelectionInterval(r2, r2));
                Thread.sleep(80);
                SwingUtilities.invokeAndWait(enableUser::doClick);
                Thread.sleep(1200);
                boolean backActive = ctx.admin().listUsers().stream()
                        .filter(u -> "deep_probe".equals(u.getLoginName()))
                        .findFirst().map(UserSnapshot::isActive).orElse(false);
                check("点「启用账号」后恢复为正常", backActive, "active=" + backActive);
            }
        }

        // 真实点击：强制下架（需要输入理由，自动应答器填一个）
        int targetRow = -1;
        for (int row = 0; row < itemTable.getRowCount(); row++) {
            if ("在架".equals(String.valueOf(itemTable.getValueAt(row, 4)))) {
                targetRow = row;
                break;
            }
        }
        check("物品表存在在架物品可下架", targetRow >= 0, "行=" + (targetRow + 1));
        if (targetRow >= 0) {
            final int r = targetRow;
            String title = String.valueOf(itemTable.getValueAt(r, 1));
            long itemId = Long.parseLong(String.valueOf(itemTable.getValueAt(r, 0)));
            SwingUtilities.invokeAndWait(() -> itemTable.setRowSelectionInterval(r, r));
            Thread.sleep(80);
            SwingUtilities.invokeAndWait(forceOff::doClick);
            Thread.sleep(1500);
            String status = ctx.items().getById(itemId).getData().getStatus().label();
            check("点「强制下架」后「" + title + "」状态变为已下架",
                    "已下架".equals(status), status);
            boolean hidden = ctx.items().search(new com.greenloop.model.SearchCondition(
                    0, title, 0, Long.MAX_VALUE)).stream().noneMatch(i -> i.getId() == itemId);
            check("强制下架后不再出现在检索结果", hidden, "已隐藏=" + hidden);
        }

        SwingUtilities.invokeAndWait(adminFrame::dispose);
        System.out.println(LOG);
        System.out.println("==============================================");
        System.out.println("合计：" + (pass + fail) + " 项，通过 " + pass + " 项，失败 " + fail + " 项");
        System.out.println(fail == 0 ? "结论：界面深度自检全部通过" : "结论：存在失败项");
        System.out.println("期间自动应答的弹窗：" + DIALOGS);
        System.exit(fail == 0 ? 0 : 1);
    }

    /** 自动应答模态弹窗：优先点默认按钮，其次找「是/确定/OK」。 */
    private static void startDialogReplier() {
        Thread thread = new Thread(() -> {
            while (autoReply) {
                try {
                    for (Window window : Window.getWindows()) {
                        if (!(window instanceof JDialog) || !window.isShowing()) {
                            continue;
                        }
                        JDialog dialog = (JDialog) window;
                        if (!dialog.isModal()) {
                            continue;
                        }
                        String text = dialog.getTitle() + " | " + collectText(dialog);
                        if (!DIALOGS.contains(text)) {
                            DIALOGS.add(text);
                            debug("发现弹窗：" + text);
                        }
                        JTextField input = firstField(dialog);
                        if (input != null && input.getText().isEmpty()) {
                            SwingUtilities.invokeLater(() -> input.setText("界面深度自检下架"));
                            Thread.sleep(150);
                        }
                        JButton target = null;
                        javax.swing.JRootPane root = dialog.getRootPane();
                        if (root != null && root.getDefaultButton() instanceof JButton) {
                            target = (JButton) root.getDefaultButton();
                        }
                        if (target == null) {
                            for (JButton button : collect(dialog, JButton.class)) {
                                String label = button.getText() == null ? "" : button.getText();
                                if (label.startsWith("是") || label.startsWith("确定")
                                        || label.startsWith("OK") || label.startsWith("Yes")) {
                                    target = button;
                                    break;
                                }
                            }
                        }
                        if (target != null) {
                            final JButton click = target;
                            debug("点击弹窗按钮：" + click.getText());
                            SwingUtilities.invokeLater(click::doClick);
                        } else {
                            debug("弹窗里找不到确认按钮：" + text);
                        }
                    }
                    Thread.sleep(120);
                } catch (InterruptedException e) {
                    return;
                } catch (RuntimeException e) {
                    debug("应答线程异常：" + e);
                }
            }
        }, "dialog-replier");
        thread.setDaemon(true);
        thread.start();
    }

    /** 看门狗：卡在模态弹窗时不必无限等待，超时直接给出已跑完的部分并退出。 */
    private static void startWatchdog(int seconds) {
        Thread thread = new Thread(() -> {
            try {
                Thread.sleep(seconds * 1000L);
            } catch (InterruptedException e) {
                return;
            }
            if (!autoReply) {
                return;
            }
            autoReply = false;
            System.out.println(LOG);
            System.out.println("看门狗：超过 " + seconds + " 秒仍未结束，可能卡在模态弹窗。");
            System.out.println("期间遇到的弹窗：" + DIALOGS);
            Runtime.getRuntime().halt(3);
        }, "watchdog");
        thread.setDaemon(true);
        thread.start();
    }

    private static synchronized void debug(String line) {
        try {
            Path path = Paths.get(System.getProperty("java.io.tmpdir"), "deep_debug.log");
            Files.write(path, (line + System.lineSeparator()).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (java.io.IOException e) {
            // 调试日志失败不影响自检
        }
    }

    private static JTextField firstField(Container root) {
        List<JTextField> fields = collect(root, JTextField.class);
        for (JTextField field : fields) {
            if (field.isShowing() && field.isEditable()) {
                return field;
            }
        }
        return null;
    }

    private static String collectText(Container root) {
        StringBuilder sb = new StringBuilder();
        for (JLabel label : collect(root, JLabel.class)) {
            if (label.getText() != null && !label.getText().isEmpty()) {
                sb.append(label.getText()).append(' ');
            }
        }
        return sb.toString().trim();
    }

    private static <T> List<T> collect(Component node, Class<T> type) {
        List<T> out = new ArrayList<>();
        walk(node, type, out);
        return out;
    }

    private static <T> void walk(Component node, Class<T> type, List<T> out) {
        if (type.isInstance(node)) {
            out.add(type.cast(node));
        }
        if (node instanceof Container) {
            for (Component child : ((Container) node).getComponents()) {
                walk(child, type, out);
            }
        }
    }

    /** 与服务层口径对齐：只有已完成且我还没评过的申请，评价按钮才该亮。 */
    private static boolean expectCanReview(AppContext ctx, long requestId, long userId,
            boolean mine) {
        List<com.greenloop.model.CirculationRequest> list = mine
                ? ctx.flows().listMine(userId) : ctx.flows().listIncoming(userId);
        for (com.greenloop.model.CirculationRequest request : list) {
            if (request.getId() == requestId) {
                return request.canReview(userId) && !ctx.reviews().hasReviewed(requestId, userId);
            }
        }
        return false;
    }

    private static JButton buttonByText(Component root, String text) {
        for (JButton button : collect(root, JButton.class)) {
            if (text.equals(button.getText())) {
                return button;
            }
        }
        throw new IllegalArgumentException("找不到按钮：" + text);
    }

    private static void invoke(Object target, String method) {
        try {
            java.lang.reflect.Method m = target.getClass().getMethod(method);
            m.setAccessible(true);
            m.invoke(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object target, String name) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                java.lang.reflect.Field f = type.getDeclaredField(name);
                f.setAccessible(true);
                return (T) f.get(target);
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalArgumentException("字段不存在：" + name);
    }

    private static boolean onEdt(java.util.function.BooleanSupplier supplier) throws Exception {
        boolean[] holder = new boolean[1];
        SwingUtilities.invokeAndWait(() -> holder[0] = supplier.getAsBoolean());
        return holder[0];
    }

    private static void section(String title) {
        LOG.append("\n").append(title).append("\n----------------------------------------------\n");
        debug("进入章节：" + title);
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            pass++;
            LOG.append("  [PASS] ").append(name);
        } else {
            fail++;
            LOG.append("  [FAIL] ").append(name);
        }
        if (detail != null && !detail.isEmpty()) {
            LOG.append("　→ ").append(detail);
        }
        LOG.append("\n");
    }
}
