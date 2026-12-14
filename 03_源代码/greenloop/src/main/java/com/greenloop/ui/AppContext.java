package com.greenloop.ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.greenloop.dao.CategoryDao;
import com.greenloop.dao.ItemDao;
import com.greenloop.dao.UserDao;
import com.greenloop.model.Category;
import com.greenloop.model.User;
import com.greenloop.model.UserSnapshot;
import com.greenloop.service.AdminService;
import com.greenloop.service.AuthService;
import com.greenloop.service.FavoriteService;
import com.greenloop.service.FlowService;
import com.greenloop.service.ItemService;
import com.greenloop.service.ReviewService;
import com.greenloop.service.StatsService;

/**
 * 界面层的依赖容器与登录态。
 *
 * <p>所有面板只通过本类取服务，不在界面代码里 new DAO，保证装配点唯一、便于测试替换。</p>
 */
public final class AppContext {

    private final AuthService authService;
    private final ItemService itemService;
    private final FavoriteService favoriteService;
    private final FlowService flowService;
    private final ReviewService reviewService;
    private final StatsService statsService;
    private final AdminService adminService;
    private final UserDao userDao;
    private final ItemDao itemDao;
    private final CategoryDao categoryDao;

    private UserSnapshot currentUser;
    private final Map<Long, String> nickNames = new HashMap<>();

    public AppContext(AuthService authService, ItemService itemService,
                      FavoriteService favoriteService, FlowService flowService,
                      ReviewService reviewService, StatsService statsService,
                      AdminService adminService, UserDao userDao, ItemDao itemDao,
                      CategoryDao categoryDao) {
        this.authService = authService;
        this.itemService = itemService;
        this.favoriteService = favoriteService;
        this.flowService = flowService;
        this.reviewService = reviewService;
        this.statsService = statsService;
        this.adminService = adminService;
        this.userDao = userDao;
        this.itemDao = itemDao;
        this.categoryDao = categoryDao;
        refreshUsers();
    }

    /** 重新载入用户昵称缓存，登录后与管理员操作后调用。 */
    public void refreshUsers() {
        nickNames.clear();
        List<User> users = userDao.findAll();
        for (User user : users) {
            nickNames.put(user.getId(), user.getNickName());
        }
    }

    public String nickOf(long userId) {
        String nick = nickNames.get(userId);
        if (nick != null) {
            return nick;
        }
        // 缓存未命中时回查一次并写回：注册新账号后无需整体刷新缓存，
        // 也不会出现“用户#id”这种占位昵称。
        nick = userDao.findById(userId).map(User::getNickName).orElse(null);
        if (nick != null) {
            nickNames.put(userId, nick);
            return nick;
        }
        return "用户#" + userId;
    }

    public List<Category> categories() {
        return categoryDao.findAllEnabled();
    }

    /** 全部分类（含已停用），统计页与后台维护使用。 */
    public List<Category> allCategories() {
        return categoryDao.findAll();
    }

    /** 分类名（含已停用分类），找不到时返回占位文本。 */
    public String categoryName(long categoryId) {
        for (Category category : categoryDao.findAll()) {
            if (category.getId() == categoryId) {
                return category.getName();
            }
        }
        return "分类#" + categoryId;
    }

    public AuthService auth() {
        return authService;
    }

    public ItemService items() {
        return itemService;
    }

    public FavoriteService favorites() {
        return favoriteService;
    }

    public FlowService flows() {
        return flowService;
    }

    public ReviewService reviews() {
        return reviewService;
    }

    public StatsService stats() {
        return statsService;
    }

    public AdminService admin() {
        return adminService;
    }

    public UserDao userDao() {
        return userDao;
    }

    public ItemDao itemDao() {
        return itemDao;
    }

    public UserSnapshot getCurrentUser() {
        return currentUser;
    }

    public void setCurrentUser(UserSnapshot user) {
        this.currentUser = user;
    }

    public long userId() {
        return currentUser == null ? 0L : currentUser.getId();
    }

    public boolean isAdmin() {
        return currentUser != null && currentUser.isAdmin();
    }

    /** 重新读取当前用户的信用分，评价后再展示时使用。 */
    public void reloadCurrentUser() {
        if (currentUser == null) {
            return;
        }
        userDao.findById(currentUser.getId()).ifPresent(user ->
                currentUser = UserSnapshot.of(user));
    }
}
