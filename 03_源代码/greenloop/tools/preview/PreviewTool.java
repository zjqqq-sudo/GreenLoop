package preview;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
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
 * 界面截图工具（不属于交付程序，只在生成本仓库的预览图时使用）。
 *
 * <p>直接读一份已播种的演示库，按页面渲染截图，不做任何数据写入。</p>
 *
 * <p>用法：java -cp "GreenLoop-1.0.0.jar;classes" preview.PreviewTool &lt;演示库&gt; &lt;输出目录&gt;</p>
 */
public final class PreviewTool {

    private static Path outDir;
    private static AppContext context;

    private PreviewTool() {
    }

    public static void main(String[] args) throws Exception {
        Path db = Paths.get(args[0]).toAbsolutePath();
        outDir = Paths.get(args[1]).toAbsolutePath();
        Files.createDirectories(outDir);

        context = AppAssembly.assemble(db.toString());
        long zhang = context.userDao().findByLoginName("zhangjiaqi")
                .orElseThrow(() -> new IllegalStateException("演示用户 zhangjiaqi 缺失")).getId();

        List<Long> completed = completedRequests(zhang);
        long completedRequest = completed.isEmpty() ? 0L : completed.get(0);

        SwingUtilities.invokeAndWait(() -> {
            LoginFrame login = new LoginFrame(context);
            login.setVisible(true);
            sleepQuietly(500);
            shot(login.getRootPane(), "01_登录窗口");
            login.dispose();
        });

        context.setCurrentUser(UserSnapshot.of(context.userDao().findById(zhang).orElseThrow()));
        context.refreshUsers();

        MainFrame[] holder = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            holder[0] = new MainFrame(context);
            holder[0].setVisible(true);
            sleepQuietly(700);
        });
        MainFrame main = holder[0];

        shotPage(main, "browse", "02_物品检索");
        Object browsePage = main.page("browse");
        javax.swing.JComboBox<?> categoryBox = (javax.swing.JComboBox<?>) field(browsePage,
                "categoryBox");
        SwingUtilities.invokeAndWait(() -> categoryBox.setSelectedIndex(1));
        sleepQuietly(450);
        SwingUtilities.invokeAndWait(() -> shot(main.getRootPane(), "15_检索_按分类筛选"));
        SwingUtilities.invokeAndWait(() -> categoryBox.setSelectedIndex(0));
        sleepQuietly(300);
        shotPage(main, "mine", "03_我的物品");
        shotPage(main, "favorite", "04_我的收藏");
        shotPage(main, "flow", "05_流转管理");
        shotPage(main, "profile", "06_我的信用");
        shotPage(main, "stats", "07_数据统计");

        ItemEditorDialog editor = onEdt(() -> {
            ItemEditorDialog dialog = new ItemEditorDialog(main, context, null);
            dialog.fillForPreview();
            return dialog;
        });
        shotDialog(editor, "08_发布物品对话框");

        Item detail = pickDetailItem(zhang);
        if (detail != null) {
            shotDialog(onEdt(() -> new ItemDetailDialog(main, context, detail)), "09_物品详情对话框");
        }

        if (completedRequest > 0) {
            CirculationRequest req = context.flows().listMine(zhang).stream()
                    .filter(r -> r.getId() == completedRequest).findFirst()
                    .orElse(context.flows().listIncoming(zhang).stream()
                            .filter(r -> r.getId() == completedRequest).findFirst().orElse(null));
            if (req != null) {
                long other = req.getRequesterId() == zhang ? req.getOwnerId() : req.getRequesterId();
                String nick = context.nickOf(other);
                shotDialog(onEdt(() -> new ReviewDialog(main, context, completedRequest, nick)),
                        "10_评价对话框");
            }
        }

        // 管理员视角
        SwingUtilities.invokeAndWait(() -> {
            main.dispose();
            context.setCurrentUser(UserSnapshot.of(context.userDao().findByLoginName("admin")
                    .orElseThrow(() -> new IllegalStateException("管理员缺失"))));
        });
        MainFrame[] adminHolder = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            adminHolder[0] = new MainFrame(context);
            adminHolder[0].setVisible(true);
            sleepQuietly(700);
        });
        shotPage(adminHolder[0], "admin", "11_管理后台");
        shotTab(adminHolder[0], "admin", "item", "12_管理后台_物品管理");
        shotTab(adminHolder[0], "admin", "category", "13_管理后台_分类维护");
        SwingUtilities.invokeAndWait(() -> adminHolder[0].dispose());

        MainFrame[] mainAgain = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            context.setCurrentUser(UserSnapshot.of(context.userDao().findByLoginName("zhangjiaqi")
                    .orElseThrow()));
            mainAgain[0] = new MainFrame(context);
            mainAgain[0].setVisible(true);
            sleepQuietly(500);
        });
        shotTab(mainAgain[0], "flow", "in", "14_流转管理_收到的申请");
        SwingUtilities.invokeAndWait(() -> mainAgain[0].dispose());

        System.out.println("[PreviewTool] 截图输出目录：" + outDir);
        System.exit(0);
    }

    private static List<Long> completedRequests(long userId) {
        List<Long> ids = new ArrayList<>();
        for (CirculationRequest r : context.flows().listMine(userId)) {
            if (r.getStatus() == FlowStatus.COMPLETED) {
                ids.add(r.getId());
            }
        }
        for (CirculationRequest r : context.flows().listIncoming(userId)) {
            if (r.getStatus() == FlowStatus.COMPLETED) {
                ids.add(r.getId());
            }
        }
        return ids;
    }

    private static Item pickDetailItem(long userId) {
        List<Item> mine = context.items().listMine(userId, null);
        if (!mine.isEmpty()) {
            return mine.get(0);
        }
        List<Item> all = context.items().search(com.greenloop.model.SearchCondition.any());
        return all.isEmpty() ? null : all.get(0);
    }

    private static void shotPage(MainFrame frame, String key, String name) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            frame.selectPage(key);
            sleepQuietly(500);
            shot(frame.getRootPane(), name);
        });
    }

    /** 先切到指定页面，再切该页内的分段标签，最后截图。 */
    private static void shotTab(MainFrame frame, String page, String tabKey, String name)
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            frame.selectPage(page);
            sleepQuietly(350);
            SegmentedTabs tabs = findTabs(frame.page(page));
            if (tabs == null) {
                System.err.println("[PreviewTool] 未找到 " + page + " 页的分段标签");
                return;
            }
            tabs.select(tabKey);
            sleepQuietly(400);
            shot(frame.getRootPane(), name);
        });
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

    private static SegmentedTabs findTabs(java.awt.Component node) {        if (node instanceof SegmentedTabs) {
            return (SegmentedTabs) node;
        }
        if (node instanceof java.awt.Container) {
            for (java.awt.Component child : ((java.awt.Container) node).getComponents()) {
                SegmentedTabs found = findTabs(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** 在 EDT 上构造组件，避免跨线程创建 Swing 对象。 */
    @SuppressWarnings("unchecked")
    private static <T> T onEdt(java.util.function.Supplier<T> supplier) throws Exception {
        Object[] holder = new Object[1];
        SwingUtilities.invokeAndWait(() -> holder[0] = supplier.get());
        return (T) holder[0];
    }

    private static void shotDialog(PopupDialog dialog, String name) throws Exception {
        dialog.setModalityType(java.awt.Dialog.ModalityType.MODELESS);
        SwingUtilities.invokeAndWait(dialog::showImmediately);
        Thread.sleep(450);
        SwingUtilities.invokeAndWait(() -> shot(dialog.getRootPane(), name));
        SwingUtilities.invokeAndWait(dialog::dispose);
    }

    private static void shot(JComponent component, String name) {
        try {
            component.validate();
            BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(),
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = image.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(new java.awt.Color(0xE9EDF2));
            g2.fillRect(0, 0, image.getWidth(), image.getHeight());
            component.paint(g2);
            g2.dispose();
            File file = outDir.resolve(name + ".png").toFile();
            ImageIO.write(image, "png", file);
            System.out.println("[PreviewTool] 已保存 " + file.getName() + " "
                    + image.getWidth() + "x" + image.getHeight());
        } catch (Exception e) {
            System.err.println("[PreviewTool] 截图失败 " + name + "：" + e.getMessage());
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
