package com.greenloop.app;

import java.nio.file.Path;

import javax.swing.SwingUtilities;

import com.greenloop.ui.AppContext;
import com.greenloop.ui.LoginFrame;
import com.greenloop.ui.Theme;

/**
 * 图形界面入口：装配服务 → 安装主题 → 打开登录窗口。
 *
 * <p>对象图的装配交给 {@link AppAssembly}，本类只负责启动界面；
 * 集成测试复用同一个组合根，保证“测试跑通的装配”与“真实运行”一致。</p>
 */
public final class GreenLoopApp {

    /** 管理员登录名，取自组合根，避免界面层重复定义。 */
    public static final String ADMIN_LOGIN = AppAssembly.ADMIN_LOGIN;

    /** 管理员初始密码，仅用于登录页的首次使用提示。 */
    public static final String ADMIN_PASSWORD = AppAssembly.ADMIN_PASSWORD;

    private GreenLoopApp() {
    }

    public static void main(String[] args) {
        if (args.length > 0 && "--selftest".equals(args[0])) {
            selfTest(args.length > 1 ? args[1] : Path.of("data", "selftest.db").toString());
            return;
        }
        String dbPath = args.length > 0 ? args[0] : Path.of("data", "greenloop.db").toString();
        AppContext context = bootstrap(dbPath);
        SwingUtilities.invokeLater(() -> new LoginFrame(context).setVisible(true));
    }

    /**
     * 命令行自检：不打开窗口，只验证打包后的依赖、资源与数据库初始化是否完好。
     *
     * <p>用于交付验收——拿到 jar 后先跑 {@code java -jar GreenLoop-1.0.0.jar --selftest}，
     * 能打印出分类数与统计即说明 sqlite 驱动、schema.sql 与事务配置都正常。</p>
     */
    private static void selfTest(String dbPath) {
        AppContext context = AppAssembly.assemble(dbPath);
        System.out.println("[自检] 数据库：" + Path.of(dbPath).toAbsolutePath());
        System.out.println("[自检] 分类数：" + context.categories().size());
        System.out.println("[自检] 用户数：" + context.stats().summary().getTotalUsers());
        System.out.println("[自检] 物品数：" + context.stats().summary().getTotalItems());
        System.out.println("[自检] Java 版本：" + System.getProperty("java.version"));
        System.out.println("[自检] 通过：依赖、资源与数据库初始化均正常");
    }

    /** 完成数据库、服务与主题的全部初始化，返回界面依赖容器。 */
    public static AppContext bootstrap(String dbPath) {
        AppContext context = AppAssembly.assemble(dbPath);
        Theme.install();
        return context;
    }
}
