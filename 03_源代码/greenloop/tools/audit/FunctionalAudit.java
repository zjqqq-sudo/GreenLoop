package audit;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import com.greenloop.app.AppAssembly;
import com.greenloop.model.Item;
import com.greenloop.model.ItemForm;
import com.greenloop.model.ItemStatus;
import com.greenloop.model.Material;
import com.greenloop.model.SearchCondition;
import com.greenloop.model.StatsRow;
import com.greenloop.model.StatsSummary;
import com.greenloop.model.UserSnapshot;
import com.greenloop.service.AdminService;
import com.greenloop.service.AuthService;
import com.greenloop.service.FavoriteService;
import com.greenloop.service.FlowService;
import com.greenloop.service.ItemService;
import com.greenloop.service.ReviewService;
import com.greenloop.service.StatsService;
import com.greenloop.ui.AppContext;
import com.greenloop.util.Result;

/**
 * 功能自测脚本：不启动界面，用真实服务对象逐个验证全部业务功能，输出 PASS/FAIL 清单。
 *
 * <p>校验类错误以异常抛出、业务规则错误以 Result 返回，两种都统一折算为“被拒绝”，
 * 因此断言只看是否被拒，能同时覆盖两层错误处理。</p>
 *
 * <p>用法：java -cp "GreenLoop-1.0.0.jar;classes" audit.FunctionalAudit &lt;库路径&gt;</p>
 */
public final class FunctionalAudit {

    private static int pass;
    private static int fail;
    private static final StringBuilder LOG = new StringBuilder();

    private static AuthService auth;
    private static ItemService items;
    private static FavoriteService favorites;
    private static FlowService flows;
    private static ReviewService reviews;
    private static StatsService stats;
    private static AdminService admin;

    private static long adminId;
    private static long alice;
    private static long bob;
    private static long carol;

    private FunctionalAudit() {
    }

    /** 服务调用统一入口。 */
    private interface Call<T> {
        Result<T> run();
    }

    private static <T> Result<T> call(Call<T> call) {
        try {
            return call.run();
        } catch (RuntimeException e) {
            return Result.fail("EX:" + e.getClass().getSimpleName(), e.getMessage());
        }
    }

    public static void main(String[] args) throws Exception {
        Path db = Paths.get(args[0]).toAbsolutePath();
        AppContext ctx = AppAssembly.assemble(db.toString());
        auth = ctx.auth();
        items = ctx.items();
        favorites = ctx.favorites();
        flows = ctx.flows();
        reviews = ctx.reviews();
        stats = ctx.stats();
        admin = ctx.admin();
        adminId = ctx.userDao().findByLoginName("admin").orElseThrow().getId();

        section("一、账号与登录");
        Result<Long> regAlice = call(() -> auth.register("audit_alice", "Passw0rd2026", "审计甲"));
        check("注册新账号", regAlice.isOk(),
                regAlice.isOk() ? "id=" + regAlice.getData() : regAlice.getMessage());
        alice = regAlice.getData();
        Result<Long> dup = call(() -> auth.register("audit_alice", "Passw0rd2026", "审计甲"));
        check("重复登录名被拒", !dup.isOk(), dup.getMessage());
        Result<Long> weak = call(() -> auth.register("audit_bob", "123", "审计乙"));
        check("弱密码被拒", !weak.isOk(), weak.getMessage());
        bob = call(() -> auth.register("audit_bob", "Passw0rd2026", "审计乙")).getData();
        carol = call(() -> auth.register("audit_carol", "Passw0rd2026", "审计丙")).getData();

        Result<UserSnapshot> loginOk = call(() -> auth.login("audit_alice", "Passw0rd2026"));
        check("正确密码登录", loginOk.isOk(),
                loginOk.isOk() ? "昵称=" + loginOk.getData().getNickName() : "-");
        check("错误密码被拒", !call(() -> auth.login("audit_alice", "WrongPass1")).isOk(), "拒绝");
        check("不存在的账号被拒", !call(() -> auth.login("nobody_here", "Passw0rd2026")).isOk(), "拒绝");
        check("修改密码", call(() -> auth.changePassword(alice, "Passw0rd2026", "NewPass2026")).isOk(), "");
        check("旧密码失效", !call(() -> auth.login("audit_alice", "Passw0rd2026")).isOk(), "拒绝");
        check("新密码可登录", call(() -> auth.login("audit_alice", "NewPass2026")).isOk(), "通过");
        admin.setUserEnabled(adminId, carol, false);
        check("停用账号无法登录", !call(() -> auth.login("audit_carol", "Passw0rd2026")).isOk(), "已停用");
        admin.setUserEnabled(adminId, carol, true);
        check("重新启用后可登录", call(() -> auth.login("audit_carol", "Passw0rd2026")).isOk(), "恢复");

        section("二、物品发布与编辑");
        long item = call(() -> items.publish(alice, form(1, "审计用教材", 450, Material.PAPER))).getData();
        check("发布物品", item > 0, "id=" + item);
        check("发布后检索可见", visible(item), "在架");
        check("减排量换算 450g×1.30×0.90=527g",
                "0.53".equals(it(item).displayCarbonSavedKg()), it(item).displayCarbonSavedKg() + " kg");
        check("空标题被拒", !call(() -> items.publish(alice,
                form(1, "  ", 400, Material.PAPER))).isOk(), "拒绝");
        check("超重（25000g）被拒", !call(() -> items.publish(alice,
                form(1, "超重物品", 25000, Material.PAPER))).isOk(), "拒绝");
        check("成色越界（6）被拒", !call(() -> items.publish(alice, new ItemForm(1, "成色测试", "",
                100, 6, 300, Material.PAPER, List.of(), null))).isOk(), "拒绝");
        check("分类不存在被拒", !call(() -> items.publish(alice,
                form(999, "无分类", 300, Material.PAPER))).isOk(), "拒绝");
        check("编辑自己的物品", call(() -> items.update(item, alice, new ItemForm(1, "审计用教材（已改）",
                "改过描述", 900, 4, 460, Material.PAPER, List.of("审计"), null))).isOk(), "标题已更新");
        check("编辑他人物品被拒", !call(() -> items.update(item, bob, new ItemForm(1, "越权修改", "",
                900, 4, 460, Material.PAPER, List.of(), null))).isOk(), "越权拦截");

        section("三、检索");
        long cat1 = it(item).getCategoryId();
        check("按分类检索命中", items.search(new SearchCondition(cat1, "", 0, Long.MAX_VALUE))
                .stream().anyMatch(i -> i.getId() == item), "分类=" + cat1);
        check("关键词命中标题", items.search(new SearchCondition(0, "审计用教材", 0,
                Long.MAX_VALUE)).stream().anyMatch(i -> i.getId() == item), "关键词");
        check("关键词命中标签", items.search(new SearchCondition(0, "审计", 0, Long.MAX_VALUE))
                .stream().anyMatch(i -> i.getTags().contains("审计")), "标签");
        check("价格区间命中", items.search(new SearchCondition(0, "审计用教材", 500, 1000))
                .stream().anyMatch(i -> i.getId() == item), "5~10 元");
        check("价格区间排除", items.search(new SearchCondition(0, "审计用教材", 1000,
                Long.MAX_VALUE)).stream().noneMatch(i -> i.getId() == item), "10 元以上被排除");
        check("无结果条件返回空", items.search(new SearchCondition(0, "绝不可能出现的词", 0,
                Long.MAX_VALUE)).isEmpty(), "空结果");

        section("四、收藏");
        check("添加收藏", call(() -> favorites.add(bob, item)).isOk(), "");
        check("收藏后状态为真", favorites.isFavorited(bob, item), "");
        int before = favorites.count(bob);
        call(() -> favorites.add(bob, item));
        check("重复收藏不产生重复记录", favorites.count(bob) == before, "count=" + before);
        check("收藏列表包含该物品", favorites.listMine(bob).stream()
                .anyMatch(i -> i.getId() == item), "");
        check("取消收藏", call(() -> favorites.remove(bob, item)).isOk(), "");
        check("取消后状态为假", !favorites.isFavorited(bob, item), "");

        section("五、流转流程");
        check("申请自己的物品被拒", !call(() -> flows.apply(item, alice, "自己申请自己的")).isOk(), "拒绝");
        long req1 = call(() -> flows.apply(item, bob, "我想要这本教材")).getData();
        check("发起申请", req1 > 0, "request=" + req1);
        check("同一物品重复申请被拒", !call(() -> flows.apply(item, bob, "再申请一次")).isOk(), "拒绝");
        check("非发布者同意被拒", !call(() -> flows.accept(req1, carol)).isOk(), "拒绝");
        check("未同意直接交付被拒", !call(() -> flows.complete(req1, alice)).isOk(), "拒绝");
        long req2 = call(() -> flows.apply(item, carol, "我也想要")).getData();
        check("发布者同意", call(() -> flows.accept(req1, alice)).isOk(), "");
        check("同意后物品锁定", it(item).getStatus() == ItemStatus.LOCKED, it(item).getStatus().label());
        check("其余申请自动拒绝", flows.listByItem(item).stream().filter(r -> r.getId() == req2)
                .allMatch(r -> "REJECTED".equals(r.getStatus().name())), "req2 已拒绝");
        check("非发布者交付被拒", !call(() -> flows.complete(req1, carol)).isOk(), "拒绝");
        check("发布者确认交付", call(() -> flows.complete(req1, alice)).isOk(), "");
        check("交付后物品已流转", it(item).getStatus() == ItemStatus.TRADED, "TRADED");
        check("已流转物品不可再申请", !call(() -> flows.apply(item, alice, "再来一次")).isOk(), "拒绝");

        long item2 = call(() -> items.publish(alice, form(2, "审计用笔记本", 400, Material.PAPER))).getData();
        long req3 = call(() -> flows.apply(item2, bob, "笔记本想要")).getData();
        check("求物者撤回申请", call(() -> flows.cancel(req3, bob)).isOk(), "");
        check("撤回后状态为已撤回", flows.listMine(bob).stream().filter(r -> r.getId() == req3)
                .allMatch(r -> "CANCELLED".equals(r.getStatus().name())), "CANCELLED");
        long req4 = call(() -> flows.apply(item2, carol, "笔记本我也要")).getData();
        check("拒绝时理由留空使用默认说明", call(() -> flows.reject(req4, alice, " ")).isOk(), "使用默认理由");
        check("默认理由已落库", flows.listByItem(item2).stream().filter(r -> r.getId() == req4)
                .allMatch(r -> "发布者暂不方便流转".equals(r.getRejectReason())), "默认理由");
        long item5 = call(() -> items.publish(alice, form(5, "审计用杯子", 350, Material.PLASTIC))).getData();
        long req5 = call(() -> flows.apply(item5, bob, "杯子想要")).getData();
        check("发布者拒绝并填理由", call(() -> flows.reject(req5, alice, "已答应同宿舍同学")).isOk(), "");
        check("自定义理由已落库", flows.listByItem(item5).stream().filter(r -> r.getId() == req5)
                .allMatch(r -> "已答应同宿舍同学".equals(r.getRejectReason())), "自定义理由");
        check("被拒后物品仍在架", it(item5).getStatus() == ItemStatus.ON_SALE, "可继续被申请");
        long item3 = call(() -> items.publish(alice, form(3, "审计用球拍", 600, Material.METAL))).getData();
        items.offShelf(item3, alice);
        check("下架物品不可申请", !call(() -> flows.apply(item3, bob, "还能拿吗")).isOk(), "拒绝");
        check("下架物品不在检索结果", !visible(item3), "已隐藏");
        check("重新上架后恢复检索", items.reOnSale(item3, alice).isOk() && visible(item3), "在架");

        section("六、评价与信用分");
        int creditBefore = ctx.userDao().findById(alice).orElseThrow().getCreditScore();
        check("求物者评价发布者（5★）", call(() -> reviews.submit(req1, bob, 5, "书很好")).isOk(), "");
        check("发布者评价求物者（4★）", call(() -> reviews.submit(req1, alice, 4, "守约")).isOk(), "");
        check("重复评价被拒", !call(() -> reviews.submit(req1, bob, 1, "重复")).isOk(), "拒绝");
        check("非参与方评价被拒", !call(() -> reviews.submit(req1, carol, 5, "路人")).isOk(), "拒绝");
        int creditAfter = ctx.userDao().findById(alice).orElseThrow().getCreditScore();
        check("5 星使信用分 +4", creditAfter - creditBefore == 4, creditBefore + " -> " + creditAfter);
        check("收到评价数统计", reviews.countReceived(alice) >= 1,
                "count=" + reviews.countReceived(alice));
        check("平均评分计算", reviews.averageScore(alice) >= 1.0,
                String.format("%.2f", reviews.averageScore(alice)));

        section("七、统计与导出");
        StatsSummary sum = stats.summary();
        int dbItems = ctx.itemDao().findAll(null).size();
        check("物品总数一致", sum.getTotalItems() == dbItems, sum.getTotalItems() + " vs " + dbItems);
        check("已完成流转计数", sum.getCompletedRequests() >= 1, "" + sum.getCompletedRequests());
        check("累计减排非零", sum.getTotalCarbonG() > 0, sum.displayCarbonKg() + " kg");
        List<StatsRow> byCat = stats.byCategory();
        check("分类报表覆盖全部分类", byCat.size() == ctx.allCategories().size(),
                byCat.size() + " 行 / " + ctx.allCategories().size() + " 分类");
        check("材料报表仅含有流转的材料", stats.byMaterial().stream()
                .allMatch(r -> r.getTradedCount() > 0), stats.byMaterial().size() + " 行");
        Path csv = stats.exportCsv(Files.createTempDirectory("gl-audit-csv"));
        String csvText = Files.readString(csv, StandardCharsets.UTF_8);
        check("CSV 导出文件生成", Files.exists(csv), Files.size(csv) + " 字节");
        check("CSV 带 UTF-8 BOM（Excel 可直接打开）", csvText.startsWith("\uFEFF"), "BOM 存在");
        check("CSV 含分类统计行", csvText.contains("教材教辅"), "含分类名");

        section("八、管理员功能");
        check("非管理员停用他人被拒", !call(() -> admin.setUserEnabled(bob, carol, false)).isOk(), "拒绝");
        check("管理员停用他人", call(() -> admin.setUserEnabled(adminId, carol, false)).isOk(), "");
        check("管理员不能停用自己", !call(() -> admin.setUserEnabled(adminId, adminId, false)).isOk(), "拒绝");
        admin.setUserEnabled(adminId, carol, true);
        check("用户列表含新账号", admin.listUsers().stream().anyMatch(u -> u.getId() == alice),
                "共 " + admin.listUsers().size() + " 人");
        long item4 = call(() -> items.publish(bob, form(4, "审计违规物品", 300, Material.PAPER))).getData();
        check("强制下架", call(() -> admin.forceOffShelf(item4, "违反平台规范")).isOk(), "");
        check("强制下架后状态为下架", it(item4).getStatus() == ItemStatus.OFF_SHELF, "OFF_SHELF");
        check("强制下架理由为空被拒", !call(() -> admin.forceOffShelf(item4, " ")).isOk(), "拒绝");
        Result<Long> newCat = call(() -> admin.addCategory("审计新分类", 45));
        check("新增分类", newCat.isOk(), "id=" + (newCat.isOk() ? newCat.getData() : "-"));
        long newCatId = newCat.getData();
        check("新分类出现在启用分类列表", ctx.categories().stream()
                .anyMatch(c -> c.getId() == newCatId), "");
        check("停用分类", call(() -> admin.setCategoryEnabled(newCatId, false)).isOk(), "");
        check("停用后不在启用列表", ctx.categories().stream()
                .noneMatch(c -> c.getId() == newCatId), "");
        check("停用分类仍可在全部分类中查到", ctx.allCategories().stream()
                .anyMatch(c -> c.getId() == newCatId), "历史数据可展示");
        admin.setCategoryEnabled(newCatId, true);
        check("重新启用分类", ctx.categories().stream()
                .anyMatch(c -> c.getId() == newCatId), "");

        section("九、界面层依赖与展示口径");
        check("界面容器可取到全部分类", ctx.allCategories().size() >= 6,
                ctx.allCategories().size() + " 个分类");
        check("昵称解析不出现“用户#”占位", !ctx.nickOf(alice).startsWith("用户#"), ctx.nickOf(alice));
        check("检索按分类计数非零", items.search(new SearchCondition(it(item2).getCategoryId(), "",
                0, Long.MAX_VALUE)).size() > 0, "在架物品分类命中");

        System.out.println(LOG);
        System.out.println("==============================================");
        System.out.println("合计：" + (pass + fail) + " 项，通过 " + pass + " 项，失败 " + fail + " 项");
        System.out.println(fail == 0 ? "结论：全部通过" : "结论：存在失败项，需修复");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static Item it(long itemId) {
        return items.getById(itemId).getData();
    }

    private static ItemForm form(long categoryId, String title, int weightG, Material material) {
        return new ItemForm(categoryId, title, "审计脚本创建，用于功能验证。", 1200, 4, weightG,
                material, List.of("审计"), null);
    }

    private static boolean visible(long itemId) {
        return items.search(SearchCondition.any()).stream().anyMatch(i -> i.getId() == itemId);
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
}
