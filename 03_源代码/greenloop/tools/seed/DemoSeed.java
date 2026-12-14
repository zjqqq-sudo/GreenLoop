package seed;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

import com.greenloop.app.AppAssembly;
import com.greenloop.model.ItemForm;
import com.greenloop.model.Material;
import com.greenloop.model.StatsSummary;
import com.greenloop.ui.AppContext;

/**
 * 演示数据播种工具（不属于交付程序本体，放在 tools/ 下）。
 *
 * <p>用法：java -cp "GreenLoop-1.0.0.jar;tools-classes" seed.DemoSeed &lt;目标库路径&gt;
 * 会生成一个带 8 名学生、16 件物品、8 条流转记录（含已完成/待交付/被拒/撤回）、
 * 双向评价、收藏与碳减排记录的演示库，可直接作为程序首次运行的数据。</p>
 */
public final class DemoSeed {

    private static AppContext context;
    private static final String PWD = "Passw0rd2026";

    private DemoSeed() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("用法：seed.DemoSeed <目标库路径>");
            System.exit(2);
        }
        Path db = Paths.get(args[0]).toAbsolutePath();
        Files.createDirectories(db.getParent());
        for (String suffix : new String[]{"", "-wal", "-shm"}) {
            Files.deleteIfExists(Paths.get(db + suffix));
        }

        context = AppAssembly.assemble(db.toString());

        // ---------- 1. 学生账号 ----------
        long zhang = reg("zhangjiaqi", "张佳淇");
        long li = reg("lixiaoyu", "李小雨");
        long wang = reg("wangzhe", "王哲");
        long chen = reg("chenmo", "陈墨");
        long zhao = reg("zhaoyunshu", "赵云舒");
        long sun = reg("sunhao", "孙浩");
        long lin = reg("linxi", "林曦");
        long he = reg("hejun", "何俊");
        context.refreshUsers();

        // ---------- 2. 物品（16 件，覆盖 6 个分类与 6 种材质） ----------
        long book = add(zhang, 1, "高等数学（第七版）上册", "笔记工整，无缺页，附赠配套习题册。",
                1500, 4, 480, Material.PAPER, List.of("教材", "考研"));
        long report = add(zhang, 1, "大学物理实验报告册", "空白的，只写了姓名，后面全没用过。",
                600, 5, 320, Material.PAPER, List.of("实验", "全新"));
        long ds = add(zhang, 1, "数据结构（C 语言版）", "严蔚敏版，书角有点磨，内页干净。",
                1800, 3, 620, Material.PAPER, List.of("教材", "专业课"));
        long note = add(wang, 2, "A4 活页笔记本 3 本", "全新未拆封，买多了出两套。",
                1200, 5, 750, Material.PAPER, List.of("文具", "全新"));
        long pen = add(chen, 2, "晨光中性笔 12 支装", "黑蓝各半，0.5mm，整盒未拆。",
                400, 5, 180, Material.PLASTIC, List.of("文具", "整盒"));
        long racket = add(wang, 3, "羽毛球拍两支", "碳素拍，拉线 24 磅，送三个球。",
                6000, 3, 600, Material.METAL, List.of("运动", "羽毛球"));
        long yoga = add(zhao, 3, "瑜伽垫 6mm", "只在宿舍用过几次，擦干净了。",
                2500, 4, 1100, Material.PLASTIC, List.of("运动", "宿舍"));
        long charger = add(zhang, 4, "USB-C 65W 充电器", "自用一年，功能正常，接口无松动。",
                4500, 4, 220, Material.ELECTRONIC, List.of("数码", "充电"));
        long mouse = add(chen, 4, "无线鼠标 2.4G", "换电脑出，连接稳定，含接收器。",
                1500, 4, 120, Material.ELECTRONIC, List.of("数码", "鼠标"));
        long keyboard = add(sun, 4, "机械键盘 87 键", "红轴，键帽无油，附原装线。",
                8000, 4, 850, Material.ELECTRONIC, List.of("数码", "键盘"));
        long lamp = add(li, 5, "宿舍护眼台灯", "三档调光，灯管完好，搬宿舍出。",
                3000, 4, 900, Material.PLASTIC, List.of("宿舍", "台灯"));
        long mug = add(zhao, 5, "陶瓷马克杯 400ml", "带盖带勺，洗过一次没用过。",
                800, 5, 380, Material.OTHER, List.of("生活", "杯子"));
        long hanger = add(lin, 5, "折叠衣架 10 个", "塑料加粗款，晾被子也行。",
                500, 4, 350, Material.PLASTIC, List.of("宿舍", "衣架"));
        long coat = add(li, 6, "春秋薄款外套 L 码", "洗过一次，无破损，版型偏宽松。",
                2000, 4, 520, Material.FABRIC, List.of("衣物", "L码"));
        long sheet = add(lin, 6, "纯棉床单 1.5m", "单人床用，洗过两次，无污渍。",
                1000, 4, 700, Material.FABRIC, List.of("宿舍", "床品"));
        long bottle = add(he, 5, "不锈钢保温杯 500ml", "保温六小时，杯口有个小划痕。",
                2200, 3, 400, Material.METAL, List.of("生活", "保温"));
        context.items().offShelf(bottle, he);

        // ---------- 3. 流转记录 ----------
        // (1) 已完成 + 双方互评
        long r1 = context.flows().apply(book, li, "下周上课要用，可以当面取吗？").getData();
        context.flows().accept(r1, zhang);
        context.flows().complete(r1, zhang);
        context.reviews().submit(r1, li, 5, "书很新，沟通顺畅，人很好。");
        context.reviews().submit(r1, zhang, 4, "按时来取，很守约。");

        // (2) 已完成 + 互评
        long r2 = context.flows().apply(racket, chen, "想练球，两支可以一起拿吗？").getData();
        context.flows().accept(r2, wang);
        context.flows().complete(r2, wang);
        context.reviews().submit(r2, chen, 5, "拍子手感不错，和描述一致。");
        context.reviews().submit(r2, wang, 5, "很爽快，当场就确认了。");

        // (3) 已完成 + 互评
        long r3 = context.flows().apply(mouse, zhang, "宿舍鼠标坏了，正好接上。").getData();
        context.flows().accept(r3, chen);
        context.flows().complete(r3, chen);
        context.reviews().submit(r3, zhang, 4, "小瑕疵提前说明了，能用。");
        context.reviews().submit(r3, chen, 5, "取货很及时。");

        // (4) 已完成 + 互评
        long r4 = context.flows().apply(mug, lin, "想放宿舍泡茶，杯盖还在吗？").getData();
        context.flows().accept(r4, zhao);
        context.flows().complete(r4, zhao);
        context.reviews().submit(r4, lin, 3, "杯底有一点点旧，勉强能接受。");
        context.reviews().submit(r4, zhao, 4, "沟通没问题。");

        // (5) 已同意待交付（锁定）
        long r5 = context.flows().apply(keyboard, zhang, "键盘还在吗？我这周就能来拿。").getData();
        context.flows().accept(r5, sun);

        // (6) 两条待回应申请（同一件台灯，先到先得）
        context.flows().apply(lamp, zhang, "台灯还在吗？我想自提。");
        context.flows().apply(lamp, he, "晚上自习急用，可以今晚拿吗？");

        // (7) 被拒绝
        long r7 = context.flows().apply(coat, wang, "尺码合适，明天来取。").getData();
        context.flows().reject(r7, li, "已经和同宿舍同学约好了，抱歉。");

        // (8) 撤回
        long r8 = context.flows().apply(sheet, chen, "先问问床单尺寸。").getData();
        context.flows().cancel(r8, chen);

        // ---------- 4. 收藏 ----------
        context.favorites().add(zhang, lamp);
        context.favorites().add(zhang, yoga);
        context.favorites().add(li, report);
        context.favorites().add(chen, charger);
        context.favorites().add(he, ds);

        // ---------- 5. 把时间摊开，避免所有记录同一分钟 ----------
        backdate(db);

        // ---------- 6. 打印核对信息 ----------
        StatsSummary s = context.stats().summary();
        System.out.println("[演示数据] 用户数：" + s.getTotalUsers()
                + "，物品数：" + s.getTotalItems()
                + "（在架 " + s.getOnSaleItems() + " / 已流转 " + s.getTradedItems()
                + " / 下架 " + s.getOffShelfItems() + "）");
        System.out.println("[演示数据] 申请数：" + s.getTotalRequests()
                + "，已完成：" + s.getCompletedRequests()
                + "，收藏：" + s.getTotalFavorites()
                + "，累计减排：" + s.displayCarbonKg());
        System.out.println("[演示数据] 完成率：" + s.displayCompletionRate());
        System.out.println("[演示数据] 数据库：" + db);
        System.exit(0);
    }

    private static long reg(String login, String nick) {
        return context.auth().register(login, PWD, nick).getData();
    }

    private static long add(long owner, long category, String title, String desc, long priceCents,
                            int condition, int weightG, Material material, List<String> tags) {
        return context.items().publish(owner,
                new ItemForm(category, title, desc, priceCents, condition, weightG, material,
                        tags, null)).getData();
    }

    /** 直接改时间字段：物品按 1~16 天前散布，申请按 1~9 天前，评价跟随申请。 */
    private static void backdate(Path db) throws Exception {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + db);
             Statement st = conn.createStatement()) {
            st.executeUpdate("UPDATE item SET publish_at = datetime(publish_at, '-' || (id) || ' days'),"
                    + " update_at = datetime(update_at, '-' || (id) || ' days')");
            st.executeUpdate("UPDATE circulation_request SET"
                    + " created_at = datetime(created_at, '-' || (id + 2) || ' days'),"
                    + " respond_at = CASE WHEN respond_at IS NULL THEN NULL"
                    + "   ELSE datetime(respond_at, '-' || (id + 1) || ' days') END,"
                    + " finish_at = CASE WHEN finish_at IS NULL THEN NULL"
                    + "   ELSE datetime(finish_at, '-' || (id) || ' days') END");
            st.executeUpdate("UPDATE review SET created_at = datetime(created_at, '-' || (request_id) || ' days')");
            st.executeUpdate("UPDATE favorite SET created_at = datetime(created_at, '-' || (item_id % 7 + 1) || ' days')");
            st.executeUpdate("UPDATE carbon_record SET calc_at = datetime(calc_at, '-' || (request_id) || ' days')");
            st.executeUpdate("UPDATE user SET created_at = datetime(created_at, '-' || 20 || ' days')"
                    + " WHERE login_name <> 'admin'");
        }
    }
}
