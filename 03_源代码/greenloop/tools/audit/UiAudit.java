package audit;

import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import com.greenloop.app.AppAssembly;
import com.greenloop.model.CirculationRequest;
import com.greenloop.model.FlowStatus;
import com.greenloop.model.Item;
import com.greenloop.model.UserSnapshot;
import com.greenloop.ui.AppContext;
import com.greenloop.ui.ItemDetailDialog;
import com.greenloop.ui.ItemEditorDialog;
import com.greenloop.ui.LoginFrame;
import com.greenloop.ui.MainFrame;
import com.greenloop.ui.PopupDialog;
import com.greenloop.ui.ReviewDialog;
import com.greenloop.ui.SegmentedTabs;

/**
 * 界面交互自测：在真实 Swing 组件上切换页面、切换分段标签、选中行、点按钮、开对话框，
 * 断言“同一时刻只有一张卡片可见”“表格行数与服务端一致”“按钮启用状态正确”等界面行为。
 *
 * <p>用法：java -cp "GreenLoop-1.0.0.jar;classes" audit.UiAudit &lt;演示库&gt; &lt;工作副本&gt;</p>
 */
public final class UiAudit {

    private static int pass;
    private static int fail;
    private static final StringBuilder LOG = new StringBuilder();

    private UiAudit() {
    }

    public static void main(String[] args) throws Exception {
        Path src = Paths.get(args[0]).toAbsolutePath();
        Path work = Paths.get(args[1]).toAbsolutePath();
        Files.createDirectories(work.getParent());
        Files.copy(src, work, StandardCopyOption.REPLACE_EXISTING);

        AppContext ctx = AppAssembly.assemble(work.toString());

        section("一、学生视角：主页面切换");
        long zhang = ctx.userDao().findByLoginName("zhangjiaqi").orElseThrow().getId();
        ctx.setCurrentUser(UserSnapshot.of(ctx.userDao().findById(zhang).orElseThrow()));

        MainFrame[] holder = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            holder[0] = new MainFrame(ctx);
            holder[0].setVisible(true);
        });
        MainFrame main = holder[0];

        Map<String, Component> pages = field(main, "pages");
        String[] keys = {"browse", "mine", "favorite", "flow", "profile", "stats"};
        for (String key : keys) {
            SwingUtilities.invokeAndWait(() -> main.selectPage(key));
            Thread.sleep(120);
            check("切到「" + key + "」页只有一张页面可见", visibleCount(pages) == 1,
                    "可见 " + visibleCount(pages) + " 张");
        }

        section("二、检索页交互");
        SwingUtilities.invokeAndWait(() -> main.selectPage("browse"));
        Thread.sleep(150);
        JTable table = (JTable) field(pages.get("browse"), "table");
        JTextField keyword = (JTextField) field(pages.get("browse"), "keywordField");
        JComboBox<?> categoryBox = (JComboBox<?>) field(pages.get("browse"), "categoryBox");
        JButton favoriteButton = (JButton) field(pages.get("browse"), "favoriteButton");
        JButton applyButton = (JButton) field(pages.get("browse"), "applyButton");
        JLabel countLabel = (JLabel) field(pages.get("browse"), "countLabel");

        check("初始在架列表 10 行", table.getRowCount() == 10, table.getRowCount() + " 行");
        check("计数标签与行数一致", ("共 " + table.getRowCount() + " 件").equals(countLabel.getText()),
                countLabel.getText());

        SwingUtilities.invokeAndWait(() -> {
            keyword.setText("报告册");
            click(findButton(pages.get("browse"), "搜索"));
        });
        Thread.sleep(200);
        check("关键词「报告册」过滤出 1 行", table.getRowCount() == 1, table.getRowCount() + " 行");

        SwingUtilities.invokeAndWait(() -> click(findButton(pages.get("browse"), "重置")));
        Thread.sleep(150);
        check("点「重置」清空关键词", keyword.getText().isEmpty(), "关键词=[" + keyword.getText() + "]");
        check("点「重置」恢复 10 行", table.getRowCount() == 10, table.getRowCount() + " 行");

        SwingUtilities.invokeAndWait(() -> categoryBox.setSelectedIndex(2));
        SwingUtilities.invokeAndWait(() -> click(findButton(pages.get("browse"), "搜索")));
        Thread.sleep(150);
        check("下拉选第 2 个分类后结果收窄", table.getRowCount() < 10 && table.getRowCount() > 0,
                table.getRowCount() + " 行");

        SwingUtilities.invokeAndWait(() -> click(findButton(pages.get("browse"), "重置")));
        Thread.sleep(150);

        check("未选中行时收藏按钮禁用", !favoriteButton.isEnabled(), "disabled");
        int ownRow = -1;
        int otherRow = -1;
        String me = ctx.getCurrentUser().getNickName();
        for (int i = 0; i < table.getRowCount(); i++) {
            String owner = String.valueOf(table.getValueAt(i, 7));
            if (me.equals(owner)) {
                ownRow = i;
            } else if (otherRow < 0) {
                otherRow = i;
            }
        }
        final int target = otherRow;
        SwingUtilities.invokeAndWait(() -> table.setRowSelectionInterval(target, target));
        Thread.sleep(150);
        check("选中他人行后收藏按钮可用", favoriteButton.isEnabled(), favoriteButton.getText());
        check("选中他人在架物品后申请按钮可用", applyButton.isEnabled(), "enabled");
        if (ownRow >= 0) {
            final int o = ownRow;
            SwingUtilities.invokeAndWait(() -> table.setRowSelectionInterval(o, o));
            Thread.sleep(150);
            check("选中自己的物品时申请按钮禁用", !applyButton.isEnabled(), "disabled");
            SwingUtilities.invokeAndWait(() -> table.setRowSelectionInterval(target, target));
            Thread.sleep(150);
        }
        String before = favoriteButton.getText();
        SwingUtilities.invokeAndWait(favoriteButton::doClick);
        Thread.sleep(200);
        check("点收藏后按钮文案切换", !before.equals(favoriteButton.getText()),
                before + " -> " + favoriteButton.getText());
        SwingUtilities.invokeAndWait(favoriteButton::doClick);
        Thread.sleep(200);
        check("再点一次恢复原文案", before.equals(favoriteButton.getText()), favoriteButton.getText());

        section("三、下拉分类即时过滤（不点搜索）");
        SwingUtilities.invokeAndWait(() -> categoryBox.setSelectedIndex(0));
        Thread.sleep(200);
        check("「全部分类」显示 10 行", table.getRowCount() == 10, table.getRowCount() + " 行");
        SwingUtilities.invokeAndWait(() -> categoryBox.setSelectedIndex(1));
        Thread.sleep(250);
        check("选「教材教辅」后立即只剩 2 行（无需点搜索）", table.getRowCount() == 2,
                table.getRowCount() + " 行，计数=" + countLabel.getText());
        check("计数标签同步为 2 件", ("共 " + table.getRowCount() + " 件").equals(countLabel.getText()),
                countLabel.getText());
        SwingUtilities.invokeAndWait(() -> categoryBox.setSelectedIndex(3));
        Thread.sleep(250);
        check("再切「体育器材」立即变 1 行", table.getRowCount() == 1, table.getRowCount() + " 行");
        SwingUtilities.invokeAndWait(() -> categoryBox.setSelectedIndex(0));
        Thread.sleep(250);
        check("切回「全部分类」恢复 10 行", table.getRowCount() == 10, table.getRowCount() + " 行");

        SwingUtilities.invokeAndWait(() -> {
            keyword.setText("报告册");
            keyword.postActionEvent();
        });
        Thread.sleep(250);
        check("关键词回车即过滤为 1 行", table.getRowCount() == 1, table.getRowCount() + " 行");
        SwingUtilities.invokeAndWait(() -> click(findButton(pages.get("browse"), "重置")));
        Thread.sleep(250);
        check("重置后回到 10 行", table.getRowCount() == 10, table.getRowCount() + " 行");

        section("四、流转管理 / 数据统计的分段标签");
        check("流转管理两个分段互斥显示", eachTabExclusive(pages.get("flow")), tabReport(pages.get("flow")));
        check("数据统计两个分段互斥显示", eachTabExclusive(pages.get("stats")), tabReport(pages.get("stats")));

        JTable catTable = tableInTab(pages.get("stats"), "category");
        JTable matTable = tableInTab(pages.get("stats"), "material");
        check("按分类统计 6 行", catTable != null && catTable.getRowCount() == 6,
                catTable == null ? "未找到表格" : catTable.getRowCount() + " 行");
        check("按材料统计 4 行", matTable != null && matTable.getRowCount() == 4,
                matTable == null ? "未找到表格" : matTable.getRowCount() + " 行");
        check("分类统计表含「在架件数」列", hasColumn(catTable, "在架件数"), "列名匹配");

        long outstanding = ctx.flows().listMine(zhang).size();
        long incoming = ctx.flows().listIncoming(zhang).size();
        JTable outTable = tableInTab(pages.get("flow"), "out");
        JTable inTable = tableInTab(pages.get("flow"), "in");
        check("我发起的申请行数与服务一致", outTable != null && outTable.getRowCount() == outstanding,
                (outTable == null ? -1 : outTable.getRowCount()) + " vs " + outstanding);
        check("我收到的申请行数与服务一致", inTable != null && inTable.getRowCount() == incoming,
                (inTable == null ? -1 : inTable.getRowCount()) + " vs " + incoming);

        section("五、对话框");
        SwingUtilities.invokeAndWait(() -> main.selectPage("browse"));
        Thread.sleep(120);
        ItemEditorDialog editor = onEdt(() -> {
            ItemEditorDialog dialog = new ItemEditorDialog(main, ctx, null);
            dialog.fillForPreview();
            return dialog;
        });
        check("发布物品对话框可打开", openThenClose(editor, "发布物品"), editor.getWidth() > 0
                ? editor.getWidth() + "x" + editor.getHeight() : "尺寸未定");

        Item some = ctx.items().search(com.greenloop.model.SearchCondition.any()).get(0);
        ItemDetailDialog detail = onEdt(() -> new ItemDetailDialog(main, ctx, some));
        check("物品详情对话框可打开", openThenClose(detail, "物品详情"), some.getTitle());

        long done = completedRequest(ctx, zhang);
        if (done > 0) {
            ReviewDialog review = onEdt(() -> new ReviewDialog(main, ctx, done, "对方"));
            check("评价对话框可打开", openThenClose(review, "评价"), "request=" + done);
        }
        SwingUtilities.invokeAndWait(main::dispose);

        section("六、管理后台三段落互斥");
        AppContext adminCtx = AppAssembly.assemble(work.toString());
        adminCtx.setCurrentUser(UserSnapshot.of(
                adminCtx.userDao().findByLoginName("admin").orElseThrow()));
        MainFrame[] adminHolder = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            adminHolder[0] = new MainFrame(adminCtx);
            adminHolder[0].setVisible(true);
        });
        MainFrame adminFrame = adminHolder[0];
        Map<String, Component> adminPages = field(adminFrame, "pages");
        SwingUtilities.invokeAndWait(() -> adminFrame.selectPage("admin"));
        Thread.sleep(150);
        check("管理后台三个分段互斥显示", eachTabExclusive(adminPages.get("admin")),
                tabReport(adminPages.get("admin")));

        JTable userTable = tableInTab(adminPages.get("admin"), "user");
        JTable itemTable = tableInTab(adminPages.get("admin"), "item");
        JTable catGrid = tableInTab(adminPages.get("admin"), "category");
        check("用户表 9 行", userTable != null && userTable.getRowCount() == 9,
                userTable == null ? "未找到" : userTable.getRowCount() + " 行");
        check("物品表 16 行", itemTable != null && itemTable.getRowCount() == 16,
                itemTable == null ? "未找到" : itemTable.getRowCount() + " 行");
        check("分类表 6 行", catGrid != null && catGrid.getRowCount() == 6,
                catGrid == null ? "未找到" : catGrid.getRowCount() + " 行");
        check("分类计数标签为「共 6 个（启用 6）」",
                countTextInTab(adminPages.get("admin"), "category").contains("共 6 个（启用 6）"),
                countTextInTab(adminPages.get("admin"), "category"));
        SwingUtilities.invokeAndWait(adminFrame::dispose);

        section("七、其余页面的数据一致性");
        AppContext ctx2 = AppAssembly.assemble(work.toString());
        long zhang2 = ctx2.userDao().findByLoginName("zhangjiaqi").orElseThrow().getId();
        ctx2.setCurrentUser(UserSnapshot.of(ctx2.userDao().findById(zhang2).orElseThrow()));
        MainFrame[] h2 = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            h2[0] = new MainFrame(ctx2);
            h2[0].setSize(1266, 763);
            h2[0].setVisible(true);
        });
        MainFrame frame2 = h2[0];
        Map<String, Component> pages2 = field(frame2, "pages");

        SwingUtilities.invokeAndWait(() -> frame2.selectPage("mine"));
        Thread.sleep(250);
        JTable mineTable = (JTable) field(pages2.get("mine"), "table");
        int mineExpected = ctx2.items().listMine(zhang2, null).size();
        check("「我的物品」行数与服务一致", mineTable.getRowCount() == mineExpected,
                mineTable.getRowCount() + " vs " + mineExpected);

        SwingUtilities.invokeAndWait(() -> frame2.selectPage("favorite"));
        Thread.sleep(250);
        JTable favTable = (JTable) field(pages2.get("favorite"), "table");
        int favExpected = ctx2.favorites().count(zhang2);
        check("「我的收藏」行数与服务一致", favTable.getRowCount() == favExpected,
                favTable.getRowCount() + " vs " + favExpected);

        SwingUtilities.invokeAndWait(() -> frame2.selectPage("profile"));
        Thread.sleep(250);
        JTable reviewTable = (JTable) field(pages2.get("profile"), "table");
        int reviewExpected = ctx2.reviews().countReceived(zhang2);
        check("「我的信用」评价表行数与服务一致", reviewTable.getRowCount() == reviewExpected,
                reviewTable.getRowCount() + " vs " + reviewExpected);

        SwingUtilities.invokeAndWait(() -> frame2.selectPage("stats"));
        Thread.sleep(250);
        JTable catTable2 = tableInTab(pages2.get("stats"), "category");
        int catExpected = ctx2.stats().byCategory().size();
        check("统计分类表行数与服务一致", catTable2 != null && catTable2.getRowCount() == catExpected,
                (catTable2 == null ? -1 : catTable2.getRowCount()) + " vs " + catExpected);

        section("八、狭窗口下的控件可见性");
        SwingUtilities.invokeAndWait(() -> frame2.selectPage("browse"));
        Thread.sleep(200);
        Component browsePage = pages2.get("browse");
        for (int w : new int[]{1280, 1120, 1024}) {
            final int width = w;
            SwingUtilities.invokeAndWait(() -> {
                frame2.setSize(width, 760);
                frame2.validate();
            });
            Thread.sleep(250);
            int overflow = 0;
            for (JButton b : findAll(browsePage, JButton.class)) {
                if (!b.isShowing()) {
                    continue;
                }
                int right = SwingUtilities.convertPoint(b.getParent(), b.getX() + b.getWidth(), 0,
                        browsePage).x;
                if (right > browsePage.getWidth() + 1) {
                    overflow++;
                }
            }
            check("窗口宽 " + w + " 时按钮不越界", overflow == 0, overflow + " 个越界");
        }
        SwingUtilities.invokeAndWait(frame2::dispose);

        section("九、登录与注册卡片");
        AppContext loginCtx = AppAssembly.assemble(work.toString());
        LoginFrame[] loginHolder = new LoginFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            loginHolder[0] = new LoginFrame(loginCtx);
            loginHolder[0].setVisible(true);
        });
        LoginFrame login = loginHolder[0];
        JPanel formHost = (JPanel) field(login, "formHost");
        check("登录页只显示一张卡片", visibleChildren(formHost) == 1,
                visibleChildren(formHost) + " 张可见");
        SwingUtilities.invokeAndWait(() -> ((CardLayout) formHost.getLayout()).show(formHost, "register"));
        Thread.sleep(150);
        check("切到注册卡后仍只有一张", visibleChildren(formHost) == 1,
                visibleChildren(formHost) + " 张可见");
        SwingUtilities.invokeAndWait(login::dispose);

        section("十、登录页演示账号一键登录");
        String[][] accounts = LoginFrame.demoAccounts();
        check("演示账号共 6 组", accounts.length == 6, accounts.length + " 组");
        LoginFrame[] quickHolder = new LoginFrame[1];
        SwingUtilities.invokeAndWait(() -> quickHolder[0] = new LoginFrame(loginCtx));
        LoginFrame quickFrame = quickHolder[0];
        List<JButton> chips = new ArrayList<>();
        for (JButton button : findAll(quickFrame.getContentPane(), JButton.class)) {
            if (button.getName() != null && button.getName().startsWith("quick:")) {
                chips.add(button);
            }
        }
        check("登录卡片内有 6 个快捷登录按钮", chips.size() == 6, chips.size() + " 个");
        int okAccounts = 0;
        for (String[] account : accounts) {
            if (loginCtx.auth().login(account[1], account[2]).isOk()) {
                okAccounts++;
            }
        }
        check("6 组演示账号密码均可登录", okAccounts == accounts.length,
                okAccounts + "/" + accounts.length);
        JButton adminChip = null;
        JButton zhangChip = null;
        for (JButton chip : chips) {
            if ("quick:admin".equals(chip.getName())) {
                adminChip = chip;
            } else if ("quick:zhangjiaqi".equals(chip.getName())) {
                zhangChip = chip;
            }
        }
        check("存在管理员与张佳淇快捷入口", adminChip != null && zhangChip != null,
                (adminChip == null ? "缺管理员" : adminChip.getText())
                        + " / " + (zhangChip == null ? "缺张佳淇" : zhangChip.getText()));
        if (zhangChip != null) {
            JButton quickTarget = zhangChip;
            SwingUtilities.invokeAndWait(quickTarget::doClick);
            Thread.sleep(400);
            UserSnapshot who = loginCtx.getCurrentUser();
            String actual = who == null ? "未登录" : who.getLoginName();
            check("点「张佳淇」即完成登录", "zhangjiaqi".equals(actual), actual);
            check("登录后登录窗口已关闭", !quickFrame.isDisplayable(), "disposed=" + !quickFrame.isDisplayable());
        }

        section("十一、状态栏操作提示是否与当前页匹配");
        JLabel hint = field(frame2, "pageHint");
        String[][] expected = {
                {"browse", "双击列表行可查看详情"},
                {"mine", "双击列表行可查看详情 · 选中后可修改或下架"},
                {"favorite", "双击列表行可查看详情"},
                {"flow", "选中一行后可同意 / 拒绝 / 撤回 / 确认交付 / 评价"},
                {"stats", "点右上角可导出 CSV 报表"},
        };
        for (String[] pair : expected) {
            SwingUtilities.invokeAndWait(() -> frame2.selectPage(pair[0]));
            Thread.sleep(150);
            String actual = onEdt(hint::getText);
            check("「" + pair[0] + "」页提示与页面能力一致",
                    pair[1].equals(actual), "实际=" + actual);
        }
        SwingUtilities.invokeAndWait(() -> frame2.selectPage("stats"));
        Thread.sleep(150);
        check("统计页不再提示「双击查看详情」（该页双击无详情）",
                !onEdt(hint::getText).contains("双击"), onEdt(hint::getText));
        SwingUtilities.invokeAndWait(frame2::dispose);

        System.out.println(LOG);
        System.out.println("==============================================");
        System.out.println("合计：" + (pass + fail) + " 项，通过 " + pass + " 项，失败 " + fail + " 项");
        System.out.println(fail == 0 ? "结论：界面交互全部通过" : "结论：存在失败项，需修复");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static boolean openThenClose(PopupDialog dialog, String what) throws Exception {
        dialog.setModalityType(java.awt.Dialog.ModalityType.MODELESS);
        final int[] kids = new int[1];
        SwingUtilities.invokeAndWait(() -> {
            dialog.showImmediately();
            kids[0] = dialog.getContentPane().getComponentCount();
        });
        Thread.sleep(200);
        SwingUtilities.invokeAndWait(dialog::dispose);
        return kids[0] > 0;
    }

    private static long completedRequest(AppContext ctx, long userId) {
        List<CirculationRequest> all = new ArrayList<>(ctx.flows().listMine(userId));
        all.addAll(ctx.flows().listIncoming(userId));
        return all.stream().filter(r -> r.getStatus() == FlowStatus.COMPLETED)
                .map(CirculationRequest::getId).findFirst().orElse(0L);
    }

    private static boolean eachTabExclusive(Component page) {
        List<SegmentedTabs> tabs = findAll(page, SegmentedTabs.class);
        if (tabs.isEmpty()) {
            return false;
        }
        for (SegmentedTabs tab : tabs) {
            Map<String, JButton> buttons = field(tab, "buttons");
            for (String key : buttons.keySet()) {
                try {
                    SwingUtilities.invokeAndWait(() -> tab.select(key));
                    Thread.sleep(80);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.lang.reflect.InvocationTargetException e) {
                    return false;
                }
                if (tab.visibleCardCount() != 1) {
                    return false;
                }
            }
        }
        return true;
    }

    private static String tabReport(Component page) {
        List<SegmentedTabs> tabs = findAll(page, SegmentedTabs.class);
        StringBuilder sb = new StringBuilder();
        for (SegmentedTabs tab : tabs) {
            sb.append("卡片数 ").append(tab.visibleCardCount()).append(" / 当前 ").append(tab.getCurrent());
        }
        return sb.toString();
    }

    private static JTable tableInTab(Component page, String key) throws Exception {
        List<SegmentedTabs> tabs = findAll(page, SegmentedTabs.class);
        for (SegmentedTabs tab : tabs) {
            Map<String, JButton> buttons = field(tab, "buttons");
            if (!buttons.containsKey(key)) {
                continue;
            }
            SwingUtilities.invokeAndWait(() -> tab.select(key));
            Thread.sleep(120);
            Component visibleCard = visibleChildOf(tab);
            List<JTable> tables = findAll(visibleCard, JTable.class);
            return tables.isEmpty() ? null : tables.get(0);
        }
        return null;
    }

    private static String countTextInTab(Component page, String key) throws Exception {
        List<SegmentedTabs> tabs = findAll(page, SegmentedTabs.class);
        for (SegmentedTabs tab : tabs) {
            Map<String, JButton> buttons = field(tab, "buttons");
            if (!buttons.containsKey(key)) {
                continue;
            }
            SwingUtilities.invokeAndWait(() -> tab.select(key));
            Thread.sleep(120);
            for (JLabel label : findAll(visibleChildOf(tab), JLabel.class)) {
                if (label.getText() != null && label.getText().startsWith("共 ")) {
                    return label.getText();
                }
            }
        }
        return "(未找到)";
    }

    /** 取分段标签里真正承载内容的卡片容器（跳过顶部的按钮条），返回其当前可见的卡片。 */
    private static Component visibleChildOf(Container tab) {
        for (Component c : tab.getComponents()) {
            if (c instanceof JPanel && ((JPanel) c).getLayout() instanceof CardLayout) {
                for (Component card : ((JPanel) c).getComponents()) {
                    if (card.isVisible()) {
                        return card;
                    }
                }
                return c;
            }
        }
        return tab;
    }

    private static boolean hasColumn(JTable table, String name) {
        if (table == null) {
            return false;
        }
        for (int i = 0; i < table.getColumnCount(); i++) {
            if (name.equals(table.getColumnName(i))) {
                return true;
            }
        }
        return false;
    }

    private static int visibleCount(Map<String, Component> pages) {
        int n = 0;
        for (Component c : pages.values()) {
            if (c.isVisible()) {
                n++;
            }
        }
        return n;
    }

    private static int visibleChildren(Container container) {
        int n = 0;
        for (Component c : container.getComponents()) {
            if (c.isVisible()) {
                n++;
            }
        }
        return n;
    }

    private static JButton findButton(Component root, String text) {
        for (AbstractButton b : findAll(root, AbstractButton.class)) {
            String label = b.getText() == null ? "" : b.getText().replace(" ", "").trim();
            if (label.equals(text)) {
                return (JButton) b;
            }
        }
        return null;
    }

    private static void click(JButton button) {
        if (button != null) {
            button.doClick();
        } else {
            System.out.println("  [警告] 未找到按钮");
        }
    }

    private static <T> List<T> findAll(Component root, Class<T> type) {
        List<T> found = new ArrayList<>();
        collect(root, type, found);
        return found;
    }

    private static <T> void collect(Component node, Class<T> type, List<T> out) {
        if (node == null) {
            return;
        }
        if (type.isInstance(node)) {
            out.add(type.cast(node));
        }
        if (node instanceof Container) {
            for (Component child : ((Container) node).getComponents()) {
                collect(child, type, out);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object target, String name) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field f = type.getDeclaredField(name);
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

    private static <T> T onEdt(java.util.function.Supplier<T> supplier) throws Exception {
        Object[] holder = new Object[1];
        SwingUtilities.invokeAndWait(() -> holder[0] = supplier.get());
        @SuppressWarnings("unchecked")
        T value = (T) holder[0];
        return value;
    }

    private static void section(String title) {
        LOG.append("\n").append(title).append("\n")
                .append("----------------------------------------------\n");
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

    @SuppressWarnings("unused")
    private static void ignored(ActionEvent e) {
        Window w = null;
        if (w != null) {
            w.dispose();
        }
    }
}
