package com.greenloop.app;

import java.time.Clock;
import java.util.Optional;

import com.greenloop.dao.SqliteDaoFactory;
import com.greenloop.dao.UserDao;
import com.greenloop.infra.DbManager;
import com.greenloop.infra.SchemaInitializer;
import com.greenloop.infra.TransactionTemplate;
import com.greenloop.model.User;
import com.greenloop.service.AdminService;
import com.greenloop.service.AuthService;
import com.greenloop.service.DefaultAdminService;
import com.greenloop.service.DefaultAuthService;
import com.greenloop.service.DefaultFavoriteService;
import com.greenloop.service.DefaultFlowService;
import com.greenloop.service.DefaultItemService;
import com.greenloop.service.DefaultReviewService;
import com.greenloop.service.DefaultStatsService;
import com.greenloop.service.FavoriteService;
import com.greenloop.service.FlowService;
import com.greenloop.service.ItemService;
import com.greenloop.service.ReviewService;
import com.greenloop.service.StatsService;
import com.greenloop.ui.AppContext;
import com.greenloop.util.PasswordHasher;

/**
 * 组合根：把数据库、DAO、服务装配成一个可用的 {@link AppContext}。
 *
 * <p>装配逻辑从界面入口里抽出来后，GUI 与集成测试共用同一套装配，
 * 测试里跑通的对象图与实际运行时完全一致；本类不触碰任何 Swing 组件，
 * 因此可以在无图形环境下直接构造。</p>
 */
public final class AppAssembly {

    /** 管理员初始密码；首次启动时写入 PBKDF2 哈希，不落明文。 */
    public static final String ADMIN_LOGIN = "admin";
    public static final String ADMIN_PASSWORD = "Admin@123456";

    private AppAssembly() {
    }

    /** 建库、装配服务并返回依赖容器。 */
    public static AppContext assemble(String dbPath) {
        DbManager.init(dbPath);
        SchemaInitializer.initializeIfNeeded(dbPath);

        Clock clock = Clock.systemDefaultZone();
        PasswordHasher hasher = new PasswordHasher();
        SqliteDaoFactory factory = new SqliteDaoFactory();
        TransactionTemplate transaction = new TransactionTemplate();

        AuthService auth = new DefaultAuthService(factory.userDao(), hasher, clock);
        ItemService items = new DefaultItemService(factory.itemDao(), factory.categoryDao(), clock);
        FavoriteService favorites = new DefaultFavoriteService(factory.favoriteDao(),
                factory.itemDao(), clock);
        FlowService flows = new DefaultFlowService(factory.itemDao(), factory.requestDao(),
                factory.carbonRecordDao(), items, transaction, clock);
        ReviewService reviews = new DefaultReviewService(factory.requestDao(), factory.reviewDao(),
                factory.userDao(), transaction, clock);
        StatsService stats = new DefaultStatsService(factory.statsDao(), factory.itemDao(),
                factory.userDao(), factory.requestDao());
        AdminService admin = new DefaultAdminService(factory.userDao(), factory.itemDao(),
                factory.categoryDao(), clock);

        ensureAdminAccount(factory.userDao(), hasher);

        return new AppContext(auth, items, favorites, flows, reviews, stats, admin,
                factory.userDao(), factory.itemDao(), factory.categoryDao());
    }

    /**
     * 首次启动时把管理员占位哈希替换为真实哈希。
     *
     * <p>种子脚本里只有占位串，若不处理则管理员无法登录；
     * 只在检测到占位串时写入，不会覆盖用户后续修改过的密码。</p>
     */
    private static void ensureAdminAccount(UserDao userDao, PasswordHasher hasher) {
        Optional<User> admin = userDao.findByLoginName(ADMIN_LOGIN);
        if (admin.isEmpty()) {
            return;
        }
        String hash = admin.get().getPasswordHash();
        if (hash != null && !"TO_BE_GENERATED".equals(hash)) {
            return;
        }
        String salt = hasher.newSalt();
        userDao.updateSecret(admin.get().getId(), hasher.hash(ADMIN_PASSWORD, salt), salt);
    }
}
